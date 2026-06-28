package com.stockpilot;

import com.stockpilot.concurrent.AutoExportScheduler;
import com.stockpilot.concurrent.FlashSaleSimulator;
import com.stockpilot.exception.InsufficientStockException;
import com.stockpilot.io.CsvImporter;
import com.stockpilot.io.InvoiceExporter;
import com.stockpilot.io.ReportExporter;
import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.repository.OrderRepository;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.service.*;
import com.stockpilot.util.DatabaseConnectionHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

public class Main {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static void main(String[] args) {
        System.out.println("Starting StockPilot Inventory & Order Management System...");

        // 1. Initialize SQLite Database Schema
        try {
            DatabaseConnectionHelper.initializeDatabase();
        } catch (Exception e) {
            System.err.println("Fatal Error: Could not initialize database schema. Exiting...");
            logger.error("Database schema setup failure", e);
            System.exit(1);
        }

        // 2. Wire core components (layered architecture)
        ProductRepository productRepo = new ProductRepository();
        CustomerRepository customerRepo = new CustomerRepository();
        OrderRepository orderRepo = new OrderRepository();

        ProductService productService = new ProductService(productRepo);
        CustomerService customerService = new CustomerService(customerRepo);
        OrderService orderService = new OrderService(orderRepo, productService, customerService);
        ReportService reportService = new ReportService(orderRepo, productService);

        CsvImporter csvImporter = new CsvImporter(productService);
        InvoiceExporter invoiceExporter = new InvoiceExporter(customerService, productService);
        ReportExporter reportExporter = new ReportExporter(reportService);

        FlashSaleSimulator flashSaleSimulator = new FlashSaleSimulator(productService, customerService, orderService);

        // 3. Start background periodic sales auto-exporter
        AutoExportScheduler autoExportScheduler = new AutoExportScheduler(reportExporter, 60);
        autoExportScheduler.start();

        // 4. CLI Interactive Loop
        Scanner scanner = new Scanner(System.in);
        boolean running = true;
        System.out.println("\nWelcome to StockPilot CLI Console!");

        while (running) {
            printMainMenu();
            System.out.print("Select an option (1-7): ");
            String choice = scanner.nextLine().trim();

            try {
                switch (choice) {
                    case "1":
                        handleProductMenu(scanner, productService);
                        break;
                    case "2":
                        handleCustomerMenu(scanner, customerService);
                        break;
                    case "3":
                        handleOrderCheckout(scanner, productService, customerService, orderService, invoiceExporter);
                        break;
                    case "4":
                        handleReports(scanner, reportService, reportExporter);
                        break;
                    case "5":
                        handleImportExport(scanner, csvImporter, reportExporter);
                        break;
                    case "6":
                        handleFlashSaleSimulator(scanner, flashSaleSimulator);
                        break;
                    case "7":
                        System.out.println("Stopping background jobs and exiting. Thank you!");
                        autoExportScheduler.stop();
                        running = false;
                        break;
                    default:
                        System.out.println("Invalid selection. Please choose a number from 1 to 7.");
                }
            } catch (Exception e) {
                System.out.println("\n[ERROR] An unexpected error occurred: " + e.getMessage());
                logger.error("CLI error", e);
            }
        }
        scanner.close();
    }

    private static void printMainMenu() {
        System.out.println("\n==============================================");
        System.out.println("                 MAIN MENU                    ");
        System.out.println("==============================================");
        System.out.println("1. Product & Inventory Management");
        System.out.println("2. Customer Profile Management");
        System.out.println("3. Place Customer Order (Checkout)");
        System.out.println("4. Sales Analytics & Reports");
        System.out.println("5. CSV Import & Document Export");
        System.out.println("6. Flash Sale (Concurrency Simulation)");
        System.out.println("7. Exit Application");
        System.out.println("==============================================");
    }

    private static void handleProductMenu(Scanner scanner, ProductService productService) {
        System.out.println("\n--- Product Management ---");
        System.out.println("1. List All Products");
        System.out.println("2. View Product details (by ID or SKU)");
        System.out.println("3. Create New Product");
        System.out.println("4. Update Existing Product");
        System.out.println("5. Delete Product");
        System.out.print("Choose action: ");
        String opt = scanner.nextLine().trim();

        switch (opt) {
            case "1":
                List<Product> products = productService.getAllProducts();
                if (products.isEmpty()) {
                    System.out.println("No products found in the catalog.");
                } else {
                    products.forEach(System.out::println);
                }
                break;
            case "2":
                System.out.print("Query by (1) ID or (2) SKU?: ");
                String queryOpt = scanner.nextLine().trim();
                if ("1".equals(queryOpt)) {
                    System.out.print("Enter Product ID: ");
                    long id = Long.parseLong(scanner.nextLine().trim());
                    System.out.println(productService.getProductById(id));
                } else if ("2".equals(queryOpt)) {
                    System.out.print("Enter Product SKU: ");
                    String sku = scanner.nextLine().trim();
                    System.out.println(productService.getProductBySku(sku));
                } else {
                    System.out.println("Invalid selection.");
                }
                break;
            case "3":
                System.out.print("Enter SKU (e.g. ELE-1001): ");
                String sku = scanner.nextLine().trim();
                System.out.print("Enter Name: ");
                String name = scanner.nextLine().trim();
                System.out.print("Enter Category: ");
                String cat = scanner.nextLine().trim();
                System.out.print("Enter Price: ");
                BigDecimal price = new BigDecimal(scanner.nextLine().trim());
                System.out.print("Enter Stock Quantity: ");
                int stock = Integer.parseInt(scanner.nextLine().trim());

                Product created = productService.createProduct(new Product(sku, name, cat, price, stock));
                System.out.println("Product successfully created: " + created);
                break;
            case "4":
                System.out.print("Enter ID of Product to update: ");
                long updateId = Long.parseLong(scanner.nextLine().trim());
                Product toUpdate = productService.getProductById(updateId);

                System.out.print("Enter SKU [" + toUpdate.getSku() + "]: ");
                String newSku = scanner.nextLine().trim();
                if (!newSku.isEmpty()) toUpdate.setSku(newSku);

                System.out.print("Enter Name [" + toUpdate.getName() + "]: ");
                String newName = scanner.nextLine().trim();
                if (!newName.isEmpty()) toUpdate.setName(newName);

                System.out.print("Enter Category [" + toUpdate.getCategory() + "]: ");
                String newCat = scanner.nextLine().trim();
                if (!newCat.isEmpty()) toUpdate.setCategory(newCat);

                System.out.print("Enter Price [" + toUpdate.getPrice() + "]: ");
                String newPriceStr = scanner.nextLine().trim();
                if (!newPriceStr.isEmpty()) toUpdate.setPrice(new BigDecimal(newPriceStr));

                System.out.print("Enter Stock Quantity [" + toUpdate.getStockQuantity() + "]: ");
                String newStockStr = scanner.nextLine().trim();
                if (!newStockStr.isEmpty()) toUpdate.setStockQuantity(Integer.parseInt(newStockStr));

                productService.updateProduct(toUpdate);
                System.out.println("Product successfully updated.");
                break;
            case "5":
                System.out.print("Enter Product ID to delete: ");
                long delId = Long.parseLong(scanner.nextLine().trim());
                productService.deleteProduct(delId);
                System.out.println("Product deleted successfully.");
                break;
            default:
                System.out.println("Invalid selection.");
        }
    }

    private static void handleCustomerMenu(Scanner scanner, CustomerService customerService) {
        System.out.println("\n--- Customer Management ---");
        System.out.println("1. List All Customers");
        System.out.println("2. Register New Customer");
        System.out.print("Choose action: ");
        String opt = scanner.nextLine().trim();

        switch (opt) {
            case "1":
                List<Customer> customers = customerService.getAllCustomers();
                if (customers.isEmpty()) {
                    System.out.println("No customers registered yet.");
                } else {
                    customers.forEach(System.out::println);
                }
                break;
            case "2":
                System.out.print("Enter Customer Name: ");
                String name = scanner.nextLine().trim();
                System.out.print("Enter Customer Email: ");
                String email = scanner.nextLine().trim();
                System.out.print("Enter Customer Phone (e.g., +84912345678): ");
                String phone = scanner.nextLine().trim();

                Customer created = customerService.createCustomer(new Customer(name, email, phone));
                System.out.println("Customer registered: " + created);
                break;
            default:
                System.out.println("Invalid selection.");
        }
    }

    private static void handleOrderCheckout(Scanner scanner, ProductService productService, 
                                            CustomerService customerService, OrderService orderService,
                                            InvoiceExporter invoiceExporter) throws InsufficientStockException {
        System.out.println("\n--- Order Checkout ---");
        System.out.print("Enter Customer ID: ");
        long customerId = Long.parseLong(scanner.nextLine().trim());
        // Verify customer
        customerService.getCustomerById(customerId);

        List<OrderItem> items = new ArrayList<>();
        boolean adding = true;

        while (adding) {
            System.out.print("Enter Product SKU to add: ");
            String sku = scanner.nextLine().trim();
            Product p = productService.getProductBySku(sku);

            System.out.printf("Product Found: %s. Available Stock: %d\n", p.getName(), p.getStockQuantity());
            System.out.print("Enter Quantity to order: ");
            int qty = Integer.parseInt(scanner.nextLine().trim());

            items.add(new OrderItem(p.getId(), qty, p.getPrice()));

            System.out.print("Add another item? (y/n): ");
            String next = scanner.nextLine().trim().toLowerCase();
            if (!"y".equals(next)) {
                adding = false;
            }
        }

        // Apply discount policy
        System.out.println("\nSelect Discount Policy:");
        System.out.println("1. No Discount");
        System.out.println("2. 10% Percentage Discount");
        System.out.println("3. Bulk Discount (15% off for items with quantity >= 5)");
        System.out.print("Choose option: ");
        String discOpt = scanner.nextLine().trim();

        DiscountPolicy discountPolicy = new NoDiscount();
        if ("2".equals(discOpt)) {
            discountPolicy = new PercentageDiscount(BigDecimal.valueOf(0.10));
        } else if ("3".equals(discOpt)) {
            discountPolicy = new BulkDiscount(5, BigDecimal.valueOf(0.15));
        }

        Order order = orderService.placeOrder(customerId, items, discountPolicy);
        System.out.println("\n[SUCCESS] Checkout completed successfully! Order ID: " + order.getId());
        System.out.println(order);
        
        // Export Invoice to output directory
        invoiceExporter.exportInvoice(order);
        System.out.println("Invoice successfully exported under output/ folder.");
    }

    private static void handleReports(Scanner scanner, ReportService reportService, ReportExporter reportExporter) {
        System.out.println("\n--- Sales Reports & Analytics ---");
        System.out.println("1. Metrics Summary for Period");
        System.out.println("2. Top 5 Best-Selling Products");
        System.out.println("3. Revenue Breakdown by Category");
        System.out.println("4. Low Stock Alerts");
        System.out.print("Choose option: ");
        String opt = scanner.nextLine().trim();

        LocalDateTime start = null;
        LocalDateTime end = null;

        if ("1".equals(opt) || "2".equals(opt) || "3".equals(opt)) {
            System.out.print("Filter by period? (y/n): ");
            String filter = scanner.nextLine().trim().toLowerCase();
            if ("y".equals(filter)) {
                start = askDateTime(scanner, "Enter start date (yyyy-MM-dd HH:mm): ");
                end = askDateTime(scanner, "Enter end date (yyyy-MM-dd HH:mm): ");
            }
        }

        switch (opt) {
            case "1":
                BigDecimal revenue = reportService.getTotalRevenueInPeriod(start, end);
                long orderCount = reportService.getOrderCountInPeriod(start, end);
                System.out.println("\n=== SUMMARY METRICS ===");
                System.out.println("Total Orders:      " + orderCount);
                System.out.println("Total Revenue:     $" + String.format("%,.2f", revenue.doubleValue()));
                break;
            case "2":
                List<Map.Entry<Product, Integer>> topProducts = reportService.getTopNBestSellingProducts(5, start, end);
                System.out.println("\n=== TOP 5 BEST-SELLING PRODUCTS ===");
                if (topProducts.isEmpty()) {
                    System.out.println("No sales records available.");
                } else {
                    int rank = 1;
                    for (Map.Entry<Product, Integer> entry : topProducts) {
                        System.out.printf(" %d. SKU: %-10s Name: %-25s Qty: %d\n", 
                                rank++, entry.getKey().getSku(), entry.getKey().getName(), entry.getValue());
                    }
                }
                break;
            case "3":
                Map<String, BigDecimal> categoryRevenue = reportService.getRevenueByCategory(start, end);
                System.out.println("\n=== REVENUE BY CATEGORY ===");
                if (categoryRevenue.isEmpty()) {
                    System.out.println("No sales records available.");
                } else {
                    categoryRevenue.forEach((cat, rev) -> 
                        System.out.printf(" - %-20s : $%,.2f\n", cat, rev.doubleValue())
                    );
                }
                break;
            case "4":
                System.out.print("Enter low stock threshold [Default 10]: ");
                String threshStr = scanner.nextLine().trim();
                int threshold = threshStr.isEmpty() ? 10 : Integer.parseInt(threshStr);
                List<Product> lowStock = reportService.getLowStockProducts(threshold);
                System.out.println("\n=== LOW STOCK PRODUCTS ===");
                if (lowStock.isEmpty()) {
                    System.out.println("All products have healthy inventory levels.");
                } else {
                    lowStock.forEach(p -> 
                        System.out.printf(" - SKU: %-10s Name: %-25s Stock: %d\n", 
                                p.getSku(), p.getName(), p.getStockQuantity())
                    );
                }
                break;
            default:
                System.out.println("Invalid selection.");
        }
    }

    private static void handleImportExport(Scanner scanner, CsvImporter csvImporter, ReportExporter reportExporter) {
        System.out.println("\n--- Import/Export Data ---");
        System.out.println("1. Import Products from CSV File");
        System.out.println("2. Export Sales & Inventory Report to File");
        System.out.print("Choose action: ");
        String opt = scanner.nextLine().trim();

        switch (opt) {
            case "1":
                System.out.print("Enter CSV File Path [Default: src/main/resources/products.csv]: ");
                String path = scanner.nextLine().trim();
                if (path.isEmpty()) {
                    path = "src/main/resources/products.csv";
                }
                int count = csvImporter.importProducts(path);
                System.out.printf("Success! Imported/updated %d products.\n", count);
                break;
            case "2":
                String filePath = reportExporter.exportSalesReport(null, null);
                System.out.println("Report exported successfully to: " + filePath);
                break;
            default:
                System.out.println("Invalid selection.");
        }
    }

    private static void handleFlashSaleSimulator(Scanner scanner, FlashSaleSimulator flashSaleSimulator) {
        System.out.println("\n--- Flash Sale Concurrency Simulator ---");
        System.out.println("1. Run with LOCKING (Safe checkout - prevents overselling & DB conflicts)");
        System.out.println("2. Run WITHOUT LOCKING (Unsafe checkout - triggers SQLite busy lock errors)");
        System.out.print("Choose mode: ");
        String mode = scanner.nextLine().trim();

        if ("1".equals(mode)) {
            flashSaleSimulator.runSimulation(true);
        } else if ("2".equals(mode)) {
            flashSaleSimulator.runSimulation(false);
        } else {
            System.out.println("Invalid selection.");
        }
    }

    private static LocalDateTime askDateTime(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                return LocalDateTime.parse(input, DATE_FORMATTER);
            } catch (DateTimeParseException e) {
                System.out.println("Incorrect format. Please use: yyyy-MM-dd HH:mm (e.g. 2026-06-28 14:00)");
            }
        }
    }
}
