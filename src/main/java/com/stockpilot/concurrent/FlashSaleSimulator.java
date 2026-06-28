package com.stockpilot.concurrent;

import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.model.Customer;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.service.CustomerService;
import com.stockpilot.service.NoDiscount;
import com.stockpilot.service.OrderService;
import com.stockpilot.service.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class FlashSaleSimulator {
    private static final Logger logger = LoggerFactory.getLogger(FlashSaleSimulator.class);
    private final ProductService productService;
    private final CustomerService customerService;
    private final OrderService orderService;

    public FlashSaleSimulator(ProductService productService, CustomerService customerService, OrderService orderService) {
        this.productService = productService;
        this.customerService = customerService;
        this.orderService = orderService;
    }

    public void runSimulation(boolean useLock) {
        System.out.println("Starting Flash Sale Simulation (useLock = " + useLock + ")...");
        
        // 1. Prepare Product FSH-9999 with stock = 10
        String sku = "FSH-9999";
        Product product;
        try {
            product = productService.getProductBySku(sku);
            product.setStockQuantity(10);
            productService.updateProduct(product);
        } catch (Exception e) {
            product = new Product(sku, "Flash Product", "Electronics", BigDecimal.valueOf(99.00), 10);
            product = productService.createProduct(product);
        }

        final Long productId = product.getId();
        System.out.println("Prepared product " + sku + " with stock = 10");

        // 2. Prepare 20 Customers for checkout
        List<Long> customerIds = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            String email = "flash_user" + i + "@stockpilot.com";
            try {
                Customer c = customerService.getCustomerByEmail(email);
                customerIds.add(c.getId());
            } catch (Exception e) {
                Customer c = new Customer("Flash User " + i, email, "09000000" + (i < 10 ? "0" + i : i));
                c = customerService.createCustomer(c);
                customerIds.add(c.getId());
            }
        }

        // 3. Create thread executor service
        int numThreads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger outOfStockCount = new AtomicInteger(0);
        AtomicInteger dbConflictCount = new AtomicInteger(0);

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < 20; i++) {
            final Long customerId = customerIds.get(i);
            executor.submit(() -> {
                try {
                    List<OrderItem> items = Collections.singletonList(new OrderItem(productId, 1, BigDecimal.valueOf(99.00)));
                    orderService.placeOrder(customerId, items, new NoDiscount(), useLock);
                    successCount.incrementAndGet();
                    System.out.println("SUCCESS: Order placed for customer ID " + customerId);
                } catch (InsufficientStockException e) {
                    outOfStockCount.incrementAndGet();
                    logger.warn("REJECTED: Out of stock for customer ID {}", customerId);
                } catch (Exception e) {
                    dbConflictCount.incrementAndGet();
                    logger.error("DB ERROR/CONFLICT: Write transaction failed for customer ID {}. Reason: {}", customerId, e.getMessage());
                }
            });
        }

        executor.shutdown();
        try {
            executor.awaitTermination(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            logger.error("Simulation interrupted", e);
        }

        long duration = System.currentTimeMillis() - startTime;
        
        // Fetch final product stock
        Product finalProduct = productService.getProductById(productId);

        System.out.println("==================================================");
        System.out.println("             FLASH SALE SIMULATION RESULTS        ");
        System.out.println("==================================================");
        System.out.println("Mode:                " + (useLock ? "SYNCHRONIZED (Java Lock)" : "UNSYNCHRONIZED (Concurrent)"));
        System.out.println("Duration:            " + duration + " ms");
        System.out.println("Successful Orders:   " + successCount.get());
        System.out.println("Out of Stock:        " + outOfStockCount.get());
        System.out.println("DB Lock/Conflicts:   " + dbConflictCount.get());
        System.out.println("Initial Stock:       10");
        System.out.println("Final Stock:         " + finalProduct.getStockQuantity());
        System.out.println("Oversold count:      " + Math.max(0, 10 - successCount.get() - finalProduct.getStockQuantity()));
        System.out.println("==================================================");
    }
}
