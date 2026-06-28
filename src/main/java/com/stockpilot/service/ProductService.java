package com.stockpilot.service;

import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.exception.ProductNotFoundException;
import com.stockpilot.model.Product;
import com.stockpilot.repository.ProductRepository;
import com.stockpilot.util.InputValidator;

import java.util.List;
import java.util.Optional;

public class ProductService {
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public Product createProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Product cannot be null");
        }
        
        // Validate SKU format
        InputValidator.validateSku(product.getSku());
        
        // Check for duplicate SKU
        Optional<Product> existing = productRepository.findBySku(product.getSku());
        if (existing.isPresent()) {
            throw new InvalidInputException("Product SKU already exists: " + product.getSku());
        }

        return productRepository.save(product);
    }

    public Product getProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with ID: " + id));
    }

    public Product getProductBySku(String sku) {
        return productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with SKU: " + sku));
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public void updateProduct(Product product) {
        if (product == null || product.getId() == null) {
            throw new IllegalArgumentException("Product and Product ID cannot be null for updates");
        }
        
        // Validate inputs
        InputValidator.validateSku(product.getSku());
        
        // Check if product exists
        Product existing = getProductById(product.getId());
        
        // Check if SKU is changing and if new SKU is already taken by another product
        if (!existing.getSku().equals(product.getSku())) {
            Optional<Product> other = productRepository.findBySku(product.getSku());
            if (other.isPresent()) {
                throw new InvalidInputException("Product SKU already exists: " + product.getSku());
            }
        }

        productRepository.update(product);
    }

    public void deleteProduct(Long id) {
        // Check existence
        getProductById(id);
        productRepository.deleteById(id);
    }
}
