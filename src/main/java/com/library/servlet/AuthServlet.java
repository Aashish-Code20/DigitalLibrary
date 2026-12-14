package com.library.servlet;

import com.google.gson.JsonObject;
import com.library.dao.AdminDAO;
import com.library.dao.StudentDAO;
import com.library.model.Admin;
import com.library.model.Student;
import com.library.util.JsonUtil;
import com.library.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

/**
 * AuthServlet handles Student Registration, Student Login, Admin Login,
 * Session Verification (/me), and Logout (/logout).
 */
@WebServlet("/api/auth/*")
public class AuthServlet extends HttpServlet {

    private final StudentDAO studentDAO = new StudentDAO();
    private final AdminDAO adminDAO = new AdminDAO();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        String path = req.getPathInfo(); // e.g., "/student/register", "/student/login", "/admin/login"
        if ("/logout".equals(path)) {
            invalidateSession(req);
            JsonUtil.send(resp, 200, JsonUtil.message("Logged out successfully."));
            return;
        }

        JsonObject body = JsonUtil.readJson(req);

        try {
            if ("/student/register".equals(path)) {
                handleStudentRegister(body, resp);
            } else if ("/student/login".equals(path)) {
                handleStudentLogin(body, req, resp);
            } else if ("/admin/login".equals(path)) {
                handleAdminLogin(body, req, resp);
            } else {
                JsonUtil.send(resp, 404, JsonUtil.message("Unknown authentication endpoint."));
            }
        } catch (SQLIntegrityConstraintViolationException ex) {
            JsonUtil.send(resp, 409, JsonUtil.message("Email or roll number is already registered."));
        } catch (SQLException ex) {
            getServletContext().log("Database error in AuthServlet", ex);
            JsonUtil.send(resp, 500, JsonUtil.message("Database error: " + ex.getMessage()));
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if ("/me".equals(req.getPathInfo())) {
            HttpSession session = req.getSession(false);
            if (session == null || session.getAttribute("userId") == null) {
                JsonUtil.send(resp, 401, JsonUtil.message("Not logged in."));
                return;
            }
            JsonObject user = new JsonObject();
            user.addProperty("id", (Integer) session.getAttribute("userId"));
            user.addProperty("fullName", (String) session.getAttribute("fullName"));
            user.addProperty("email", (String) session.getAttribute("email"));
            user.addProperty("role", (String) session.getAttribute("role"));
            String roll = (String) session.getAttribute("rollNumber");
            if (roll != null) {
                user.addProperty("rollNumber", roll);
            }
            String dept = (String) session.getAttribute("department");
            if (dept != null) {
                user.addProperty("department", dept);
            }
            JsonUtil.send(resp, 200, user);
        } else {
            JsonUtil.send(resp, 404, JsonUtil.message("Unknown endpoint."));
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        invalidateSession(req);
        JsonUtil.send(resp, 200, JsonUtil.message("Logged out successfully."));
    }

    private void handleStudentRegister(JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {

        String fullName = JsonUtil.getString(body, "fullName");
        String email = JsonUtil.getString(body, "email").toLowerCase();
        String rollNumber = JsonUtil.getString(body, "rollNumber");
        String department = JsonUtil.getString(body, "department");
        String password = JsonUtil.getString(body, "password");

        if (fullName.isBlank() || email.isBlank() || password.length() < 6) {
            JsonUtil.send(resp, 400,
                    JsonUtil.message("Please enter full name, valid email, and a password of at least 6 characters."));
            return;
        }

        Student student = new Student();
        student.setFullName(fullName);
        student.setEmail(email);
        student.setRollNumber(rollNumber);
        student.setDepartment(department);
        student.setPasswordHash(PasswordUtil.hashPassword(password));

        studentDAO.registerStudent(student);
        JsonUtil.send(resp, 201, JsonUtil.message("Registration successful! You can now log in as a student."));
    }

    private void handleStudentLogin(JsonObject body, HttpServletRequest req, HttpServletResponse resp)
            throws SQLException, IOException {

        String email = JsonUtil.getString(body, "email").toLowerCase();
        String password = JsonUtil.getString(body, "password");

        if (email.isBlank() || password.isBlank()) {
            JsonUtil.send(resp, 400, JsonUtil.message("Email and password are required."));
            return;
        }

        Student student = studentDAO.findByEmail(email);
        if (student == null || !PasswordUtil.verifyPassword(password, student.getPasswordHash())) {
            JsonUtil.send(resp, 401, JsonUtil.message("Invalid student email or password."));
            return;
        }

        // Replace any previous session to prevent stale role attributes
        invalidateSession(req);
        HttpSession session = req.getSession(true);
        session.setAttribute("userId", student.getStudentId());
        session.setAttribute("fullName", student.getFullName());
        session.setAttribute("email", student.getEmail());
        session.setAttribute("rollNumber", student.getRollNumber());
        session.setAttribute("department", student.getDepartment());
        session.setAttribute("role", "STUDENT");

        JsonObject user = new JsonObject();
        user.addProperty("id", student.getStudentId());
        user.addProperty("fullName", student.getFullName());
        user.addProperty("email", student.getEmail());
        user.addProperty("rollNumber", student.getRollNumber());
        user.addProperty("department", student.getDepartment());
        user.addProperty("role", "STUDENT");
        JsonUtil.send(resp, 200, user);
    }

    private void handleAdminLogin(JsonObject body, HttpServletRequest req, HttpServletResponse resp)
            throws SQLException, IOException {

        String identifier = JsonUtil.getString(body, "username");
        if (identifier.isBlank()) {
            identifier = JsonUtil.getString(body, "email");
        }
        String password = JsonUtil.getString(body, "password");

        if (identifier.isBlank() || password.isBlank()) {
            JsonUtil.send(resp, 400, JsonUtil.message("Admin username/email and password are required."));
            return;
        }

        Admin admin = adminDAO.findByUsernameOrEmail(identifier);
        if (admin == null || !PasswordUtil.verifyPassword(password, admin.getPasswordHash())) {
            JsonUtil.send(resp, 401, JsonUtil.message("Invalid admin credentials."));
            return;
        }

        invalidateSession(req);
        HttpSession session = req.getSession(true);
        session.setAttribute("userId", admin.getAdminId());
        session.setAttribute("fullName", admin.getFullName());
        session.setAttribute("email", admin.getEmail());
        session.setAttribute("username", admin.getUsername());
        session.setAttribute("role", "ADMIN");

        JsonObject user = new JsonObject();
        user.addProperty("id", admin.getAdminId());
        user.addProperty("fullName", admin.getFullName());
        user.addProperty("email", admin.getEmail());
        user.addProperty("username", admin.getUsername());
        user.addProperty("role", "ADMIN");
        JsonUtil.send(resp, 200, user);
    }

    private void invalidateSession(HttpServletRequest req) {
        HttpSession existing = req.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
    }
}
