-- One-time, duplicate-safe seed script for Railway MySQL
-- Run AFTER database/schema.sql inside your Railway MYSQLDATABASE database.
-- Each book is inserted ONLY if a matching (title, author) row does not already exist.

INSERT INTO books (title, author, category, quantity)
SELECT 'Java Programming', 'James Gosling', 'Programming', 5
WHERE NOT EXISTS (
    SELECT 1 FROM books WHERE title = 'Java Programming' AND author = 'James Gosling'
);

INSERT INTO books (title, author, category, quantity)
SELECT 'Python Basics', 'John Smith', 'Programming', 3
WHERE NOT EXISTS (
    SELECT 1 FROM books WHERE title = 'Python Basics' AND author = 'John Smith'
);

INSERT INTO books (title, author, category, quantity)
SELECT 'Database Management', 'Korth', 'Database', 4
WHERE NOT EXISTS (
    SELECT 1 FROM books WHERE title = 'Database Management' AND author = 'Korth'
);
