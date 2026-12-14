package com.library.util;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Helper for securely hashing and verifying user passwords using BCrypt.
 * Passwords are never stored as plain text in MySQL.
 */
public class PasswordUtil {

    public static String hashPassword(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(10));
    }

    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        return BCrypt.checkpw(plainPassword, storedHash);
    }

    /**
     * Convenience main method so students can generate a BCrypt hash from the command line
     * when adding a new admin account directly in MySQL.
     */
    public static void main(String[] args) {
        if (args.length == 0 || args[0].isBlank()) {
            System.out.println("Usage: java com.library.util.PasswordUtil <plainPassword>");
            return;
        }
        System.out.println(hashPassword(args[0]));
    }
}
