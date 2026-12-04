//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.tmdb.TmdbWatchProviders;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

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
}
