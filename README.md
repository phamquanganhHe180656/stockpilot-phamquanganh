# StockPilot - Warehouse & Order Management System

StockPilot is a layered console (CLI) Java application designed for inventory management, customer registration, checkout processing, and stream-based sales reporting. It persists data to a local relational SQLite database using JDBC, supports custom file input/output (CSV), and implements thread-safe checkout concurrency.

---

## 🚀 Tech Stack & Setup

*   **Language:** Java 17+ (LTS)
*   **Build Tool:** Maven 3.9+
*   **Database:** SQLite (file-based, stored at `db/stockpilot.db`)
*   **Testing:** JUnit 5 (Jupiter)
*   **Logging:** SLF4J + Logback Classic

### How to Compile and Run

1.  **Compile & Run Directly (Development Mode):**
    ```bash
    mvn exec:java
    ```

2.  **Package & Run Executable JAR:**
    ```bash
    mvn clean package
    java -jar target/stockpilot-1.0.0.jar
    ```

3.  **Execute Unit Tests:**
    ```bash
    mvn clean test
    ```

---

## 📊 Database Schema Description

The SQLite database files are initialized automatically on startup at `db/stockpilot.db` by executing `src/main/resources/schema.sql`.

*   **`customers`**: Holds customer records.
    *   `id` (INTEGER, PK, Auto-increment): Unique identifier.
    *   `name` (TEXT, Not Null): Full name.
    *   `email` (TEXT, Unique, Not Null): Unique email validated via regex.
    *   `phone` (TEXT, Not Null): Validated contact phone.
*   **`products`**: Holds product details and stock status.
    *   `id` (INTEGER, PK, Auto-increment): Unique identifier.
    *   `sku` (TEXT, Unique, Not Null): Unique Stock Keeping Unit validated via regex (`AAA-1234`).
    *   `name` (TEXT, Not Null): Product name.
    *   `category` (TEXT, Not Null): Product category.
    *   `price` (REAL, Not Null): Product unit price (mapped to `BigDecimal`).
    *   `stock_quantity` (INTEGER, Not Null): Available items in inventory.
*   **`orders`**: Keeps trace of sales receipts.
    *   `id` (INTEGER, PK, Auto-increment): Unique order receipt identifier.
    *   `customer_id` (INTEGER, Not Null, FK): Links to `customers(id)`.
    *   `order_date` (TEXT, Not Null): ISO-8601 formatted date string.
    *   `total_amount` (REAL, Not Null): Invoice amount after discount calculations.
*   **`order_items`**: Map detail lines for each order.
    *   `id` (INTEGER, PK, Auto-increment): Unique identifier.
    *   `order_id` (INTEGER, Not Null, FK): Links to `orders(id)` with `ON DELETE CASCADE`.
    *   `product_id` (INTEGER, Not Null, FK): Links to `products(id)`.
    *   `quantity` (INTEGER, Not Null): Number of items bought.
    *   `unit_price` (REAL, Not Null): Purchase unit price.

---

## ⚡ Concurrency & Race-Condition Write-up

### 1. The Concurrency Problem (Race Condition)
During high-traffic events (e.g. Flash Sales), multiple threads try to buy the same limited-stock product concurrently. 
Without synchronization:
1.  **Overselling:** Two threads check the stock of a product (say, stock = 1). Both threads find `stock >= requested_qty` and proceed to decrement the stock and insert orders. The stock drops to `-1`, resulting in overselling.
2.  **SQLite Lock Failures:** SQLite is a file-based database that locks the database during write transactions. Multiple threads executing write operations concurrently fail with `SQLITE_BUSY: database is locked` exceptions, crashing transactions mid-way.

### 2. The Solution (Thread Serialization)
To solve both issues:
*   We implemented a Java-level `ReentrantLock` in `OrderService.placeOrder`.
*   When placing an order, the lock is acquired, forcing concurrent checkout threads to execute **sequentially**.
*   This guarantees that the stock-checking and decrementing operations are completely atomic. 
*   It prevents multiple write threads from colliding in SQLite, eliminating `SQLITE_BUSY` errors and ensuring that final stock counts are correct (never going below zero).

---

## ✅ Feature Checklist

### Pass Tier
- [x] **Maven Setup:** Packages runnable fat JAR (`mvn clean package`) and compiles cleanly.
- [x] **Encapsulation & OOP:** Entities (`Product`, `Customer`, `Order`, `OrderItem`) protect fields via getters/setters and validate in constructors. Subtypes apply `DiscountPolicy` polymorphically.
- [x] **JDBC & SQLite:** Full persistence of catalog and orders.
- [x] **Checkout Stock Decrement:** Stock check occurs before decrementing.
- [x] **Error Resiliency:** CLI handles errors without crashing using custom exception catching.
- [x] **Regex Validations:** SKU (`^[A-Z]{3}-\d{4}$`), email, and phone formats validated via Regex.
- [x] **Generic Repository Pattern:** Inherits common CRUD methods via a generic `Repository<T, ID>`.

### Good Tier
- [x] **JDBC Transactions:** Atomic checkout commits orders and items, and updates stock. Rolls back completely on failures.
- [x] **Java Stream Reports:** Generates revenue and bestseller statistics using Stream API groupings.
- [x] **File I/O:** Custom CSV imports and prints formatted invoices under `output/`.
- [x] **Lambdas & Functional Interfaces:** Dynamically computes pricing using `@FunctionalInterface PricingRule`.

### Excellent Tier
- [x] **Flash Sale Simulator:** Multi-threaded stress simulation comparing unsafe vs locked checkout execution.
- [x] **Robust Test Suite:** 8 tests under JUnit 5 covering validation formats, discount calculations, stream reports, and transaction rollbacks.
- [x] **Clean Architecture:** Strict boundaries (no JDBC in Service, no Business Logic in Main).
- [x] **Financial Accuracy:** Uses `BigDecimal` for all prices, subtotals, and total calculations.
- [x] **Background Snapshots:** Spawns a scheduled auto-export thread with JVM graceful shutdown hooks.
