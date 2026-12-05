//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.User;
import com.movietier.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** users 테이블 */
public class UserDAO {

    private static final String SELECT = "SELECT u.*, "
        + "(SELECT COUNT(*) FROM tiers t WHERE t.user_id = u.id) AS tier_count FROM users u ";

    /** 회원 저장 후 생성된 id를 돌려준다. 아이디 중복이면 SQLIntegrityConstraintViolationException */
    public int insert(String username, String passwordHash, String displayName, boolean demo) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, display_name, is_demo) VALUES (?, ?, ?, ?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, username);
            pstmt.setString(2, passwordHash);
            pstmt.setString(3, displayName);
            pstmt.setBoolean(4, demo);
            pstmt.executeUpdate();
            try (ResultSet keys = pstmt.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public User findByUsername(String username) throws SQLException {
        return findOne(SELECT + "WHERE u.username = ?", username);
    }

    public User findById(int id) throws SQLException {
        return findOne(SELECT + "WHERE u.id = ?", id);
    }

    /** 전체 사용자(평가 수 포함) */
    public List<User> findAll() throws SQLException {
        List<User> list = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(SELECT + "ORDER BY u.id");
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    /** 시연 데이터용: 테스트 사용자 표시 이름 갱신 */
    public void updateDisplayName(int id, String displayName) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement("UPDATE users SET display_name = ? WHERE id = ?")) {
            pstmt.setString(1, displayName);
            pstmt.setInt(2, id);
            pstmt.executeUpdate();
        }
    }

    /** 가입 시각 바꾸기(시연 데이터 생성용) */
    public void updateCreatedAt(int id, LocalDateTime createdAt) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement("UPDATE users SET created_at = ? WHERE id = ?")) {
            pstmt.setTimestamp(1, Timestamp.valueOf(createdAt));
            pstmt.setInt(2, id);
            pstmt.executeUpdate();
        }
    }

    private User findOne(String sql, Object param) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setObject(1, param);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    private User map(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setDisplayName(rs.getString("display_name"));
        user.setRole(rs.getString("role"));
        user.setDemo(rs.getBoolean("is_demo"));
        Timestamp created = rs.getTimestamp("created_at");
        user.setCreatedAt(created == null ? null : created.toLocalDateTime());
        user.setTierCount(rs.getInt("tier_count"));
        return user;
    }
}
