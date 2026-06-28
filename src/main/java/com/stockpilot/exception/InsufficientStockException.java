package com.stockpilot.exception;

public class InsufficientStockException extends Exception {
    private final String sku;
    private final int availableStock;
    private final int requestedQuantity;

    public InsufficientStockException(String sku, int availableStock, int requestedQuantity) {
        super(String.format("Insufficient stock for product SKU: %s. Available: %d, Requested: %d",
                sku, availableStock, requestedQuantity));
        this.sku = sku;
        this.availableStock = availableStock;
        this.requestedQuantity = requestedQuantity;
    }

    public String getSku() {
        return sku;
    }

    public int getAvailableStock() {
        return availableStock;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }
}
