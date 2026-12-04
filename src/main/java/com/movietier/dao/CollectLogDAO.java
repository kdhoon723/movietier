//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.CollectLog;
import com.movietier.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** collect_logs 테이블: TMDB 수집 기록 */
public class CollectLogDAO {

    /**
     * 30분 넘게 RUNNING인 기록은 비정상 종료로 보고 FAILED로 바꾼 뒤(BR-46),
     * 아직 RUNNING인 기록이 있으면 -1, 없으면 새 RUNNING 기록을 만들고 그 id를 돌려준다.
     * 같은 트랜잭션에서 잠금을 걸어 두 요청이 동시에 시작하지 못하게 한다.
     */
    public long startIfIdle(String jobType, Integer triggeredBy) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement pstmt = conn.prepareStatement(
                        "UPDATE collect_logs SET status = 'FAILED', finished_at = NOW(), "
                        + "message = '30분 넘게 끝나지 않아 비정상 종료로 처리' "
                        + "WHERE status = 'RUNNING' AND started_at < NOW() - INTERVAL 30 MINUTE")) {
                    pstmt.executeUpdate();
                }
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(
                         "SELECT id FROM collect_logs WHERE status = 'RUNNING' FOR UPDATE")) {
                    if (rs.next()) {
                        conn.rollback();
                        return -1;
                    }
                }
                long id;
                try (PreparedStatement pstmt = conn.prepareStatement(
                        "INSERT INTO collect_logs (job_type, status, triggered_by) VALUES (?, 'RUNNING', ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    pstmt.setString(1, jobType);
                    if (triggeredBy == null) {
                        pstmt.setNull(2, Types.INTEGER);
                    } else {
                        pstmt.setInt(2, triggeredBy);
                    }
                    pstmt.executeUpdate();
                    try (ResultSet keys = pstmt.getGeneratedKeys()) {
                        keys.next();
                        id = keys.getLong(1);
                    }
                }
                conn.commit();
                return id;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    /** 수집 결과 기록 */
    public void finish(long id, String status, int requested, int inserted, int updated, int failed,
                       String message) throws SQLException {
        String sql = "UPDATE collect_logs SET status = ?, requested_count = ?, inserted_count = ?, "
            + "updated_count = ?, failed_count = ?, message = ?, finished_at = NOW() WHERE id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, status);
            pstmt.setInt(2, requested);
            pstmt.setInt(3, inserted);
            pstmt.setInt(4, updated);
            pstmt.setInt(5, failed);
            pstmt.setString(6, message == null ? null
                : (message.length() > 1000 ? message.substring(0, 1000) : message));
            pstmt.setLong(7, id);
            pstmt.executeUpdate();
        }
    }

    /** 최근 수집 기록 */
    public List<CollectLog> findRecent(int limit) throws SQLException {
        List<CollectLog> list = new ArrayList<>();
        String sql = "SELECT * FROM collect_logs ORDER BY id DESC LIMIT ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, limit);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    private CollectLog map(ResultSet rs) throws SQLException {
        CollectLog log = new CollectLog();
        log.setId(rs.getLong("id"));
        log.setJobType(rs.getString("job_type"));
        log.setStatus(rs.getString("status"));
        log.setRequestedCount(rs.getInt("requested_count"));
        log.setInsertedCount(rs.getInt("inserted_count"));
        log.setUpdatedCount(rs.getInt("updated_count"));
        log.setFailedCount(rs.getInt("failed_count"));
        log.setMessage(rs.getString("message"));
        int by = rs.getInt("triggered_by");
        log.setTriggeredBy(rs.wasNull() ? null : by);
        Timestamp started = rs.getTimestamp("started_at");
        Timestamp finished = rs.getTimestamp("finished_at");
        log.setStartedAt(started == null ? null : started.toLocalDateTime());
        log.setFinishedAt(finished == null ? null : finished.toLocalDateTime());
        return log;
    }
}
