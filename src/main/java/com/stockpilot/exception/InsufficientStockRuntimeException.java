package com.stockpilot.exception;

public class InsufficientStockRuntimeException extends RuntimeException {
    private final String sku;
    private final int availableStock;
    private final int requestedQuantity;

    public InsufficientStockRuntimeException(String sku, int availableStock, int requestedQuantity) {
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
    
    public InsufficientStockException toCheckedException() {
        return new InsufficientStockException(sku, availableStock, requestedQuantity);
    }
}
