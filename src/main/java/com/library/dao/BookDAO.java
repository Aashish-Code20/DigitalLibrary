package com.library.dao;

import com.library.config.DBConnection;
import com.library.model.Book;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * BookDAO handles all JDBC database operations for the `books` table.
 * It uses PreparedStatement for every SQL query to prevent SQL injection.
 */
public class BookDAO {

    /**
     * Fetches all books (or filters by title, author, or category when search is provided).
     * Dynamically calculates issued and available copies from the `issued_books` table
     * so the existing `books.quantity` column stays intact as total stock.
     */
    public List<Book> getBooks(String search) throws SQLException {
        String sql = "SELECT b.book_id, b.title, b.author, b.category, "
                + "COALESCE(b.quantity, 0) AS quantity, "
                + "COUNT(ib.issue_id) AS issued_copies, "
                + "GREATEST(COALESCE(b.quantity, 0) - COUNT(ib.issue_id), 0) AS available_copies "
                + "FROM books b "
                + "LEFT JOIN issued_books ib ON b.book_id = ib.book_id AND ib.status = 'ISSUED' "
                + "WHERE (? IS NULL OR b.title LIKE ? OR b.author LIKE ? OR b.category LIKE ?) "
                + "GROUP BY b.book_id, b.title, b.author, b.category, b.quantity "
                + "ORDER BY b.book_id ASC";

        String term = (search == null || search.isBlank()) ? null : "%" + search.trim() + "%";
        List<Book> books = new ArrayList<>();

        // try-with-resources automatically closes Connection, PreparedStatement, and ResultSet
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, term);
            ps.setString(2, term);
            ps.setString(3, term);
            ps.setString(4, term);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    books.add(mapRow(rs));
                }
            }
        }
        return books;
    }

    /**
     * Inserts a new book into the `books` table and sets the generated book_id on the Book object.
     */
    public int addBook(Book book) throws SQLException {
        String sql = "INSERT INTO books (title, author, category, quantity) VALUES (?, ?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, book.getTitle());
            ps.setString(2, book.getAuthor());
            ps.setString(3, book.getCategory());
            ps.setInt(4, book.getQuantity());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    book.setBookId(id);
                    return id;
                }
            }
        }
        return 0;
    }

    /**
     * Updates an existing book's title, author, category, and total quantity.
     * Prevents reducing total quantity below the number of copies currently issued to students.
     */
    public boolean updateBook(Book book) throws SQLException {
        String countSql = "SELECT COUNT(*) FROM issued_books WHERE book_id = ? AND status = 'ISSUED'";
        String updateSql = "UPDATE books SET title = ?, author = ?, category = ?, quantity = ? WHERE book_id = ?";

        try (Connection con = DBConnection.getConnection()) {
            // Check how many copies are currently issued before changing quantity
            try (PreparedStatement countPs = con.prepareStatement(countSql)) {
                countPs.setInt(1, book.getBookId());
                try (ResultSet rs = countPs.executeQuery()) {
                    if (rs.next()) {
                        int activeIssued = rs.getInt(1);
                        if (book.getQuantity() < activeIssued) {
                            throw new IllegalArgumentException(
                                    "Total quantity (" + book.getQuantity()
                                            + ") cannot be less than currently issued copies (" + activeIssued + ").");
                        }
                    }
                }
            }

            try (PreparedStatement updatePs = con.prepareStatement(updateSql)) {
                updatePs.setString(1, book.getTitle());
                updatePs.setString(2, book.getAuthor());
                updatePs.setString(3, book.getCategory());
                updatePs.setInt(4, book.getQuantity());
                updatePs.setInt(5, book.getBookId());
                return updatePs.executeUpdate() == 1;
            }
        }
    }

    /**
     * Deletes a book from `books` inside a transaction.
     * Blocks deletion if any copies are currently issued; otherwise removes old RETURNED history first.
     */
    public boolean deleteBook(int bookId) throws SQLException {
        String activeSql = "SELECT COUNT(*) FROM issued_books WHERE book_id = ? AND status = 'ISSUED'";
        String cleanHistorySql = "DELETE FROM issued_books WHERE book_id = ? AND status = 'RETURNED'";
        String deleteBookSql = "DELETE FROM books WHERE book_id = ?";

        Connection con = null;
        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false); // Start transaction

            try (PreparedStatement checkPs = con.prepareStatement(activeSql)) {
                checkPs.setInt(1, bookId);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        con.rollback();
                        throw new IllegalStateException(
                                "Cannot delete this book because one or more copies are currently issued.");
                    }
                }
            }

            try (PreparedStatement cleanPs = con.prepareStatement(cleanHistorySql)) {
                cleanPs.setInt(1, bookId);
                cleanPs.executeUpdate();
            }

            boolean deleted;
            try (PreparedStatement deletePs = con.prepareStatement(deleteBookSql)) {
                deletePs.setInt(1, bookId);
                deleted = deletePs.executeUpdate() == 1;
            }

            con.commit(); // Commit both deletes together
            return deleted;
        } catch (SQLException | RuntimeException ex) {
            if (con != null) {
                try { con.rollback(); } catch (SQLException ignored) {}
            }
            throw ex;
        } finally {
            if (con != null) {
                try { con.close(); } catch (SQLException ignored) {}
            }
        }
    }

    private Book mapRow(ResultSet rs) throws SQLException {
        Book book = new Book();
        book.setBookId(rs.getInt("book_id"));
        book.setTitle(rs.getString("title"));
        book.setAuthor(rs.getString("author"));
        book.setCategory(rs.getString("category"));
        book.setQuantity(rs.getInt("quantity"));
        book.setIssuedCopies(rs.getInt("issued_copies"));
        book.setAvailableCopies(rs.getInt("available_copies"));
        return book;
    }
}
