package com.stockpilot.service;

import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class BulkDiscount implements DiscountPolicy {
    private final int quantityThreshold;
    private final BigDecimal itemDiscountPercentage;

    public BulkDiscount(int quantityThreshold, BigDecimal itemDiscountPercentage) {
        if (quantityThreshold <= 0) {
            throw new IllegalArgumentException("Quantity threshold must be positive");
        }
        if (itemDiscountPercentage == null || itemDiscountPercentage.compareTo(BigDecimal.ZERO) < 0 || itemDiscountPercentage.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("Discount percentage must be between 0 and 1 (inclusive)");
        }
        this.quantityThreshold = quantityThreshold;
        this.itemDiscountPercentage = itemDiscountPercentage;
    }

    @Override
    public BigDecimal calculateDiscount(Order order) {
        BigDecimal totalDiscount = BigDecimal.ZERO;
        if (order.getItems() == null) {
            return totalDiscount;
        }
        for (OrderItem item : order.getItems()) {
            if (item.getQuantity() >= quantityThreshold) {
                BigDecimal itemSubtotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                BigDecimal itemDiscount = itemSubtotal.multiply(itemDiscountPercentage).setScale(2, RoundingMode.HALF_UP);
                totalDiscount = totalDiscount.add(itemDiscount);
            }
        }
        return totalDiscount;
    }

    @Override
    public String getDescription() {
        return String.format("Bulk Discount (%.0f%% off for items with qty >= %d)",
                itemDiscountPercentage.multiply(BigDecimal.valueOf(100)).doubleValue(), quantityThreshold);
    }
}
