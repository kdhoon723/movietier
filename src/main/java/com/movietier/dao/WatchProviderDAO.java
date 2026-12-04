//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.ProviderView;
import com.movietier.model.tmdb.TmdbWatchProviders;
import com.movietier.util.DBUtil;
import com.movietier.util.ProviderNames;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** watch_providers, movie_watch_providers 테이블: 국내 정액제 OTT 캐시 */
public class WatchProviderDAO {

    /**
     * 영화의 국내 정액제(flatrate) OTT를 다시 저장하고 캐시 시각(providers_fetched_at)을 갱신한다(BR-49).
     * 호출하는 쪽의 연결(트랜잭션)을 그대로 쓴다.
     */
    public void replaceKoreaFlatrate(Connection conn, int movieId, List<TmdbWatchProviders.Provider> providers)
            throws SQLException {
        try (PreparedStatement pstmt = conn.prepareStatement(
                "DELETE FROM movie_watch_providers WHERE movie_id = ?")) {
            pstmt.setInt(1, movieId);
            pstmt.executeUpdate();
        }
        if (!providers.isEmpty()) {
            String providerSql = "INSERT INTO watch_providers (id, name, logo_path) VALUES (?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE name = VALUES(name), logo_path = VALUES(logo_path)";
            String linkSql = "INSERT IGNORE INTO movie_watch_providers (movie_id, provider_id, display_priority) "
                + "VALUES (?, ?, ?)";
            try (PreparedStatement provider = conn.prepareStatement(providerSql);
                 PreparedStatement link = conn.prepareStatement(linkSql)) {
                for (TmdbWatchProviders.Provider p : providers) {
                    provider.setInt(1, p.getProviderId());
                    provider.setString(2, p.getProviderName());
                    provider.setString(3, p.getLogoPath());
                    provider.addBatch();
                    link.setInt(1, movieId);
                    link.setInt(2, p.getProviderId());
                    link.setInt(3, p.getDisplayPriority());
                    link.addBatch();
                }
                provider.executeBatch();
                link.executeBatch();
            }
        }
        try (PreparedStatement pstmt = conn.prepareStatement(
                "UPDATE movies SET providers_fetched_at = NOW() WHERE id = ?")) {
            pstmt.setInt(1, movieId);
            pstmt.executeUpdate();
        }
    }

    /**
     * 영화들의 국내 정액제 OTT(화면용: 대표 id로 합치고 한국어 이름). 우선순위 순
     */
    public Map<Integer, List<ProviderView>> findForMovies(List<Integer> movieIds) throws SQLException {
        Map<Integer, List<ProviderView>> map = new HashMap<>();
        if (movieIds.isEmpty()) {
            return map;
        }
        String sql = "SELECT mw.movie_id, w.id, w.name, w.logo_path FROM movie_watch_providers mw "
            + "JOIN watch_providers w ON w.id = mw.provider_id WHERE mw.movie_id IN ("
            + MovieDAO.placeholders(movieIds.size()) + ") ORDER BY mw.movie_id, mw.display_priority, w.id";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            MovieDAO.bind(pstmt, new ArrayList<>(movieIds));
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    int canonical = ProviderNames.canonicalId(rs.getInt(2));
                    List<ProviderView> list = map.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>());
                    if (list.stream().noneMatch(p -> p.id() == canonical)) {
                        list.add(new ProviderView(canonical, ProviderNames.displayName(canonical, rs.getString(3)),
                            rs.getString(4), null));
                    }
                }
            }
        }
        return map;
    }

    /** OTT 캐시 시각(providers_fetched_at). 받은 적 없으면 null */
    public Map<Integer, LocalDateTime> fetchedAt(List<Integer> movieIds) throws SQLException {
        Map<Integer, LocalDateTime> map = new HashMap<>();
        if (movieIds.isEmpty()) {
            return map;
        }
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement("SELECT id, providers_fetched_at FROM movies WHERE id IN ("
                 + MovieDAO.placeholders(movieIds.size()) + ")")) {
            MovieDAO.bind(pstmt, new ArrayList<>(movieIds));
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp(2);
                    map.put(rs.getInt(1), ts == null ? null : ts.toLocalDateTime());
                }
            }
        }
        return map;
    }

    /** 제공처 목록(대표 id로 합침)과 제공 영화 수, 많은 순(M7) */
    public List<ProviderView> findAllWithCounts() throws SQLException {
        Map<Integer, Set<Integer>> movies = new HashMap<>();
        Map<Integer, String[]> info = new HashMap<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement("SELECT w.id, w.name, w.logo_path, mw.movie_id "
                 + "FROM watch_providers w JOIN movie_watch_providers mw ON mw.provider_id = w.id");
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                int canonical = ProviderNames.canonicalId(rs.getInt(1));
                movies.computeIfAbsent(canonical, k -> new HashSet<>()).add(rs.getInt(4));
                if (rs.getInt(1) == canonical) {
                    info.put(canonical, new String[] {rs.getString(2), rs.getString(3)});
                } else {
                    info.putIfAbsent(canonical, new String[] {rs.getString(2), rs.getString(3)});
                }
            }
        }
        List<ProviderView> list = new ArrayList<>();
        for (Map.Entry<Integer, Set<Integer>> e : movies.entrySet()) {
            String[] i = info.get(e.getKey());
            list.add(new ProviderView(e.getKey(), ProviderNames.displayName(e.getKey(), i[0]), i[1],
                e.getValue().size()));
        }
        list.sort(Comparator.comparingInt((ProviderView p) -> p.movieCount()).reversed()
            .thenComparingInt(ProviderView::id));
        return list;
    }
}
