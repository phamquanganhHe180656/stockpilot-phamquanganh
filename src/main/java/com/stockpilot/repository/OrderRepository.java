package com.stockpilot.repository;

import com.stockpilot.exception.DataAccessException;
import com.stockpilot.exception.InsufficientStockRuntimeException;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.util.DatabaseConnectionHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrderRepository implements Repository<Order, Long> {
    private static final Logger logger = LoggerFactory.getLogger(OrderRepository.class);

    @Override
    public Order save(Order entity) {
        String insertOrderSql = "INSERT INTO orders (customer_id, order_date, total_amount) VALUES (?, ?, ?)";
        String insertItemSql = "INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";
        String updateStockSql = "UPDATE products SET stock_quantity = stock_quantity - ? WHERE id = ?";
        String checkStockSql = "SELECT stock_quantity, sku FROM products WHERE id = ?";

        Connection conn = null;
        try {
            conn = DatabaseConnectionHelper.getConnection();
            conn.setAutoCommit(false); // Start transaction

            // 1. Insert order record
            long orderId;
            try (PreparedStatement psOrder = conn.prepareStatement(insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                psOrder.setLong(1, entity.getCustomerId());
                psOrder.setString(2, entity.getOrderDate().toString());
                psOrder.setDouble(3, entity.getTotalAmount().doubleValue());
                psOrder.executeUpdate();
                
                try (ResultSet rs = psOrder.getGeneratedKeys()) {
                    if (rs.next()) {
                        orderId = rs.getLong(1);
                        entity.setId(orderId);
                    } else {
                        throw new SQLException("Failed to retrieve generated order ID.");
                    }
                }
            }

            // 2. Loop order items, validate stock, update stock, insert items
            for (OrderItem item : entity.getItems()) {
                // Check current stock levels
                try (PreparedStatement psCheck = conn.prepareStatement(checkStockSql)) {
                    psCheck.setLong(1, item.getProductId());
                    try (ResultSet rsCheck = psCheck.executeQuery()) {
                        if (rsCheck.next()) {
                            int currentStock = rsCheck.getInt("stock_quantity");
                            String sku = rsCheck.getString("sku");
                            if (currentStock < item.getQuantity()) {
                                throw new InsufficientStockRuntimeException(sku, currentStock, item.getQuantity());
                            }
                        } else {
                            throw new SQLException("Product not found with ID: " + item.getProductId());
                        }
                    }
                }

                // Decrement stock
                try (PreparedStatement psUpdateStock = conn.prepareStatement(updateStockSql)) {
                    psUpdateStock.setInt(1, item.getQuantity());
                    psUpdateStock.setLong(2, item.getProductId());
                    psUpdateStock.executeUpdate();
                }

                // Insert order item record
                try (PreparedStatement psItem = conn.prepareStatement(insertItemSql, Statement.RETURN_GENERATED_KEYS)) {
                    psItem.setLong(1, orderId);
                    psItem.setLong(2, item.getProductId());
                    psItem.setInt(3, item.getQuantity());
                    psItem.setDouble(4, item.getUnitPrice().doubleValue());
                    psItem.executeUpdate();
                    
                    try (ResultSet rsKeys = psItem.getGeneratedKeys()) {
                        if (rsKeys.next()) {
                            item.setId(rsKeys.getLong(1));
                        }
                    }
                    item.setOrderId(orderId);
                }
            }

            conn.commit(); // Commit transaction
            return entity;
        } catch (Exception e) {
            if (conn != null) {
                try {
                    conn.rollback(); // Rollback transaction
                } catch (SQLException ex) {
                    logger.error("Failed to rollback transaction", ex);
                }
            }
            if (e instanceof InsufficientStockRuntimeException) {
                throw (InsufficientStockRuntimeException) e;
            }
            throw new DataAccessException("Failed to place order in SQLite transaction", e);
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    logger.error("Failed to close connection or reset autocommit", e);
                }
            }
        }
    }

    @Override
    public Optional<Order> findById(Long id) {
        String orderSql = "SELECT id, customer_id, order_date, total_amount FROM orders WHERE id = ?";
        String itemsSql = "SELECT id, order_id, product_id, quantity, unit_price FROM order_items WHERE order_id = ?";
        
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement psOrder = conn.prepareStatement(orderSql)) {
            
            psOrder.setLong(1, id);
            try (ResultSet rsOrder = psOrder.executeQuery()) {
                if (rsOrder.next()) {
                    Order order = mapResultSetToOrder(rsOrder);
                    
                    try (PreparedStatement psItems = conn.prepareStatement(itemsSql)) {
                        psItems.setLong(1, id);
                        try (ResultSet rsItems = psItems.executeQuery()) {
                            while (rsItems.next()) {
                                order.addItem(mapResultSetToOrderItem(rsItems));
                            }
                        }
                    }
                    return Optional.of(order);
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Error finding order by ID: " + id, e);
        }
    }

    @Override
    public List<Order> findAll() {
        String ordersSql = "SELECT id, customer_id, order_date, total_amount FROM orders";
        String itemsSql = "SELECT id, order_id, product_id, quantity, unit_price FROM order_items WHERE order_id = ?";
        
        List<Order> orders = new ArrayList<>();
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement psOrders = conn.prepareStatement(ordersSql);
             ResultSet rsOrders = psOrders.executeQuery()) {
            
            while (rsOrders.next()) {
                Order order = mapResultSetToOrder(rsOrders);
                
                try (PreparedStatement psItems = conn.prepareStatement(itemsSql)) {
                    psItems.setLong(1, order.getId());
                    try (ResultSet rsItems = psItems.executeQuery()) {
                        while (rsItems.next()) {
                            order.addItem(mapResultSetToOrderItem(rsItems));
                        }
                    }
                }
                orders.add(order);
            }
            return orders;
        } catch (SQLException e) {
            throw new DataAccessException("Error fetching all orders", e);
        }
    }

    @Override
    public void update(Order entity) {
        String sql = "UPDATE orders SET customer_id = ?, order_date = ?, total_amount = ? WHERE id = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setLong(1, entity.getCustomerId());
            ps.setString(2, entity.getOrderDate().toString());
            ps.setDouble(3, entity.getTotalAmount().doubleValue());
            ps.setLong(4, entity.getId());
            
            int affectedRows = ps.executeUpdate();
            if (affectedRows == 0) {
                throw new DataAccessException("Updating order failed, no rows affected.");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error updating order ID: " + entity.getId(), e);
        }
    }

    @Override
    public void deleteById(Long id) {
        String sql = "DELETE FROM orders WHERE id = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Error deleting order ID: " + id, e);
        }
    }

    private Order mapResultSetToOrder(ResultSet rs) throws SQLException {
        return new Order(
                rs.getLong("id"),
                rs.getLong("customer_id"),
                LocalDateTime.parse(rs.getString("order_date")),
                new ArrayList<>(),
                BigDecimal.valueOf(rs.getDouble("total_amount"))
        );
    }

    private OrderItem mapResultSetToOrderItem(ResultSet rs) throws SQLException {
        return new OrderItem(
                rs.getLong("id"),
                rs.getLong("order_id"),
                rs.getLong("product_id"),
                rs.getInt("quantity"),
                BigDecimal.valueOf(rs.getDouble("unit_price"))
        );
    }
}
