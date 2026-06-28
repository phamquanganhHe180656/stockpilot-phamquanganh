package com.stockpilot.service;

import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.model.Customer;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.util.InputValidator;

import java.util.List;
import java.util.Optional;

public class CustomerService {
    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public Customer createCustomer(Customer customer) {
        if (customer == null) {
            throw new IllegalArgumentException("Customer cannot be null");
        }

        // Validate formats using regex
        InputValidator.validateEmail(customer.getEmail());
        InputValidator.validatePhone(customer.getPhone());

        // Check for duplicate email
        Optional<Customer> existing = customerRepository.findByEmail(customer.getEmail());
        if (existing.isPresent()) {
            throw new InvalidInputException("Customer email already registered: " + customer.getEmail());
        }

        return customerRepository.save(customer);
    }

    public Customer getCustomerById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new InvalidInputException("Customer not found with ID: " + id));
    }

    public Customer getCustomerByEmail(String email) {
        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new InvalidInputException("Customer not found with Email: " + email));
    }

    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    public void updateCustomer(Customer customer) {
        if (customer == null || customer.getId() == null) {
            throw new IllegalArgumentException("Customer and Customer ID cannot be null for updates");
        }

        // Validate formats
        InputValidator.validateEmail(customer.getEmail());
        InputValidator.validatePhone(customer.getPhone());

        // Check existence
        Customer existing = getCustomerById(customer.getId());

        // Check email uniqueness if modified
        if (!existing.getEmail().equalsIgnoreCase(customer.getEmail())) {
            Optional<Customer> other = customerRepository.findByEmail(customer.getEmail());
            if (other.isPresent()) {
                throw new InvalidInputException("Customer email already registered: " + customer.getEmail());
            }
        }

        customerRepository.update(customer);
    }

    public void deleteCustomer(Long id) {
        getCustomerById(id);
        customerRepository.deleteById(id);
    }
}
