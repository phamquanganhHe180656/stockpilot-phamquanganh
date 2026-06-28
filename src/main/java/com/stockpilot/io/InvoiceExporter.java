package com.stockpilot.io;

import com.stockpilot.model.Customer;
import com.stockpilot.model.Order;
import com.stockpilot.model.OrderItem;
import com.stockpilot.model.Product;
import com.stockpilot.service.CustomerService;
import com.stockpilot.service.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;

public class InvoiceExporter {
    private static final Logger logger = LoggerFactory.getLogger(InvoiceExporter.class);
    private static final String OUTPUT_DIR = "output";
    private final CustomerService customerService;
    private final ProductService productService;

    public InvoiceExporter(CustomerService customerService, ProductService productService) {
        this.customerService = customerService;
        this.productService = productService;
    }

    public void exportInvoice(Order order) {
        try {
            Files.createDirectories(Paths.get(OUTPUT_DIR));
            String filePath = OUTPUT_DIR + "/invoice_" + order.getId() + ".txt";
            
            Customer customer = customerService.getCustomerById(order.getCustomerId());
            
            try (PrintWriter writer = new PrintWriter(new FileWriter(filePath))) {
                writer.println("==================================================");
                writer.println("                   STOCKPILOT                     ");
                writer.println("                OFFICIAL INVOICE                  ");
                writer.println("==================================================");
                writer.printf("Order ID:    %d\n", order.getId());
                writer.printf("Order Date:  %s\n", order.getOrderDate().toString());
                writer.println("--------------------------------------------------");
                writer.println("CUSTOMER DETAILS:");
                writer.printf("Name:        %s\n", customer.getName());
                writer.printf("Email:       %s\n", customer.getEmail());
                writer.printf("Phone:       %s\n", customer.getPhone());
                writer.println("--------------------------------------------------");
                writer.println("ITEMS:");
                writer.printf("%-10s %-20s %-8s %-10s\n", "SKU", "Name", "Qty", "Price");
                
                BigDecimal subtotal = BigDecimal.ZERO;
                for (OrderItem item : order.getItems()) {
                    Product product = productService.getProductById(item.getProductId());
                    BigDecimal itemTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                    subtotal = subtotal.add(itemTotal);
                    
                    writer.printf("%-10s %-20s %-8d $%-9.2f\n", 
                            product.getSku(), 
                            product.getName().length() > 20 ? product.getName().substring(0, 17) + "..." : product.getName(), 
                            item.getQuantity(), 
                            item.getUnitPrice().doubleValue());
                }
                
                writer.println("--------------------------------------------------");
                writer.printf("Subtotal:                            $%,.2f\n", subtotal.doubleValue());
                BigDecimal discount = subtotal.subtract(order.getTotalAmount());
                writer.printf("Discount Applied:                    $%,.2f\n", discount.doubleValue());
                writer.printf("Final Total:                         $%,.2f\n", order.getTotalAmount().doubleValue());
                writer.println("==================================================");
                writer.println("          Thank you for shopping with us!         ");
                writer.println("==================================================");
            }
            logger.info("Invoice successfully exported to {}", filePath);
        } catch (IOException e) {
            logger.error("Failed to export invoice for order ID: {}", order.getId(), e);
            throw new RuntimeException("Failed to export invoice to file", e);
        }
    }
}
