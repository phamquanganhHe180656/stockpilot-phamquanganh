package com.stockpilot.service;

import com.stockpilot.model.Order;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class PercentageDiscount implements DiscountPolicy {
    private final BigDecimal percentage;

    public PercentageDiscount(BigDecimal percentage) {
        if (percentage == null || percentage.compareTo(BigDecimal.ZERO) < 0 || percentage.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("Percentage must be between 0 and 1 (inclusive)");
        }
        this.percentage = percentage;
    }

    @Override
    public BigDecimal calculateDiscount(Order order) {
        if (order.getTotalAmount() == null) {
            return BigDecimal.ZERO;
        }
        return order.getTotalAmount().multiply(percentage).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String getDescription() {
        return String.format("Percentage Discount (%.0f%%)", percentage.multiply(BigDecimal.valueOf(100)).doubleValue());
    }
}
