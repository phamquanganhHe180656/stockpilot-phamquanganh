package com.stockpilot.util;

import com.stockpilot.exception.DataAccessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

public class DatabaseConnectionHelper {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseConnectionHelper.class);
    private static final String DB_DIR = "db";
    private static final String DB_URL = "jdbc:sqlite:" + DB_DIR + "/stockpilot.db";

    static {
        try {
            // Ensure the db directory exists
            Files.createDirectories(Paths.get(DB_DIR));
            // Load the SQLite JDBC driver
            Class.forName("org.xerial.sqlite-jdbc");
        } catch (IOException e) {
            logger.error("Failed to create database directory", e);
            throw new DataAccessException("Could not initialize database directory", e);
        } catch (ClassNotFoundException e) {
            logger.error("SQLite JDBC driver not found", e);
            throw new DataAccessException("SQLite JDBC driver not found", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(DB_URL);
        // Explicitly enable foreign keys for SQLite connection
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    public static void initializeDatabase() {
        logger.info("Initializing database schema...");
        try (InputStream is = DatabaseConnectionHelper.class.getClassLoader().getResourceAsStream("schema.sql")) {
            if (is == null) {
                throw new DataAccessException("Database schema file 'schema.sql' not found in resources");
            }
            
            String sqlSchema;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                sqlSchema = reader.lines().collect(Collectors.joining("\n"));
            }

            // Split by semicolon and execute each statement
            try (Connection conn = getConnection();
                 Statement stmt = conn.createStatement()) {
                
                String[] statements = sqlSchema.split(";");
                for (String sql : statements) {
                    if (sql != null && !sql.trim().isEmpty()) {
                        stmt.execute(sql.trim());
                    }
                }
                logger.info("Database schema initialized successfully.");
            }
        } catch (IOException e) {
            logger.error("Failed to read schema.sql file", e);
            throw new DataAccessException("Failed to read database schema script", e);
        } catch (SQLException e) {
            logger.error("Failed to execute database schema script", e);
            throw new DataAccessException("Failed to execute database schema script", e);
        }
    }
}
