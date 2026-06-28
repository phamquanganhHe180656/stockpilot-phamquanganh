package com.stockpilot.service;

import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.repository.OrderRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

public class ReportService {
    private final OrderRepository orderRepository;
    private final ProductService productService;

    public ReportService(OrderRepository orderRepository, ProductService productService) {
        this.orderRepository = orderRepository;
        this.productService = productService;
    }

    public BigDecimal getTotalRevenueInPeriod(LocalDateTime start, LocalDateTime end) {
        return orderRepository.findAll().stream()
                .filter(o -> isWithinPeriod(o.getOrderDate(), start, end))
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public long getOrderCountInPeriod(LocalDateTime start, LocalDateTime end) {
        return orderRepository.findAll().stream()
                .filter(o -> isWithinPeriod(o.getOrderDate(), start, end))
                .count();
    }

    public List<Map.Entry<Product, Integer>> getTopNBestSellingProducts(int n, LocalDateTime start, LocalDateTime end) {
        // Group total quantities sold by product ID
        Map<Long, Integer> productQtyMap = orderRepository.findAll().stream()
                .filter(o -> isWithinPeriod(o.getOrderDate(), start, end))
                .flatMap(o -> o.getItems().stream())
                .collect(Collectors.groupingBy(OrderItem::getProductId, Collectors.summingInt(OrderItem::getQuantity)));

        // Map product ID to Product, sort descending by total quantities, and limit to N
        return productQtyMap.entrySet().stream()
                .map(entry -> {
                    try {
                        Product p = productService.getProductById(entry.getKey());
                        return new AbstractMap.SimpleEntry<>(p, entry.getValue());
                    } catch (Exception e) {
                        return null; // Product might have been deleted, filter out
                    }
                })
                .filter(Objects::nonNull)
                .sorted((e1, e2) -> e2.getValue().compareTo(e1.getValue()))
                .limit(n)
                .collect(Collectors.toList());
    }

    public Map<String, BigDecimal> getRevenueByCategory(LocalDateTime start, LocalDateTime end) {
        return orderRepository.findAll().stream()
                .filter(o -> isWithinPeriod(o.getOrderDate(), start, end))
                .flatMap(o -> o.getItems().stream())
                .collect(Collectors.groupingBy(
                        item -> {
                            try {
                                return productService.getProductById(item.getProductId()).getCategory();
                            } catch (Exception e) {
                                return "Unknown/Deleted";
                            }
                        },
                        Collectors.mapping(
                                item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())),
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add)
                        )
                ));
    }

    public List<Product> getLowStockProducts(int threshold) {
        return productService.getAllProducts().stream()
                .filter(p -> p.getStockQuantity() < threshold)
                .collect(Collectors.toList());
    }

    private boolean isWithinPeriod(LocalDateTime date, LocalDateTime start, LocalDateTime end) {
        if (start != null && date.isBefore(start)) {
            return false;
        }
        if (end != null && date.isAfter(end)) {
            return false;
        }
        return true;
    }
}
