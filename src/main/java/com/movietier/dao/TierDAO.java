//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.MovieSummary;
import com.movietier.model.TierStats;
import com.movietier.util.DBUtil;
import com.movietier.util.TierScale;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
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

    /** 티어 저장. 이미 있으면 점수만 바꾼다(BR-01) */
    public void upsert(int userId, int movieId, int score) throws SQLException {
        String sql = "INSERT INTO tiers (user_id, movie_id, score) VALUES (?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE score = VALUES(score)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            pstmt.setInt(2, movieId);
            pstmt.setInt(3, score);
            pstmt.executeUpdate();
        }
    }

    public void delete(int userId, int movieId) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement("DELETE FROM tiers WHERE user_id = ? AND movie_id = ?")) {
            pstmt.setInt(1, userId);
            pstmt.setInt(2, movieId);
            pstmt.executeUpdate();
        }
    }

    /**
     * 한 사용자의 티어표(영화 요약 + 그 사용자의 티어). 장르·연도 범위로 거른다(FR-13, FR-45).
     * 높은 티어 먼저, 같은 티어 안에서는 최근에 매긴 순
     */
    public List<MovieSummary> findTierList(int userId, Integer genreId, Integer yearFrom, Integer yearTo)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT m.id, m.title, m.original_title, m.release_year, "
            + "m.release_date, m.poster_path, m.original_language, COALESCE(s.cnt, 0) AS cnt, s.avg_score, "
            + "t.score AS user_score FROM tiers t JOIN movies m ON m.id = t.movie_id "
            + "LEFT JOIN (SELECT movie_id, COUNT(*) AS cnt, AVG(score) AS avg_score FROM tiers GROUP BY movie_id) s "
            + "ON s.movie_id = m.id WHERE t.user_id = ? ");
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (genreId != null) {
            sql.append("AND EXISTS (SELECT 1 FROM movie_genres mg WHERE mg.movie_id = m.id AND mg.genre_id = ?) ");
            params.add(genreId);
        }
        if (yearFrom != null) {
            sql.append("AND m.release_year >= ? ");
            params.add(yearFrom);
        }
        if (yearTo != null) {
            sql.append("AND m.release_year <= ? ");
            params.add(yearTo);
        }
        sql.append("ORDER BY t.score DESC, t.updated_at DESC, m.id");
        List<MovieSummary> list = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql.toString())) {
            MovieDAO.bind(pstmt, params);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    MovieSummary s = MovieDAO.mapSummary(rs);
                    // 티어표 주인의 티어를 myTier 자리에 담는다
                    s.setMyTier(TierScale.letterOf(rs.getInt("user_score")));
                    list.add(s);
                }
            }
            new MovieDAO().fillGenres(conn, list);
        }
        return list;
    }

    /**
     * 온보딩 후보(FR-12, BR-18): 아직 안 매긴 영화 중 MovieTier에서 많이 매긴 영화 순(같으면 TMDB 투표 수 순).
     * 많이 매긴 영화일수록 다른 사용자와 같이 본 영화가 늘어 10편만 매겨도 이웃을 찾을 수 있다.
     * 전체에서 20편, 한국 영화에서 10편을 골라 섞는다. exclude는 이번 화면에서 "안 봤어요"로 넘긴 영화
     */
    public List<Integer> findOnboardingIds(int userId, List<Integer> exclude) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        ids.addAll(onboardingQuery(userId, exclude, false, 20));
        List<Integer> skip = new ArrayList<>(exclude);
        skip.addAll(ids);
        ids.addAll(onboardingQuery(userId, skip, true, 10));
        return ids;
    }

    private List<Integer> onboardingQuery(int userId, List<Integer> exclude, boolean koreanOnly, int limit)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT m.id FROM movies m "
            + "LEFT JOIN (SELECT movie_id, COUNT(*) cnt FROM tiers GROUP BY movie_id) s ON s.movie_id = m.id "
            + "WHERE m.poster_path IS NOT NULL "
            + "AND m.release_date <= CURDATE() "
            + "AND NOT EXISTS (SELECT 1 FROM tiers t WHERE t.user_id = ? AND t.movie_id = m.id) ");
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (koreanOnly) {
            sql.append("AND m.original_language = 'ko' ");
        }
        if (!exclude.isEmpty()) {
            sql.append("AND m.id NOT IN (").append(MovieDAO.placeholders(exclude.size())).append(") ");
            params.addAll(exclude);
        }
        sql.append("ORDER BY COALESCE(s.cnt, 0) DESC, m.vote_count DESC, m.id LIMIT ?");
        params.add(limit);
        List<Integer> ids = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql.toString())) {
            MovieDAO.bind(pstmt, params);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
        }
        return ids;
    }

    /** 전체 티어(userId → movieId → score). 예상 티어·추천 계산에 쓴다 */
    public Map<Integer, Map<Integer, Integer>> findAllScores() throws SQLException {
        Map<Integer, Map<Integer, Integer>> byUser = new HashMap<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement("SELECT user_id, movie_id, score FROM tiers");
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                byUser.computeIfAbsent(rs.getInt(1), k -> new HashMap<>()).put(rs.getInt(2), rs.getInt(3));
            }
        }
        return byUser;
    }

    /** 한 사용자의 티어를 모두 지우고 새로 넣는다(시연 데이터 재생성용, 한 트랜잭션) */
    public void replaceAll(int userId, Map<Integer, Integer> scores) throws SQLException {
        replaceAll(userId, scores, Map.of());
    }

    /** 위와 같고, times에 있는 영화는 매긴 시각(created_at·updated_at)을 그 값으로 넣는다 */
    public void replaceAll(int userId, Map<Integer, Integer> scores, Map<Integer, LocalDateTime> times)
            throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM tiers WHERE user_id = ?")) {
                    del.setInt(1, userId);
                    del.executeUpdate();
                }
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO tiers (user_id, movie_id, score, created_at, updated_at) "
                            + "VALUES (?, ?, ?, COALESCE(?, NOW()), COALESCE(?, NOW()))")) {
                    for (Map.Entry<Integer, Integer> e : scores.entrySet()) {
                        LocalDateTime at = times.get(e.getKey());
                        Timestamp ts = at == null ? null : Timestamp.valueOf(at);
                        ins.setInt(1, userId);
                        ins.setInt(2, e.getKey());
                        ins.setInt(3, e.getValue());
                        ins.setTimestamp(4, ts);
                        ins.setTimestamp(5, ts);
                        ins.addBatch();
                    }
                    ins.executeBatch();
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }
}
