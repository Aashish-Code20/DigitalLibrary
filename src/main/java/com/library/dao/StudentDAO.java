package com.library.dao;

import com.library.config.DBConnection;
import com.library.model.Student;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * StudentDAO handles student registration and authentication queries against `students`.
 */
public class StudentDAO {

    /**
     * Inserts a new student record into the `students` table.
     */
    public int registerStudent(Student student) throws SQLException {
        String sql = "INSERT INTO students (full_name, email, roll_number, department, password_hash) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, student.getFullName());
            ps.setString(2, student.getEmail());
            ps.setString(3, student.getRollNumber().isBlank() ? null : student.getRollNumber());
            ps.setString(4, student.getDepartment().isBlank() ? null : student.getDepartment());
            ps.setString(5, student.getPasswordHash());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    student.setStudentId(id);
                    return id;
                }
            }
        }
        return 0;
    }

    /**
     * Finds a student by email address (used during student login).
     */
    public Student findByEmail(String email) throws SQLException {
        String sql = "SELECT student_id, full_name, email, roll_number, department, password_hash "
                + "FROM students WHERE email = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Student student = new Student();
                    student.setStudentId(rs.getInt("student_id"));
                    student.setFullName(rs.getString("full_name"));
                    student.setEmail(rs.getString("email"));
                    student.setRollNumber(rs.getString("roll_number"));
                    student.setDepartment(rs.getString("department"));
                    student.setPasswordHash(rs.getString("password_hash"));
                    return student;
                }
            }
        }
        return null;
    }
}
