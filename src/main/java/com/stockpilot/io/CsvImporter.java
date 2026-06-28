package com.stockpilot.io;

import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.model.Product;
import com.stockpilot.service.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.math.BigDecimal;

public class CsvImporter {
    private static final Logger logger = LoggerFactory.getLogger(CsvImporter.class);
    private final ProductService productService;

    public CsvImporter(ProductService productService) {
        this.productService = productService;
    }

    public int importProducts(String filePath) {
        int successCount = 0;
        int lineCount = 0;
        
        File file = new File(filePath);
        if (!file.exists()) {
            logger.error("CSV catalog file not found: {}", filePath);
            throw new InvalidInputException("CSV file not found: " + filePath);
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            // Read header row
            String header = reader.readLine();
            if (header == null) {
                logger.warn("The CSV file is empty");
                return 0;
            }
            
            while ((line = reader.readLine()) != null) {
                lineCount++;
                if (line.trim().isEmpty()) {
                    continue;
                }
                
                try {
                    // Columns: SKU, Name, Category, Price, StockQuantity
                    String[] tokens = line.split(",");
                    if (tokens.length < 5) {
                        logger.warn("Line {}: Invalid columns count. Expected 5, found {}. Content: {}", lineCount, tokens.length, line);
                        continue;
                    }
                    
                    String sku = tokens[0].trim();
                    String name = tokens[1].trim();
                    String category = tokens[2].trim();
                    BigDecimal price = new BigDecimal(tokens[3].trim());
                    int stockQuantity = Integer.parseInt(tokens[4].trim());
                    
                    try {
                        Product existing = productService.getProductBySku(sku);
                        // If SKU already exists, update its stock and price
                        existing.setPrice(price);
                        existing.setStockQuantity(existing.getStockQuantity() + stockQuantity);
                        productService.updateProduct(existing);
                        logger.info("Line {}: Product SKU {} already exists. Stock incremented.", lineCount, sku);
                        successCount++;
                    } catch (Exception e) {
                        // SKU does not exist, save new product
                        Product product = new Product(sku, name, category, price, stockQuantity);
                        productService.createProduct(product);
                        successCount++;
                    }
                } catch (Exception e) {
                    logger.error("Line {}: Failed to import row '{}'. Reason: {}", lineCount, line, e.getMessage());
                }
            }
        } catch (IOException e) {
            logger.error("Error reading CSV catalog file", e);
            throw new RuntimeException("Error reading CSV file", e);
        }
        
        return successCount;
    }
}
