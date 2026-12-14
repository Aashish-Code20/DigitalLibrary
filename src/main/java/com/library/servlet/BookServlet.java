package com.library.servlet;

import com.google.gson.JsonObject;
import com.library.dao.BookDAO;
import com.library.model.Book;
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
 * BookServlet exposes CRUD + Search endpoints for books:
 * - GET    /api/books?search=...  -> List/search books with availability counts
 * - POST   /api/books             -> Admin: add a new book
 * - PUT    /api/books             -> Admin: update book details
 * - DELETE /api/books?id=...      -> Admin: delete a book
 */
@WebServlet("/api/books")
public class BookServlet extends HttpServlet {

    private final BookDAO bookDAO = new BookDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String search = req.getParameter("search");
        try {
            List<Book> books = bookDAO.getBooks(search);
            JsonUtil.send(resp, 200, books);
        } catch (SQLException ex) {
            getServletContext().log("Failed to load books", ex);
            JsonUtil.send(resp, 500, JsonUtil.message("Could not load books from database: " + ex.getMessage()));
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!isAdmin(req)) {
            JsonUtil.send(resp, 403, JsonUtil.message("Admin access required to add books."));
            return;
        }

        JsonObject body = JsonUtil.readJson(req);
        String title = JsonUtil.getString(body, "title");
        String author = JsonUtil.getString(body, "author");
        String category = JsonUtil.getString(body, "category");
        int quantity = JsonUtil.getInt(body, "quantity", -1);

        if (title.isBlank() || author.isBlank() || quantity < 1) {
            JsonUtil.send(resp, 400, JsonUtil.message("Title, author, and quantity (>= 1) are required."));
            return;
        }

        Book book = new Book(0, title, author, category.isBlank() ? "General" : category, quantity);
        try {
            bookDAO.addBook(book);
            JsonUtil.send(resp, 201, JsonUtil.message("Book added successfully."));
        } catch (SQLException ex) {
            getServletContext().log("Failed to add book", ex);
            JsonUtil.send(resp, 500, JsonUtil.message("Could not add book: " + ex.getMessage()));
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!isAdmin(req)) {
            JsonUtil.send(resp, 403, JsonUtil.message("Admin access required to update books."));
            return;
        }

        JsonObject body = JsonUtil.readJson(req);
        int bookId = JsonUtil.getInt(body, "bookId", -1);
        String title = JsonUtil.getString(body, "title");
        String author = JsonUtil.getString(body, "author");
        String category = JsonUtil.getString(body, "category");
        int quantity = JsonUtil.getInt(body, "quantity", -1);

        if (bookId < 1 || title.isBlank() || author.isBlank() || quantity < 0) {
            JsonUtil.send(resp, 400, JsonUtil.message("Valid bookId, title, author, and quantity (>= 0) are required."));
            return;
        }

        Book book = new Book(bookId, title, author, category.isBlank() ? "General" : category, quantity);
        try {
            boolean updated = bookDAO.updateBook(book);
            if (!updated) {
                JsonUtil.send(resp, 404, JsonUtil.message("Book not found."));
                return;
            }
            JsonUtil.send(resp, 200, JsonUtil.message("Book updated successfully."));
        } catch (IllegalArgumentException ex) {
            JsonUtil.send(resp, 409, JsonUtil.message(ex.getMessage()));
        } catch (SQLException ex) {
            getServletContext().log("Failed to update book", ex);
            JsonUtil.send(resp, 500, JsonUtil.message("Could not update book: " + ex.getMessage()));
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!isAdmin(req)) {
            JsonUtil.send(resp, 403, JsonUtil.message("Admin access required to delete books."));
            return;
        }

        int bookId;
        try {
            bookId = Integer.parseInt(req.getParameter("id"));
        } catch (Exception ex) {
            JsonUtil.send(resp, 400, JsonUtil.message("Valid numeric book id parameter is required."));
            return;
        }

        try {
            boolean deleted = bookDAO.deleteBook(bookId);
            JsonUtil.send(resp, deleted ? 200 : 404,
                    JsonUtil.message(deleted ? "Book deleted successfully." : "Book not found."));
        } catch (IllegalStateException ex) {
            JsonUtil.send(resp, 409, JsonUtil.message(ex.getMessage()));
        } catch (SQLException ex) {
            getServletContext().log("Failed to delete book", ex);
            JsonUtil.send(resp, 500, JsonUtil.message("Could not delete book: " + ex.getMessage()));
        }
    }

    private boolean isAdmin(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session != null && "ADMIN".equals(session.getAttribute("role"));
    }
}
