package com.stockpilot.io;

import com.stockpilot.model.Product;
import com.stockpilot.service.ReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

public class ReportExporter {
    private static final Logger logger = LoggerFactory.getLogger(ReportExporter.class);
    private static final String OUTPUT_DIR = "output";
    private final ReportService reportService;

    public ReportExporter(ReportService reportService) {
        this.reportService = reportService;
    }

    public String exportSalesReport(LocalDateTime start, LocalDateTime end) {
        try {
            Files.createDirectories(Paths.get(OUTPUT_DIR));
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String filePath = OUTPUT_DIR + "/sales_report_" + timestamp + ".txt";

            BigDecimal revenue = reportService.getTotalRevenueInPeriod(start, end);
            long ordersCount = reportService.getOrderCountInPeriod(start, end);
            List<Map.Entry<Product, Integer>> topProducts = reportService.getTopNBestSellingProducts(5, start, end);
            Map<String, BigDecimal> categoryRevenue = reportService.getRevenueByCategory(start, end);
            List<Product> lowStock = reportService.getLowStockProducts(10); // Standard alert threshold of 10

            try (PrintWriter writer = new PrintWriter(new FileWriter(filePath))) {
                writer.println("==================================================");
                writer.println("               STOCKPILOT SALES REPORT            ");
                writer.println("==================================================");
                writer.printf("Generated:   %s\n", LocalDateTime.now().toString());
                writer.printf("Start Date:  %s\n", start != null ? start.toString() : "Beginning");
                writer.printf("End Date:    %s\n", end != null ? end.toString() : "Present");
                writer.println("--------------------------------------------------");
                writer.println("SUMMARY METRICS:");
                writer.printf("Total Orders:      %d\n", ordersCount);
                writer.printf("Total Revenue:     $%,.2f\n", revenue.doubleValue());
                writer.println("--------------------------------------------------");
                writer.println("REVENUE BY CATEGORY:");
                if (categoryRevenue.isEmpty()) {
                    writer.println("No data available.");
                } else {
                    categoryRevenue.forEach((cat, rev) -> 
                        writer.printf(" - %-20s : $%,.2f\n", cat, rev.doubleValue())
                    );
                }
                writer.println("--------------------------------------------------");
                writer.println("TOP-5 BEST SELLING PRODUCTS:");
                if (topProducts.isEmpty()) {
                    writer.println("No data available.");
                } else {
                    int rank = 1;
                    for (Map.Entry<Product, Integer> entry : topProducts) {
                        writer.printf(" %d. SKU: %-10s Name: %-20s Qty: %d\n", 
                                rank++, 
                                entry.getKey().getSku(), 
                                entry.getKey().getName(), 
                                entry.getValue());
                    }
                }
                writer.println("--------------------------------------------------");
                writer.println("LOW STOCK ALERT (Quantity < 10):");
                if (lowStock.isEmpty()) {
                    writer.println("All product stock levels are healthy.");
                } else {
                    for (Product p : lowStock) {
                        writer.printf(" SKU: %-10s Name: %-20s Stock: %d\n", 
                                p.getSku(), 
                                p.getName(), 
                                p.getStockQuantity());
                    }
                }
                writer.println("==================================================");
            }
            logger.info("Sales report successfully exported to {}", filePath);
            return filePath;
        } catch (IOException e) {
            logger.error("Failed to export sales report", e);
            throw new RuntimeException("Failed to export sales report to file", e);
        }
    }
}
