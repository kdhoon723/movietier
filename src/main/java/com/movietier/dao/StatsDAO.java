//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.AdminStats;
import com.movietier.model.NameCount;
import com.movietier.util.DBUtil;
import com.movietier.util.TierScale;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** 관리자 통계 집계 SQL */
public class StatsDAO {

    public AdminStats load() throws SQLException {
        AdminStats s = new AdminStats();
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement()) {
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*), SUM(original_language = 'ko'), "
                    + "SUM(source = 'SEARCH'), SUM(detail_fetched_at IS NOT NULL), "
                    + "SUM(providers_fetched_at >= NOW() - INTERVAL 7 DAY) FROM movies")) {
                rs.next();
                s.setMovieCount(rs.getInt(1));
                s.setKoreanMovieCount(rs.getInt(2));
                s.setSearchMovieCount(rs.getInt(3));
                s.setDetailedMovieCount(rs.getInt(4));
                s.setProviderCachedCount(rs.getInt(5));
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(DISTINCT movie_id) FROM movie_watch_providers")) {
                rs.next();
                s.setMovieWithOttCount(rs.getInt(1));
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*), SUM(is_demo) FROM users")) {
                rs.next();
                s.setUserCount(rs.getInt(1));
                s.setDemoUserCount(rs.getInt(2));
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*), SUM(u.is_demo = FALSE) FROM tiers t "
                    + "JOIN users u ON u.id = t.user_id")) {
                rs.next();
                s.setTierCount(rs.getInt(1));
                s.setRealUserTierCount(rs.getInt(2));
            }
            int[] counts = new int[6];
            try (ResultSet rs = stmt.executeQuery("SELECT score, COUNT(*) FROM tiers GROUP BY score")) {
                while (rs.next()) {
                    counts[rs.getInt(1)] = rs.getInt(2);
                }
            }
            for (int score = 5; score >= 1; score--) {
                s.getTierDistribution().add(new NameCount(TierScale.letterOf(score), counts[score]));
            }
            try (ResultSet rs = stmt.executeQuery("SELECT g.name, COUNT(*) FROM movie_genres mg "
                    + "JOIN genres g ON g.id = mg.genre_id GROUP BY g.id, g.name ORDER BY COUNT(*) DESC, g.name")) {
                while (rs.next()) {
                    s.getGenreCounts().add(new NameCount(rs.getString(1), rs.getInt(2)));
                }
            }
            try (ResultSet rs = stmt.executeQuery("SELECT status, COUNT(*) FROM external_ratings "
                    + "GROUP BY status ORDER BY status")) {
                while (rs.next()) {
                    s.getRatingCache().add(new NameCount(rs.getString(1), rs.getInt(2)));
                }
            }
        }
        return s;
    }
}
