//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.ExternalRating;
import com.movietier.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;

/** external_ratings 테이블: MDBList 외부 평점 캐시 */
public class ExternalRatingDAO {

    public ExternalRating find(int movieId) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement("SELECT * FROM external_ratings WHERE movie_id = ?")) {
            pstmt.setInt(1, movieId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                double imdb = rs.getDouble("imdb_rating");
                Double imdbValue = rs.wasNull() ? null : imdb;
                return new ExternalRating(rs.getString("status"), imdbValue, intOrNull(rs, "imdb_votes"),
                    intOrNull(rs, "rt_critic"), intOrNull(rs, "rt_audience"),
                    rs.getTimestamp("fetched_at").toLocalDateTime());
            }
        }
    }

    public void save(int movieId, ExternalRating r) throws SQLException {
        String sql = "INSERT INTO external_ratings (movie_id, status, imdb_rating, imdb_votes, rt_critic, rt_audience, "
            + "fetched_at) VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE status = VALUES(status), "
            + "imdb_rating = VALUES(imdb_rating), imdb_votes = VALUES(imdb_votes), rt_critic = VALUES(rt_critic), "
            + "rt_audience = VALUES(rt_audience), fetched_at = VALUES(fetched_at)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, movieId);
            pstmt.setString(2, r.status());
            setNullable(pstmt, 3, r.imdb());
            setNullable(pstmt, 4, r.imdbVotes());
            setNullable(pstmt, 5, r.rtCritic());
            setNullable(pstmt, 6, r.rtAudience());
            pstmt.setTimestamp(7, Timestamp.valueOf(r.fetchedAt() == null ? LocalDateTime.now() : r.fetchedAt()));
            pstmt.executeUpdate();
        }
    }

    private static Integer intOrNull(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static void setNullable(PreparedStatement pstmt, int index, Number value) throws SQLException {
        if (value == null) {
            pstmt.setNull(index, Types.NUMERIC);
        } else {
            pstmt.setObject(index, value);
        }
    }
}
