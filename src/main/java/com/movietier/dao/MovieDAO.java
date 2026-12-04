//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.tmdb.TmdbGenre;
import com.movietier.model.tmdb.TmdbMovie;
import com.movietier.model.tmdb.TmdbMovieDetail;
import com.movietier.util.DBUtil;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** movies, movie_genres 테이블 */
public class MovieDAO {

    /** 이미 저장된 영화 id 전체. 수집 때 신규/갱신을 구분하는 데 쓴다 */
    public Set<Integer> findAllIds(Connection conn) throws SQLException {
        Set<Integer> ids = new HashSet<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id FROM movies")) {
            while (rs.next()) {
                ids.add(rs.getInt(1));
            }
        }
        return ids;
    }

    /**
     * 목록 응답의 영화 한 편을 저장한다(BR-43).
     * 없으면 INSERT, 있으면 제목·포스터·인기도·평점·투표 수만 갱신하고 상세 정보와 수집 출처는 그대로 둔다.
     */
    public void upsertBasic(Connection conn, TmdbMovie m) throws SQLException {
        String sql = "INSERT INTO movies (id, title, original_title, original_language, release_date, release_year, "
            + "overview, poster_path, backdrop_path, popularity, vote_average, vote_count, source) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'COLLECT') "
            + "ON DUPLICATE KEY UPDATE title = VALUES(title), original_title = VALUES(original_title), "
            + "release_date = VALUES(release_date), release_year = VALUES(release_year), "
            + "overview = VALUES(overview), poster_path = VALUES(poster_path), backdrop_path = VALUES(backdrop_path), "
            + "popularity = VALUES(popularity), vote_average = VALUES(vote_average), vote_count = VALUES(vote_count)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            LocalDate date = parseDate(m.getReleaseDate());
            pstmt.setInt(1, m.getId());
            pstmt.setString(2, titleOf(m));
            pstmt.setString(3, nvl(m.getOriginalTitle(), titleOf(m)));
            pstmt.setString(4, nvl(m.getOriginalLanguage(), "xx"));
            setDate(pstmt, 5, date);
            if (date == null) {
                pstmt.setNull(6, Types.SMALLINT);
            } else {
                pstmt.setInt(6, date.getYear());
            }
            pstmt.setString(7, emptyToNull(m.getOverview()));
            pstmt.setString(8, emptyToNull(m.getPosterPath()));
            pstmt.setString(9, emptyToNull(m.getBackdropPath()));
            pstmt.setDouble(10, Math.min(m.getPopularity(), 9_999_999));
            pstmt.setDouble(11, m.getVoteAverage());
            pstmt.setInt(12, m.getVoteCount());
            pstmt.executeUpdate();
        }
        addGenres(conn, m.getId(), m.getGenreIds());
    }

    /** 영화-장르 연결 추가. 장르 테이블에 없는 id(FK 위반)나 이미 있는 연결은 무시한다 */
    public void addGenres(Connection conn, int movieId, List<Integer> genreIds) throws SQLException {
        if (genreIds.isEmpty()) {
            return;
        }
        try (PreparedStatement pstmt = conn.prepareStatement(
                "INSERT IGNORE INTO movie_genres (movie_id, genre_id) VALUES (?, ?)")) {
            for (int genreId : genreIds) {
                pstmt.setInt(1, movieId);
                pstmt.setInt(2, genreId);
                pstmt.addBatch();
            }
            pstmt.executeBatch();
        }
    }

    /** 상세를 아직 받지 않은 영화 id 목록(BR-44). 인기순 */
    public List<Integer> findIdsWithoutDetail() throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT id FROM movies WHERE detail_fetched_at IS NULL ORDER BY popularity DESC")) {
            while (rs.next()) {
                ids.add(rs.getInt(1));
            }
        }
        return ids;
    }

    /**
     * 상세 응답으로 영화 정보를 보강한다. 장르는 상세 응답 기준으로 다시 저장한다.
     * 감독·출연과 OTT는 PersonDAO, WatchProviderDAO가 같은 연결(트랜잭션)에서 저장한다.
     */
    public void updateDetail(Connection conn, TmdbMovieDetail d) throws SQLException {
        String sql = "UPDATE movies SET title = ?, original_title = ?, original_language = ?, "
            + "release_date = ?, release_year = ?, overview = ?, poster_path = ?, backdrop_path = ?, "
            + "runtime = ?, imdb_id = ?, popularity = ?, vote_average = ?, vote_count = ?, "
            + "detail_fetched_at = NOW() WHERE id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            LocalDate date = parseDate(d.getReleaseDate());
            pstmt.setString(1, titleOf(d));
            pstmt.setString(2, nvl(d.getOriginalTitle(), titleOf(d)));
            pstmt.setString(3, nvl(d.getOriginalLanguage(), "xx"));
            setDate(pstmt, 4, date);
            if (date == null) {
                pstmt.setNull(5, Types.SMALLINT);
            } else {
                pstmt.setInt(5, date.getYear());
            }
            pstmt.setString(6, emptyToNull(d.getOverview()));
            pstmt.setString(7, emptyToNull(d.getPosterPath()));
            pstmt.setString(8, emptyToNull(d.getBackdropPath()));
            if (d.getRuntime() == null || d.getRuntime() <= 0) {
                pstmt.setNull(9, Types.SMALLINT);
            } else {
                pstmt.setInt(9, d.getRuntime());
            }
            pstmt.setString(10, emptyToNull(d.getImdbId()));
            pstmt.setDouble(11, Math.min(d.getPopularity(), 9_999_999));
            pstmt.setDouble(12, d.getVoteAverage());
            pstmt.setInt(13, d.getVoteCount());
            pstmt.setInt(14, d.getId());
            pstmt.executeUpdate();
        }
        try (PreparedStatement pstmt = conn.prepareStatement("DELETE FROM movie_genres WHERE movie_id = ?")) {
            pstmt.setInt(1, d.getId());
            pstmt.executeUpdate();
        }
        addGenres(conn, d.getId(), d.getGenres().stream().map(TmdbGenre::getId).toList());
    }

    /** 한국어 제목이 비어 있으면 원제를 쓴다(BR-40) */
    private static String titleOf(TmdbMovie m) {
        String title = m.getTitle();
        if (title == null || title.isBlank()) {
            title = nvl(m.getOriginalTitle(), "(제목 없음)");
        }
        return title.length() > 255 ? title.substring(0, 255) : title;
    }

    static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static void setDate(PreparedStatement pstmt, int index, LocalDate date) throws SQLException {
        if (date == null) {
            pstmt.setNull(index, Types.DATE);
        } else {
            pstmt.setDate(index, Date.valueOf(date));
        }
    }

    private static String nvl(String value, String other) {
        return (value == null || value.isBlank()) ? other : value;
    }

    private static String emptyToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
