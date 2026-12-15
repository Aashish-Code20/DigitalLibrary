-- Digital Library Management System Database Schema (Railway & MySQL 8 Compatible)
-- IMPORTANT: Does NOT run CREATE DATABASE or USE.
-- Execute this script inside the target database selected by Railway (MYSQLDATABASE)
-- or your local database.

-- 1. Books table (matches existing local `books` structure)
CREATE TABLE IF NOT EXISTS books (
    book_id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(100),
    author VARCHAR(100),
    category VARCHAR(50),
    quantity INT
);

-- 2. Students table (for student registration and login)
CREATE TABLE IF NOT EXISTS students (
    student_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    roll_number VARCHAR(50) UNIQUE,
    department VARCHAR(100),
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3. Admins table (for librarian/admin login)
CREATE TABLE IF NOT EXISTS admins (
    admin_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    username VARCHAR(100) NOT NULL UNIQUE,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 4. Issued books table (tracks book issue and return transactions)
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

-- 5. Initial admin account (BCrypt hash; no weak default password exposed).
-- Before logging in on a public deployment, generate your own strong BCrypt hash with:
--   java -cp "target/classes:..." com.library.util.PasswordUtil "YourStrongPassword"
-- and replace the hash below or run:
--   UPDATE admins SET password_hash = '<YOUR_BCRYPT_HASH>' WHERE username = 'admin';
INSERT IGNORE INTO admins (full_name, username, email, password_hash)
VALUES (
    'Library Administrator',
    'admin',
    'admin@digitallibrary.local',
    '$2a$10$yEFlLck.CcVgeuAYD90kke7w.HR11MXy2yR9TaDXmkT0eL9xZ4X16'
);
