package com.stockpilot.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Order {
    private Long id;
    private Long customerId;
    private LocalDateTime orderDate;
    private List<OrderItem> items = new ArrayList<>();
    private BigDecimal totalAmount;

    public Order() {
        this.orderDate = LocalDateTime.now();
        this.totalAmount = BigDecimal.ZERO;
    }

    public Order(Long customerId, List<OrderItem> items, BigDecimal totalAmount) {
        setCustomerId(customerId);
        setItems(items);
        setTotalAmount(totalAmount);
        this.orderDate = LocalDateTime.now();
    }

    public Order(Long id, Long customerId, LocalDateTime orderDate, List<OrderItem> items, BigDecimal totalAmount) {
        this.id = id;
        setCustomerId(customerId);
        this.orderDate = orderDate != null ? orderDate : LocalDateTime.now();
        setItems(items);
        setTotalAmount(totalAmount);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        if (customerId == null) {
            throw new IllegalArgumentException("Customer ID cannot be null");
        }
        this.customerId = customerId;
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDateTime orderDate) {
        this.orderDate = orderDate;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public void addItem(OrderItem item) {
        if (item != null) {
            this.items.add(item);
        }
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        if (totalAmount == null || totalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Total amount cannot be null or negative");
        }
        this.totalAmount = totalAmount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Order order = (Order) o;
        return Objects.equals(id, order.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("Order[id=%d, CustomerID=%d, Date=%s, Total=$%,.2f, ItemCount=%d]",
                id, customerId, orderDate, totalAmount, items.size());
    }
}
