//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.TierStats;
import com.movietier.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** tiers 테이블: 사용자 티어(점수 1~5로 저장) */
public class TierDAO {

    /** 영화 하나의 점수 분포로 만든 통계 */
    public TierStats statsOf(int movieId) throws SQLException {
        int[] counts = new int[6];
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(
                 "SELECT score, COUNT(*) FROM tiers WHERE movie_id = ? GROUP BY score")) {
            pstmt.setInt(1, movieId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    counts[rs.getInt(1)] = rs.getInt(2);
                }
            }
        }
        return TierStats.of(counts);
    }

    /** 사용자가 주어진 영화들에 매긴 점수(movieId → score) */
    public Map<Integer, Integer> scoresOf(int userId, List<Integer> movieIds) throws SQLException {
        Map<Integer, Integer> map = new HashMap<>();
        if (movieIds.isEmpty()) {
            return map;
        }
        String sql = "SELECT movie_id, score FROM tiers WHERE user_id = ? AND movie_id IN ("
            + MovieDAO.placeholders(movieIds.size()) + ")";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            List<Object> params = new ArrayList<>();
            params.add(userId);
            params.addAll(movieIds);
            MovieDAO.bind(pstmt, params);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getInt(1), rs.getInt(2));
                }
            }
        }
        return map;
    }

    /** 사용자가 매긴 티어 수 */
    public int countByUser(int userId) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement("SELECT COUNT(*) FROM tiers WHERE user_id = ?")) {
            pstmt.setInt(1, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
