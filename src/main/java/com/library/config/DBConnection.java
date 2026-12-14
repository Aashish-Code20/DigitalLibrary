package com.library.config;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * DBConnection manages JDBC connections to the MySQL `digital_library` database.
 *
 * Configuration priority (no database password is ever hardcoded in Java source code):
 * 1. Environment variables: DB_URL, DB_USER, DB_PASSWORD
 * 2. JVM system properties: -Ddb.url=..., -Ddb.user=..., -Ddb.password=...
 * 3. Classpath file: src/main/resources/db.properties
 */
public class DBConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/digital_library?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";

    private static final Properties FILE_PROPS = new Properties();

    // Load the MySQL JDBC driver and read db.properties once when the class is loaded.
    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ex) {
            throw new ExceptionInInitializerError("MySQL JDBC Driver not found on classpath: " + ex.getMessage());
        }

        try (InputStream input = DBConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (input != null) {
                FILE_PROPS.load(input);
            }
        } catch (IOException ex) {
            throw new ExceptionInInitializerError("Failed to read db.properties: " + ex.getMessage());
        }
    }

    /**
     * Opens and returns a fresh JDBC Connection to MySQL.
     * Callers should wrap the returned Connection in a try-with-resources block
     * (or close it in a finally block) so connections do not leak.
     */
    public static Connection getConnection() throws SQLException {
        String url = resolveSetting("DB_URL", "db.url", DEFAULT_URL);
        String user = resolveSetting("DB_USER", "db.user", DEFAULT_USER);
        String password = resolveSetting("DB_PASSWORD", "db.password", "");

        if (password == null || password.isBlank()) {
            throw new SQLException(
                    "MySQL password is not configured. Set DB_PASSWORD environment variable "
                            + "or enter db.password in src/main/resources/db.properties.");
        }

        return DriverManager.getConnection(url, user, password);
    }

    private static String resolveSetting(String envKey, String propKey, String defaultValue) {
        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue.trim();
        }
        String sysProp = System.getProperty(propKey);
        if (sysProp != null && !sysProp.isBlank()) {
            return sysProp.trim();
        }
        String fileValue = FILE_PROPS.getProperty(propKey);
        if (fileValue != null && !fileValue.isBlank()) {
            return fileValue.trim();
        }
        return defaultValue;
    }
}
