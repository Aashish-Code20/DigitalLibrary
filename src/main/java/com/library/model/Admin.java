package com.library.model;

/**
 * Model class representing an administrator record from the `admins` table.
 */
public class Admin {
    private int adminId;
    private String fullName;
    private String username;
    private String email;
    private transient String passwordHash; // transient prevents Gson from serializing password hashes to JSON

    public int getAdminId() { return adminId; }
    public void setAdminId(int adminId) { this.adminId = adminId; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
}
