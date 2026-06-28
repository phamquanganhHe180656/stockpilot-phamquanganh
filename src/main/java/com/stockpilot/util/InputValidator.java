package com.stockpilot.util;

import com.stockpilot.exception.InvalidInputException;
import java.util.regex.Pattern;

public class InputValidator {
    private static final Pattern SKU_PATTERN = Pattern.compile("^[A-Z]{3}-\\d{4}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?\\d{9,15}$");

    public static void validateSku(String sku) {
        if (sku == null || !SKU_PATTERN.matcher(sku).matches()) {
            throw new InvalidInputException("Invalid SKU format. Must match AAA-1234 (e.g., ELE-1001). Received: " + sku);
        }
    }

    public static void validateEmail(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new InvalidInputException("Invalid email format. Received: " + email);
        }
    }

    public static void validatePhone(String phone) {
        if (phone == null || !PHONE_PATTERN.matcher(phone).matches()) {
            throw new InvalidInputException("Invalid phone format. Must be 9 to 15 digits optionally starting with '+'. Received: " + phone);
        }
    }
}
