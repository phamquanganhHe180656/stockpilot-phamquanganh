package com.stockpilot;

import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.exception.ProductNotFoundException;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.service.*;
import com.stockpilot.util.DatabaseConnectionHelper;
import com.stockpilot.util.InputValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class StockPilotTest {

    private ProductRepository productRepo;
    private CustomerRepository customerRepo;
    private OrderRepository orderRepo;

    private ProductService productService;
    private CustomerService customerService;
    private OrderService orderService;
    private ReportService reportService;

    @BeforeEach
    void setUp() throws Exception {
        // Force tests to run against a separate test database
        DatabaseConnectionHelper.setDbUrl("jdbc:sqlite:db/stockpilot_test.db");
        // Initialize H2/SQLite db layout
        DatabaseConnectionHelper.initializeDatabase();
        
        // Truncate tables to ensure isolated and repeatable tests
        try (Connection conn = DatabaseConnectionHelper.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("DELETE FROM order_items;");
            stmt.execute("DELETE FROM orders;");
            stmt.execute("DELETE FROM products;");
            stmt.execute("DELETE FROM customers;");
        }

        // Initialize layered services
        productRepo = new ProductRepository();
        customerRepo = new CustomerRepository();
        orderRepo = new OrderRepository();

        productService = new ProductService(productRepo);
        customerService = new CustomerService(customerRepo);
        orderService = new OrderService(orderRepo, productService, customerService);
        reportService = new ReportService(orderRepo, productService);
    }

    // 1. Validation Test: SKU Pattern Matches
    @Test
    void testSkuValidation() {
        // Valid SKUs should pass without exception
        assertDoesNotThrow(() -> InputValidator.validateSku("ELE-1001"));
        assertDoesNotThrow(() -> InputValidator.validateSku("APP-9876"));

        // Invalid formats should throw InvalidInputException
        assertThrows(InvalidInputException.class, () -> InputValidator.validateSku("ele-1001"));
        assertThrows(InvalidInputException.class, () -> InputValidator.validateSku("ELE1001"));
        assertThrows(InvalidInputException.class, () -> InputValidator.validateSku("ELE-100"));
        assertThrows(InvalidInputException.class, () -> InputValidator.validateSku("E-10012"));
    }

    // 2. Validation Test: Email Syntax Matches
    @Test
    void testEmailValidation() {
        assertDoesNotThrow(() -> InputValidator.validateEmail("john.doe@company.com"));
        assertDoesNotThrow(() -> InputValidator.validateEmail("sales@fsoft.com.vn"));

        assertThrows(InvalidInputException.class, () -> InputValidator.validateEmail("invalid-email"));
        assertThrows(InvalidInputException.class, () -> InputValidator.validateEmail("john@company"));
    }

    // 3. Service Test: Percentage Discount Applied Correctly
    @Test
    void testPercentageDiscountCalculation() {
        Order order = new Order();
        order.setTotalAmount(BigDecimal.valueOf(100.00)); // Baseline price

        DiscountPolicy discount10 = new PercentageDiscount(BigDecimal.valueOf(0.10));
        assertEquals(BigDecimal.valueOf(10.00).setScale(2), discount10.calculateDiscount(order));

        DiscountPolicy discountFree = new PercentageDiscount(BigDecimal.ZERO);
        assertEquals(BigDecimal.valueOf(0.00).setScale(2), discountFree.calculateDiscount(order));
    }

    // 4. Service Test: Bulk Discount Application
    @Test
    void testBulkDiscountCalculation() {
        // Create an order containing:
        // - Item 1: Qty 5, Price $10.00 (meets threshold >= 5, gets 10% off: $5.00 discount)
        // - Item 2: Qty 2, Price $20.00 (fails threshold, gets $0.00 discount)
        Product p1 = new Product(1L, "ELE-1111", "Item A", "Elec", BigDecimal.valueOf(10.00), 10);
        Product p2 = new Product(2L, "ELE-2222", "Item B", "Elec", BigDecimal.valueOf(20.00), 10);

        OrderItem line1 = new OrderItem(1L, 5, BigDecimal.valueOf(10.00));
        OrderItem line2 = new OrderItem(2L, 2, BigDecimal.valueOf(20.00));

        Order order = new Order();
        order.addItem(line1);
        order.addItem(line2);

        DiscountPolicy bulkDiscount = new BulkDiscount(5, BigDecimal.valueOf(0.10));
        
        // Expected bulk discount: 5 * $10.00 * 0.10 = $5.00
        BigDecimal discountAmt = bulkDiscount.calculateDiscount(order);
        assertEquals(BigDecimal.valueOf(5.00).setScale(2), discountAmt);
    }

    // 5. Exception Test: Insufficient Stock Check & SQLite Rollback Verification
    @Test
    void testInsufficientStockExceptionRollback() {
        // Register Customer
        Customer customer = customerService.createCustomer(new Customer("Test Client", "test@client.com", "+849999999"));
        // Create Product with stock = 5
        Product product = productService.createProduct(new Product("HOM-8888", "Bed Pillow", "Home", BigDecimal.valueOf(25.00), 5));

        // Create item requesting quantity = 10 (exceeds stock)
        OrderItem item = new OrderItem(product.getId(), 10, product.getPrice());

        // Place order and assert InsufficientStockException is thrown
        assertThrows(InsufficientStockException.class, () -> 
            orderService.placeOrder(customer.getId(), Collections.singletonList(item), new NoDiscount())
        );

        // Verify Rollback: Product stock must remain exactly at 5
        Product finalProductState = productService.getProductById(product.getId());
        assertEquals(5, finalProductState.getStockQuantity(), "Stock level must rollback to initial amount on out-of-stock.");

        // Verify Rollback: Order log list must remain empty in DB
        assertTrue(orderService.getAllOrders().isEmpty(), "No order row should persist on checkout failure.");
    }

    // 6. Exception Test: Product Not Found Exception
    @Test
    void testProductNotFoundException() {
        assertThrows(ProductNotFoundException.class, () -> productService.getProductById(99999L));
        assertThrows(ProductNotFoundException.class, () -> productService.getProductBySku("NON-9999"));
    }

    // 7. Stream Reports: Period Revenue and Order Counts
    @Test
    void testReportServiceStreamsTotalRevenue() throws Exception {
        Customer c = customerService.createCustomer(new Customer("Jane Doe", "jane@doe.com", "+841231231"));
        Product p = productService.createProduct(new Product("APP-3333", "Running Shoe", "Apparel", BigDecimal.valueOf(50.00), 100));

        // Create 2 separate orders
        OrderItem i1 = new OrderItem(p.getId(), 1, p.getPrice());
        OrderItem i2 = new OrderItem(p.getId(), 2, p.getPrice());

        orderService.placeOrder(c.getId(), Collections.singletonList(i1), new NoDiscount());
        orderService.placeOrder(c.getId(), Collections.singletonList(i2), new NoDiscount());

        // Total orders: 2. Total revenue: 1 * 50 + 2 * 50 = $150.00
        BigDecimal revenue = reportService.getTotalRevenueInPeriod(null, null);
        long count = reportService.getOrderCountInPeriod(null, null);

        assertEquals(2, count);
        assertEquals(BigDecimal.valueOf(150.00).setScale(2), revenue.setScale(2));
    }

    // 8. Stream Reports: Best Selling Top-N Ranking
    @Test
    void testReportServiceStreamsTopSelling() throws Exception {
        Customer c = customerService.createCustomer(new Customer("Alice", "alice@test.com", "+841234455"));
        Product p1 = productService.createProduct(new Product("ELE-5555", "Phone A", "Electronics", BigDecimal.valueOf(100.00), 50));
        Product p2 = productService.createProduct(new Product("ELE-6666", "Phone B", "Electronics", BigDecimal.valueOf(100.00), 50));

        // Order 8 of Phone A and 15 of Phone B (Phone B is #1 bestseller, Phone A is #2 bestseller)
        orderService.placeOrder(c.getId(), Collections.singletonList(new OrderItem(p1.getId(), 8, p1.getPrice())), new NoDiscount());
        orderService.placeOrder(c.getId(), Collections.singletonList(new OrderItem(p2.getId(), 15, p2.getPrice())), new NoDiscount());

        List<Map.Entry<Product, Integer>> bestSellers = reportService.getTopNBestSellingProducts(2, null, null);
        assertEquals(2, bestSellers.size());
        
        // Rank 1: Phone B (15 sold)
        assertEquals(p2.getSku(), bestSellers.get(0).getKey().getSku());
        assertEquals(15, bestSellers.get(0).getValue());

        // Rank 2: Phone A (8 sold)
        assertEquals(p1.getSku(), bestSellers.get(1).getKey().getSku());
        assertEquals(8, bestSellers.get(1).getValue());
    }
}
