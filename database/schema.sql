-- Digital Library Management System Database Schema
-- Preserves existing `digital_library` database and `books` table.

CREATE DATABASE IF NOT EXISTS digital_library;
USE digital_library;

-- Existing books table structure (preserved without altering or deleting records)
CREATE TABLE IF NOT EXISTS books (
    book_id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(100),
    author VARCHAR(100),
    category VARCHAR(50),
    quantity INT
);

-- Additional table: students (for student registration and login)
CREATE TABLE IF NOT EXISTS students (
    student_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    roll_number VARCHAR(50) UNIQUE,
    department VARCHAR(100),
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Additional table: admins (for librarian/admin login)
CREATE TABLE IF NOT EXISTS admins (
    admin_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    username VARCHAR(100) NOT NULL UNIQUE,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Additional table: issued_books (tracks book issue and return transactions)
CREATE TABLE IF NOT EXISTS issued_books (
    issue_id INT AUTO_INCREMENT PRIMARY KEY,
    book_id INT NOT NULL,
    student_id INT NOT NULL,
    issue_date DATE NOT NULL,
    due_date DATE NOT NULL,
    return_date DATE NULL,
    status ENUM('ISSUED', 'RETURNED') NOT NULL DEFAULT 'ISSUED',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_issued_book FOREIGN KEY (book_id) REFERENCES books(book_id),
    CONSTRAINT fk_issued_student FOREIGN KEY (student_id) REFERENCES students(student_id)
);

-- Seed a default librarian/admin account (username: admin, password: changed to BCrypt of admin123)
-- Only inserts if 'admin' does not already exist.
INSERT IGNORE INTO admins (full_name, username, email, password_hash)
VALUES ('Library Administrator', 'admin', 'admin@digitallibrary.local', '$2a$10$xCFEXU95XmMTPT8T3LxWaOVeRCzFkOcj6JylVxlCe9KORkLQcYK.u');
