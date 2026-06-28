package com.stockpilot.repository;

import com.stockpilot.exception.DataAccessException;
import com.stockpilot.model.Product;
import com.stockpilot.util.DatabaseConnectionHelper;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProductRepository implements Repository<Product, Long> {

    @Override
    public Product save(Product entity) {
        String sql = "INSERT INTO products (sku, name, category, price, stock_quantity) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            ps.setString(1, entity.getSku());
            ps.setString(2, entity.getName());
            ps.setString(3, entity.getCategory());
            ps.setDouble(4, entity.getPrice().doubleValue());
            ps.setInt(5, entity.getStockQuantity());
            
            ps.executeUpdate();
            
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    entity.setId(rs.getLong(1));
                }
            }
            return entity;
        } catch (SQLException e) {
            throw new DataAccessException("Error saving product to SQLite: " + entity.getSku(), e);
        }
    }

    @Override
    public Optional<Product> findById(Long id) {
        String sql = "SELECT id, sku, name, category, price, stock_quantity FROM products WHERE id = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapResultSetToProduct(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Error finding product by ID: " + id, e);
        }
    }

    public Optional<Product> findBySku(String sku) {
        String sql = "SELECT id, sku, name, category, price, stock_quantity FROM products WHERE sku = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, sku);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapResultSetToProduct(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Error finding product by SKU: " + sku, e);
        }
    }

    @Override
    public List<Product> findAll() {
        String sql = "SELECT id, sku, name, category, price, stock_quantity FROM products";
        List<Product> products = new ArrayList<>();
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            
            while (rs.next()) {
                products.add(mapResultSetToProduct(rs));
            }
            return products;
        } catch (SQLException e) {
            throw new DataAccessException("Error fetching all products", e);
        }
    }

    @Override
    public void update(Product entity) {
        String sql = "UPDATE products SET sku = ?, name = ?, category = ?, price = ?, stock_quantity = ? WHERE id = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, entity.getSku());
            ps.setString(2, entity.getName());
            ps.setString(3, entity.getCategory());
            ps.setDouble(4, entity.getPrice().doubleValue());
            ps.setInt(5, entity.getStockQuantity());
            ps.setLong(6, entity.getId());
            
            int affectedRows = ps.executeUpdate();
            if (affectedRows == 0) {
                throw new DataAccessException("Updating product failed, no rows affected.");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error updating product: " + entity.getSku(), e);
        }
    }

    @Override
    public void deleteById(Long id) {
        String sql = "DELETE FROM products WHERE id = ?";
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Error deleting product by ID: " + id, e);
        }
    }

    private Product mapResultSetToProduct(ResultSet rs) throws SQLException {
        return new Product(
                rs.getLong("id"),
                rs.getString("sku"),
                rs.getString("name"),
                rs.getString("category"),
                BigDecimal.valueOf(rs.getDouble("price")),
                rs.getInt("stock_quantity")
        );
    }
}
