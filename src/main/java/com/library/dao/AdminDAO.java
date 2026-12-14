package com.library.dao;

import com.library.config.DBConnection;
import com.library.model.Admin;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * AdminDAO handles queries against the `admins` table for librarian/admin login.
 */
public class AdminDAO {

    /**
     * Looks up an admin by either username or email address.
     */
    public Admin findByUsernameOrEmail(String identifier) throws SQLException {
        String sql = "SELECT admin_id, full_name, username, email, password_hash "
                + "FROM admins WHERE username = ? OR email = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, identifier);
            ps.setString(2, identifier);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Admin admin = new Admin();
                    admin.setAdminId(rs.getInt("admin_id"));
                    admin.setFullName(rs.getString("full_name"));
                    admin.setUsername(rs.getString("username"));
                    admin.setEmail(rs.getString("email"));
                    admin.setPasswordHash(rs.getString("password_hash"));
                    return admin;
                }
            }
        }
        return null;
    }
}
