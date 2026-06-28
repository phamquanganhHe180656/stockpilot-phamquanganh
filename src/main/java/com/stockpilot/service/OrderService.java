package com.stockpilot.service;

import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.exception.InsufficientStockRuntimeException;
import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.repository.OrderRepository;

import java.math.BigDecimal;
import java.util.List;

public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductService productService;
    private final CustomerService customerService;

    public OrderService(OrderRepository orderRepository, ProductService productService, CustomerService customerService) {
        this.orderRepository = orderRepository;
        this.productService = productService;
        this.customerService = customerService;
    }

    private final java.util.concurrent.locks.ReentrantLock lock = new java.util.concurrent.locks.ReentrantLock();

    public Order placeOrder(Long customerId, List<OrderItem> items, DiscountPolicy discountPolicy) throws InsufficientStockException {
        return placeOrder(customerId, items, discountPolicy, true);
    }

    public Order placeOrder(Long customerId, List<OrderItem> items, DiscountPolicy discountPolicy, boolean useLock) throws InsufficientStockException {
        if (useLock) {
            lock.lock();
        }
        try {
            if (items == null || items.isEmpty()) {
                throw new IllegalArgumentException("Order must contain at least one item.");
            }

            // 1. Verify customer exists
            customerService.getCustomerById(customerId);

            // 2. Resolve product info, validate IDs, set item unit prices, and compute raw subtotal
            BigDecimal rawTotal = BigDecimal.ZERO;
            for (OrderItem item : items) {
                Product product = productService.getProductById(item.getProductId());
                item.setUnitPrice(product.getPrice());
                item.setProduct(product); // Cache reference in-memory
                BigDecimal itemSubtotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                rawTotal = rawTotal.add(itemSubtotal);
            }

            // Create temporary order to calculate discounts
            Order order = new Order();
            order.setCustomerId(customerId);
            order.setItems(items);
            order.setTotalAmount(rawTotal);

            // 3. Apply discount policy polymorphically
            BigDecimal discount = BigDecimal.ZERO;
            if (discountPolicy != null) {
                discount = discountPolicy.calculateDiscount(order);
            }

            BigDecimal finalTotal = rawTotal.subtract(discount);
            if (finalTotal.compareTo(BigDecimal.ZERO) < 0) {
                finalTotal = BigDecimal.ZERO;
            }
            order.setTotalAmount(finalTotal);

            // 4. Save order to DB (which executes transaction, stock check, and stock decrement)
            try {
                return orderRepository.save(order);
            } catch (InsufficientStockRuntimeException e) {
                // Re-throw database rollback stock issue as standard checked exception
                throw e.toCheckedException();
            }
        } finally {
            if (useLock) {
                lock.unlock();
            }
        }
    }

    public Order getOrderById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new InvalidInputException("Order not found with ID: " + id));
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }
}
