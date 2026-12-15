package com.library.config;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * DBConnection manages JDBC connections to MySQL for both local and Railway deployments.
 *
 * Configuration priority (no database password is ever hardcoded in Java source code):
 * 1. Environment variables: DB_URL, DB_USER, DB_PASSWORD, and MYSQLDATABASE
 *    (plus Railway fallbacks MYSQLHOST, MYSQLPORT, MYSQLUSER, MYSQLPASSWORD when DB_* are unset)
 * 2. JVM system properties: -Ddb.url=..., -Ddb.user=..., -Ddb.password=...
 * 3. Classpath file: src/main/resources/db.properties (for local development)
 */
public class DBConnection {

    private static final String DEFAULT_LOCAL_DB = "digital_library";
    private static final String DEFAULT_USER = "root";
    private static final String JDBC_PARAMS = "useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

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
        String url = resolveJdbcUrl();
        String user = firstNonBlank(
                System.getenv("DB_USER"),
                System.getenv("MYSQLUSER"),
                System.getProperty("db.user"),
                FILE_PROPS.getProperty("db.user"),
                DEFAULT_USER
        );
        String password = firstNonBlank(
                System.getenv("DB_PASSWORD"),
                System.getenv("MYSQLPASSWORD"),
                System.getProperty("db.password"),
                FILE_PROPS.getProperty("db.password"),
                ""
        );

        if (password.isBlank()) {
            throw new SQLException(
                    "MySQL password is not configured. Set DB_PASSWORD environment variable "
                            + "or enter db.password in src/main/resources/db.properties.");
        }

        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Resolves the JDBC URL using DB_URL and Railway's MYSQLDATABASE variable.
     */
    private static String resolveJdbcUrl() {
        String dbName = firstNonBlank(
                System.getenv("MYSQLDATABASE"),
                System.getProperty("db.name"),
                DEFAULT_LOCAL_DB
        );

        String explicitUrl = firstNonBlank(
                System.getenv("DB_URL"),
                System.getProperty("db.url"),
                ""
        );
        if (!explicitUrl.isBlank()) {
            return appendDatabaseIfMissing(explicitUrl, dbName);
        }

        // If running on Railway with MYSQLHOST + MYSQLDATABASE (without DB_URL), build the JDBC URL
        String railwayHost = System.getenv("MYSQLHOST");
        if (railwayHost != null && !railwayHost.isBlank()) {
            String railwayPort = firstNonBlank(System.getenv("MYSQLPORT"), "3306");
            return "jdbc:mysql://" + railwayHost.trim() + ":" + railwayPort + "/" + dbName + "?" + JDBC_PARAMS;
        }

        String fileUrl = FILE_PROPS.getProperty("db.url");
        if (fileUrl != null && !fileUrl.isBlank()) {
            return appendDatabaseIfMissing(fileUrl.trim(), dbName);
        }

        return "jdbc:mysql://localhost:3306/" + dbName + "?" + JDBC_PARAMS;
    }

    /**
     * Ensures a JDBC URL like "jdbc:mysql://host:3306" or "jdbc:mysql://host:3306?useSSL=false"
     * receives "/<MYSQLDATABASE>" if no database name is present yet.
     */
    private static String appendDatabaseIfMissing(String url, String dbName) {
        int queryIdx = url.indexOf('?');
        String base = queryIdx >= 0 ? url.substring(0, queryIdx) : url;
        String query = queryIdx >= 0 ? url.substring(queryIdx) : "";

        int schemeEnd = base.indexOf("://");
        if (schemeEnd < 0) {
            return url;
        }
        int slashIdx = base.indexOf('/', schemeEnd + 3);
        if (slashIdx < 0) {
            return base + "/" + dbName + query;
        }
        if (slashIdx == base.length() - 1) {
            return base + dbName + query;
        }
        return url;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return "";
    }
}
