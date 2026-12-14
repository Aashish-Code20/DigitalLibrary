package com.library.servlet;

import com.google.gson.JsonObject;
import com.library.dao.IssuedBookDAO;
import com.library.model.IssuedBook;
import com.library.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

/**
 * LoanServlet handles issuing, returning, and viewing issued books:
 * - GET  /api/loans -> Student gets own issued books; Admin gets all students' issued books
 * - POST /api/loans -> Student issues a book (body: {"bookId": ...})
 * - PUT  /api/loans -> Student/Admin returns an issued book (body: {"issueId": ...})
 */
@WebServlet("/api/loans/*")
public class LoanServlet extends HttpServlet {

    private final IssuedBookDAO issuedBookDAO = new IssuedBookDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            JsonUtil.send(resp, 401, JsonUtil.message("Please log in to view issued books."));
            return;
        }

        int userId = (Integer) session.getAttribute("userId");
        boolean isAdmin = "ADMIN".equals(session.getAttribute("role"));

        try {
            List<IssuedBook> loans = isAdmin
                    ? issuedBookDAO.getAllIssuedBooks()
                    : issuedBookDAO.getIssuedBooksByStudent(userId);
            JsonUtil.send(resp, 200, loans);
        } catch (SQLException ex) {
            getServletContext().log("Failed to fetch issued books", ex);
            JsonUtil.send(resp, 500, JsonUtil.message("Could not load issued books: " + ex.getMessage()));
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            JsonUtil.send(resp, 401, JsonUtil.message("Please log in as a student to issue books."));
            return;
        }

        if (!"STUDENT".equals(session.getAttribute("role"))) {
            JsonUtil.send(resp, 403, JsonUtil.message("Only student accounts can issue books."));
            return;
        }

        JsonObject body = JsonUtil.readJson(req);
        int bookId = JsonUtil.getInt(body, "bookId", -1);
        if (bookId < 1) {
            JsonUtil.send(resp, 400, JsonUtil.message("Valid bookId is required."));
            return;
        }

        int studentId = (Integer) session.getAttribute("userId");
        try {
            issuedBookDAO.issueBook(studentId, bookId);
            JsonUtil.send(resp, 201, JsonUtil.message("Book issued successfully! Due in 14 days."));
        } catch (IllegalArgumentException ex) {
            JsonUtil.send(resp, 404, JsonUtil.message(ex.getMessage()));
        } catch (IllegalStateException ex) {
            JsonUtil.send(resp, 409, JsonUtil.message(ex.getMessage()));
        } catch (SQLException ex) {
            getServletContext().log("Failed to issue book", ex);
            JsonUtil.send(resp, 500, JsonUtil.message("Could not issue book: " + ex.getMessage()));
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            JsonUtil.send(resp, 401, JsonUtil.message("Please log in to return books."));
            return;
        }

        JsonObject body = JsonUtil.readJson(req);
        int issueId = JsonUtil.getInt(body, "issueId", -1);
        if (issueId < 1) {
            JsonUtil.send(resp, 400, JsonUtil.message("Valid issueId is required."));
            return;
        }

        int requesterId = (Integer) session.getAttribute("userId");
        boolean isAdmin = "ADMIN".equals(session.getAttribute("role"));

        try {
            boolean returned = issuedBookDAO.returnBook(issueId, requesterId, isAdmin);
            if (!returned) {
                JsonUtil.send(resp, 404, JsonUtil.message("Active issued record not found."));
                return;
            }
            JsonUtil.send(resp, 200, JsonUtil.message("Book returned successfully!"));
        } catch (SQLException ex) {
            getServletContext().log("Failed to return book", ex);
            JsonUtil.send(resp, 500, JsonUtil.message("Could not return book: " + ex.getMessage()));
        }
    }
}
