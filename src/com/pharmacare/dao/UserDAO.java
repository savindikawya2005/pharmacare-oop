package com.pharmacare.dao;

import com.pharmacare.config.DBConnection;
import com.pharmacare.exception.DatabaseOperationException;
import com.pharmacare.model.user.Admin;
import com.pharmacare.model.user.Cashier;
import com.pharmacare.model.user.Pharmacist;
import com.pharmacare.model.user.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class UserDAO {

    public User findByUsername(String username) throws DatabaseOperationException {
        String sql = "SELECT id, full_name, phone, email, username, password_hash, role, active "
                   + "FROM users WHERE username = ?";
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = DBConnection.getConnection();
            ps = conn.prepareStatement(sql);
            ps.setString(1, username);
            rs = ps.executeQuery();
            if (rs.next()) {
                return mapRow(rs);
            }
            return null;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error looking up user by username.", e);
        } finally {
            DBConnection.closeQuietly(rs, ps, conn);
        }
    }

    public List<User> findAll() throws DatabaseOperationException {
        String sql = "SELECT id, full_name, phone, email, username, password_hash, role, active "
                   + "FROM users ORDER BY id";
        List<User> users = new ArrayList<>();
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;

        try {
            conn = DBConnection.getConnection();
            ps = conn.prepareStatement(sql);
            rs = ps.executeQuery();
            while (rs.next()) {
                users.add(mapRow(rs));
            }
            return users;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error listing users.", e);
        } finally {
            DBConnection.closeQuietly(rs, ps, conn);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String fullName = rs.getString("full_name");
        String phone = rs.getString("phone");
        String email = rs.getString("email");
        String username = rs.getString("username");
        String passwordHash = rs.getString("password_hash");
        boolean active = rs.getBoolean("active");
        String role = rs.getString("role");

        switch (role) {
            case "ADMIN":
                return new Admin(id, fullName, phone, email, username, passwordHash, active);
            case "PHARMACIST":
                return new Pharmacist(id, fullName, phone, email, username, passwordHash, active);
            case "CASHIER":
                return new Cashier(id, fullName, phone, email, username, passwordHash, active);
            default:
                throw new SQLException("Unknown user role in database: " + role);
        }
    }
}