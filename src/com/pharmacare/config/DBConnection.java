package com.pharmacare.config;

import com.pharmacare.exception.DatabaseOperationException;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Properties;

public class DBConnection {
    private static final String CONFIG_PATH = "config/db.properties";
    private static String url;
    private static String username;
    private static String password;
    private static boolean loaded = false;

    private DBConnection() {
        // Prevent instantiation
    }

    private static void loadConfig() throws DatabaseOperationException {
        if (loaded) {
            return;
        }
        Properties props = new Properties();
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(CONFIG_PATH);
            props.load(fis);
            url = props.getProperty("db.url");
            username = props.getProperty("db.username");
            password = props.getProperty("db.password");
            Class.forName("com.mysql.cj.jdbc.Driver");
            loaded = true;
        } catch (IOException | ClassNotFoundException e) {
            throw new DatabaseOperationException(
                "Failed to load database configuration or JDBC driver. Check config/db.properties and lib/.", e);
        } finally {
            if (fis != null) {
                try {
                    fis.close();
                } catch (IOException ignored) {
                    // Nothing to recover on close
                }
            }
        }
    }

    public static Connection getConnection() throws DatabaseOperationException {
        loadConfig();
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            throw new DatabaseOperationException("Could not connect to MySQL database.", e);
        }
    }

    public static void closeQuietly(ResultSet rs, PreparedStatement ps, Connection conn) {
        if (rs != null) {
            try { rs.close(); } catch (SQLException ignored) {}
        }
        if (ps != null) {
            try { ps.close(); } catch (SQLException ignored) {}
        }
        if (conn != null) {
            try { conn.close(); } catch (SQLException ignored) {}
        }
    }
}