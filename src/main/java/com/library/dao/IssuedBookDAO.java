package com.library.dao;

import com.library.config.DBConnection;
import com.library.model.IssuedBook;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * IssuedBookDAO manages issuing books, returning books, and querying loan records
 * from the `issued_books` table.
 */
public class IssuedBookDAO {

    private static final String BASE_SELECT =
            "SELECT ib.issue_id, ib.book_id, ib.student_id, "
                    + "b.title AS book_title, b.author AS book_author, b.category AS book_category, "
                    + "s.full_name AS student_name, s.email AS student_email, s.roll_number AS student_roll_number, "
                    + "ib.issue_date, ib.due_date, ib.return_date, ib.status "
                    + "FROM issued_books ib "
                    + "JOIN books b ON ib.book_id = b.book_id "
                    + "JOIN students s ON ib.student_id = s.student_id ";

    /**
     * Fetches issued/returned book records for one specific student (Student Dashboard).
     */
    public List<IssuedBook> getIssuedBooksByStudent(int studentId) throws SQLException {
        String sql = BASE_SELECT + "WHERE ib.student_id = ? ORDER BY ib.issue_id DESC";
        List<IssuedBook> list = new ArrayList<>();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * Fetches all issued/returned book records across all students (Admin Dashboard).
     */
    public List<IssuedBook> getAllIssuedBooks() throws SQLException {
        String sql = BASE_SELECT + "ORDER BY ib.issue_id DESC";
        List<IssuedBook> list = new ArrayList<>();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    /**
     * Issues a book to a student using a JDBC transaction.
     * Steps:
     * 1. Lock the book row (SELECT ... FOR UPDATE) to avoid race conditions.
     * 2. Verify available copies > 0 (books.quantity - active ISSUED count).
     * 3. Verify the student does not already have an active copy of the same book.
     * 4. Insert a new ISSUED row with a 14-day due date.
     */
    public void issueBook(int studentId, int bookId) throws SQLException {
        String lockBookSql = "SELECT COALESCE(quantity, 0) FROM books WHERE book_id = ? FOR UPDATE";
        String countIssuedSql = "SELECT COUNT(*) FROM issued_books WHERE book_id = ? AND status = 'ISSUED' FOR UPDATE";
        String duplicateSql = "SELECT COUNT(*) FROM issued_books WHERE student_id = ? AND book_id = ? AND status = 'ISSUED'";
        String insertSql = "INSERT INTO issued_books (book_id, student_id, issue_date, due_date, status) "
                + "VALUES (?, ?, CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY), 'ISSUED')";

        Connection con = null;
        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false); // Begin transaction

            int totalQuantity;
            try (PreparedStatement ps = con.prepareStatement(lockBookSql)) {
                ps.setInt(1, bookId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        con.rollback();
                        throw new IllegalArgumentException("Book not found.");
                    }
                    totalQuantity = rs.getInt(1);
                }
            }

            int activeIssued;
            try (PreparedStatement ps = con.prepareStatement(countIssuedSql)) {
                ps.setInt(1, bookId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    activeIssued = rs.getInt(1);
                }
            }

            if (totalQuantity - activeIssued < 1) {
                con.rollback();
                throw new IllegalStateException("This book is currently out of stock (0 copies available).");
            }

            try (PreparedStatement ps = con.prepareStatement(duplicateSql)) {
                ps.setInt(1, studentId);
                ps.setInt(2, bookId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        con.rollback();
                        throw new IllegalStateException("You have already issued this book. Please return it first.");
                    }
                }
            }

            try (PreparedStatement ps = con.prepareStatement(insertSql)) {
                ps.setInt(1, bookId);
                ps.setInt(2, studentId);
                ps.executeUpdate();
            }

            con.commit(); // Commit transaction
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

    /**
     * Marks an active issued book as RETURNED inside a JDBC transaction.
     * Students can return only their own loans; Admins can mark any loan returned.
     */
    public boolean returnBook(int issueId, int requesterId, boolean isAdmin) throws SQLException {
        String findSql = "SELECT issue_id FROM issued_books WHERE issue_id = ? AND status = 'ISSUED'"
                + (isAdmin ? "" : " AND student_id = ?")
                + " FOR UPDATE";
        String updateSql = "UPDATE issued_books SET status = 'RETURNED', return_date = CURDATE() WHERE issue_id = ?";

        Connection con = null;
        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false); // Begin transaction

            try (PreparedStatement findPs = con.prepareStatement(findSql)) {
                findPs.setInt(1, issueId);
                if (!isAdmin) {
                    findPs.setInt(2, requesterId);
                }
                try (ResultSet rs = findPs.executeQuery()) {
                    if (!rs.next()) {
                        con.rollback();
                        return false;
                    }
                }
            }

            try (PreparedStatement updatePs = con.prepareStatement(updateSql)) {
                updatePs.setInt(1, issueId);
                updatePs.executeUpdate();
            }

            con.commit();
            return true;
        } catch (SQLException ex) {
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

    private IssuedBook mapRow(ResultSet rs) throws SQLException {
        IssuedBook item = new IssuedBook();
        item.setIssueId(rs.getInt("issue_id"));
        item.setBookId(rs.getInt("book_id"));
        item.setStudentId(rs.getInt("student_id"));
        item.setBookTitle(rs.getString("book_title"));
        item.setBookAuthor(rs.getString("book_author"));
        item.setBookCategory(rs.getString("book_category"));
        item.setStudentName(rs.getString("student_name"));
        item.setStudentEmail(rs.getString("student_email"));
        item.setStudentRollNumber(rs.getString("student_roll_number"));
        item.setIssueDate(rs.getString("issue_date"));
        item.setDueDate(rs.getString("due_date"));
        item.setReturnDate(rs.getString("return_date"));
        item.setStatus(rs.getString("status"));
        return item;
    }
}
