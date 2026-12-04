//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.tmdb.TmdbGenre;
import com.movietier.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/** genres 테이블 */
public class GenreDAO {

    /** TMDB 장르를 저장한다. 이미 있으면 이름만 갱신 */
    public int upsertAll(List<TmdbGenre> genres) throws SQLException {
        String sql = "INSERT INTO genres (id, name) VALUES (?, ?) "
            + "ON DUPLICATE KEY UPDATE name = VALUES(name)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (TmdbGenre g : genres) {
                pstmt.setInt(1, g.getId());
                pstmt.setString(2, g.getName());
                pstmt.addBatch();
            }
            pstmt.executeBatch();
        }
        return genres.size();
    }
}
