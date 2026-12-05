//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.Genre;
import com.movietier.model.LanguageCount;
import com.movietier.model.MovieDetail;
import com.movietier.model.MovieFeatures;
import com.movietier.model.MovieSearch;
import com.movietier.model.MovieSummary;
import com.movietier.model.PageResult;
import com.movietier.model.PersonRef;
import com.movietier.model.TierStats;
import com.movietier.model.tmdb.TmdbGenre;
import com.movietier.model.tmdb.TmdbMovie;
import com.movietier.model.tmdb.TmdbMovieDetail;
import com.movietier.util.DBUtil;
import com.movietier.util.TierScale;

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
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        upsertBasic(conn, m, "COLLECT");
    }

    /** source: COLLECT(수집) 또는 SEARCH(DB에 없던 영화를 사용자가 열거나 티어를 매겨 저장, BR-48) */
    public void upsertBasic(Connection conn, TmdbMovie m, String source) throws SQLException {
        String sql = "INSERT INTO movies (id, title, original_title, original_language, release_date, release_year, "
            + "overview, poster_path, backdrop_path, popularity, vote_average, vote_count, source) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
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
            pstmt.setString(13, source);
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

    // ───────── 조회 ─────────

    /** 티어 통계를 붙인 영화 목록 기본 SELECT. s = 영화별 티어 수·평균 */
    private static final String SUMMARY_FROM = "FROM movies m "
        + "LEFT JOIN (SELECT movie_id, COUNT(*) AS cnt, AVG(score) AS avg_score FROM tiers GROUP BY movie_id) s "
        + "ON s.movie_id = m.id ";

    private static final String SUMMARY_COLUMNS = "SELECT m.id, m.title, m.original_title, m.release_year, "
        + "m.release_date, m.poster_path, m.original_language, COALESCE(s.cnt, 0) AS cnt, s.avg_score ";

    /** 탐색 검색·필터·정렬·페이지(FR-20~22). 조건 값은 모두 PreparedStatement 파라미터로 넘긴다 */
    public PageResult<MovieSummary> search(MovieSearch q) throws SQLException {
        StringBuilder where = new StringBuilder("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (q.q() != null) {
            where.append("AND (m.title LIKE ? OR m.original_title LIKE ?) ");
            String like = "%" + escapeLike(q.q()) + "%";
            params.add(like);
            params.add(like);
        }
        if (q.person() != null) {
            where.append("AND EXISTS (SELECT 1 FROM movie_credits mc JOIN people p ON p.id = mc.person_id "
                + "WHERE mc.movie_id = m.id AND p.name LIKE ?) ");
            params.add("%" + escapeLike(q.person()) + "%");
        }
        if (q.genreId() != null) {
            where.append("AND EXISTS (SELECT 1 FROM movie_genres mg WHERE mg.movie_id = m.id AND mg.genre_id = ?) ");
            params.add(q.genreId());
        }
        if (q.yearFrom() != null) {
            where.append("AND m.release_year >= ? ");
            params.add(q.yearFrom());
        }
        if (q.yearTo() != null) {
            where.append("AND m.release_year <= ? ");
            params.add(q.yearTo());
        }
        if (q.lang() != null) {
            where.append("AND m.original_language = ? ");
            params.add(q.lang());
        }

        String order = switch (q.sort()) {
            // BR-07: 티어 수 3개 이상을 평균순으로 먼저, 나머지는 뒤에 TMDB 인기순
            case "avgTier" -> "ORDER BY (COALESCE(s.cnt, 0) >= " + TierStats.MIN_COUNT_FOR_AVERAGE + ") DESC, "
                + "CASE WHEN s.cnt >= " + TierStats.MIN_COUNT_FOR_AVERAGE + " THEN s.avg_score END DESC, "
                + "cnt DESC, m.popularity DESC, m.id";
            case "tierCount" -> "ORDER BY cnt DESC, m.popularity DESC, m.id";
            case "release" -> "ORDER BY m.release_date IS NULL, m.release_date DESC, m.id";
            case "releaseAsc" -> "ORDER BY m.release_date IS NULL, m.release_date ASC, m.id";
            default -> "ORDER BY m.popularity DESC, m.id";
        };

        int total;
        List<MovieSummary> items = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection()) {
            try (PreparedStatement pstmt = conn.prepareStatement("SELECT COUNT(*) FROM movies m " + where)) {
                bind(pstmt, params);
                try (ResultSet rs = pstmt.executeQuery()) {
                    rs.next();
                    total = rs.getInt(1);
                }
            }
            String sql = SUMMARY_COLUMNS + SUMMARY_FROM + where + order + " LIMIT ? OFFSET ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                List<Object> all = new ArrayList<>(params);
                all.add(q.size());
                all.add((q.page() - 1) * q.size());
                bind(pstmt, all);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapSummary(rs));
                    }
                }
            }
            fillGenres(conn, items);
        }
        return new PageResult<>(items, q.page(), q.size(), total);
    }

    /** id 목록의 영화 요약을 id 순서 그대로 돌려준다(없는 id는 빠짐) */
    public List<MovieSummary> findSummaries(List<Integer> ids) throws SQLException {
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Integer, MovieSummary> byId = new HashMap<>();
        String sql = SUMMARY_COLUMNS + SUMMARY_FROM + "WHERE m.id IN (" + placeholders(ids.size()) + ")";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            bind(pstmt, new ArrayList<>(ids));
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    MovieSummary s = mapSummary(rs);
                    byId.put(s.getId(), s);
                }
            }
            fillGenres(conn, new ArrayList<>(byId.values()));
        }
        List<MovieSummary> list = new ArrayList<>();
        for (int id : ids) {
            if (byId.containsKey(id)) {
                list.add(byId.get(id));
            }
        }
        return list;
    }

    /** 영화 상세(기본 정보, 장르, 감독, 주요 출연). 없으면 null. 티어 정보는 Service가 붙인다 */
    public MovieDetail findDetail(int id) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            MovieDetail d;
            try (PreparedStatement pstmt = conn.prepareStatement("SELECT * FROM movies WHERE id = ?")) {
                pstmt.setInt(1, id);
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    d = new MovieDetail();
                    d.setId(rs.getInt("id"));
                    d.setTitle(rs.getString("title"));
                    d.setOriginalTitle(rs.getString("original_title"));
                    d.setOriginalLanguage(rs.getString("original_language"));
                    Date date = rs.getDate("release_date");
                    d.setReleaseDate(date == null ? null : date.toLocalDate());
                    int year = rs.getInt("release_year");
                    d.setYear(rs.wasNull() ? null : year);
                    int runtime = rs.getInt("runtime");
                    d.setRuntime(rs.wasNull() ? null : runtime);
                    d.setOverview(rs.getString("overview"));
                    d.setPosterPath(rs.getString("poster_path"));
                    d.setBackdropPath(rs.getString("backdrop_path"));
                    d.setImdbId(rs.getString("imdb_id"));
                    d.setTmdbVoteAverage(rs.getDouble("vote_average"));
                    d.setTmdbVoteCount(rs.getInt("vote_count"));
                }
            }
            try (PreparedStatement pstmt = conn.prepareStatement(
                    "SELECT g.id, g.name FROM movie_genres mg JOIN genres g ON g.id = mg.genre_id "
                    + "WHERE mg.movie_id = ? ORDER BY g.id")) {
                pstmt.setInt(1, id);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        d.getGenres().add(new Genre(rs.getInt(1), rs.getString(2)));
                    }
                }
            }
            try (PreparedStatement pstmt = conn.prepareStatement(
                    "SELECT p.id, p.name, p.profile_path, mc.role FROM movie_credits mc "
                    + "JOIN people p ON p.id = mc.person_id WHERE mc.movie_id = ? "
                    + "ORDER BY mc.role = 'CAST', mc.cast_order, p.id")) {
                pstmt.setInt(1, id);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        PersonRef p = new PersonRef(rs.getInt(1), rs.getString(2), rs.getString(3));
                        if ("DIRECTOR".equals(rs.getString(4))) {
                            d.getDirectors().add(p);
                        } else {
                            d.getCast().add(p);
                        }
                    }
                }
            }
            return d;
        }
    }

    public boolean exists(int id) throws SQLException {
        return !existingIds(List.of(id)).isEmpty();
    }

    /** 주어진 id 중 DB에 있는 것 */
    public Set<Integer> existingIds(List<Integer> ids) throws SQLException {
        Set<Integer> found = new HashSet<>();
        if (ids.isEmpty()) {
            return found;
        }
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(
                 "SELECT id FROM movies WHERE id IN (" + placeholders(ids.size()) + ")")) {
            bind(pstmt, new ArrayList<>(ids));
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    found.add(rs.getInt(1));
                }
            }
        }
        return found;
    }

    /** DB에 있는 제작 언어와 편수(많은 순) */
    public List<LanguageCount> findLanguages() throws SQLException {
        List<LanguageCount> list = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT original_language, COUNT(*) FROM movies "
                 + "GROUP BY original_language ORDER BY COUNT(*) DESC, original_language")) {
            while (rs.next()) {
                String code = rs.getString(1);
                list.add(new LanguageCount(code, languageName(code), rs.getInt(2)));
            }
        }
        return list;
    }

    /**
     * 투표 수가 많은(널리 본) 개봉 영화의 특징. koreanOnly면 한국어 영화만.
     * 시연 데이터 생성에 쓴다
     */
    public List<MovieFeatures> findFeaturesByVotes(int limit, boolean koreanOnly) throws SQLException {
        String sql = "SELECT m.id, m.release_year, m.vote_average, m.vote_count, m.original_language, "
            + "GROUP_CONCAT(mg.genre_id) AS genre_ids FROM movies m "
            + "LEFT JOIN movie_genres mg ON mg.movie_id = m.id "
            + "WHERE m.release_date <= CURDATE() AND m.poster_path IS NOT NULL "
            + (koreanOnly ? "AND m.original_language = 'ko' " : "")
            + "GROUP BY m.id ORDER BY m.vote_count DESC, m.id LIMIT ?";
        List<MovieFeatures> list = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, limit);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    Set<Integer> genres = new HashSet<>();
                    String ids = rs.getString("genre_ids");
                    if (ids != null) {
                        for (String id : ids.split(",")) {
                            genres.add(Integer.parseInt(id));
                        }
                    }
                    int year = rs.getInt("release_year");
                    list.add(new MovieFeatures(rs.getInt("id"), rs.wasNull() ? null : year,
                        rs.getDouble("vote_average"), rs.getInt("vote_count"), rs.getString("original_language"), genres));
                }
            }
        }
        return list;
    }

    /**
     * 후보 영화 중 장르·OTT 조건에 맞는 id(추천 필터, FR-41·47). 조건이 없으면 그대로.
     * providerIds는 DB의 실제 제공처 id 목록이고, 하나라도 제공하면 남긴다(OR)
     */
    public Set<Integer> filterIds(List<Integer> candidates, Integer genreId, List<Integer> providerIds)
            throws SQLException {
        if (candidates.isEmpty() || (genreId == null && providerIds.isEmpty())) {
            return new HashSet<>(candidates);
        }
        StringBuilder sql = new StringBuilder("SELECT m.id FROM movies m WHERE m.id IN (")
            .append(placeholders(candidates.size())).append(") ");
        List<Object> params = new ArrayList<>(candidates);
        if (genreId != null) {
            sql.append("AND EXISTS (SELECT 1 FROM movie_genres mg WHERE mg.movie_id = m.id AND mg.genre_id = ?) ");
            params.add(genreId);
        }
        if (!providerIds.isEmpty()) {
            sql.append("AND EXISTS (SELECT 1 FROM movie_watch_providers mw WHERE mw.movie_id = m.id "
                + "AND mw.provider_id IN (").append(placeholders(providerIds.size())).append(")) ");
            params.addAll(providerIds);
        }
        Set<Integer> ids = new HashSet<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql.toString())) {
            bind(pstmt, params);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
        }
        return ids;
    }

    /** 영화별 감독(취향 분석용) */
    public Map<Integer, List<PersonRef>> findDirectors(List<Integer> movieIds) throws SQLException {
        Map<Integer, List<PersonRef>> map = new HashMap<>();
        if (movieIds.isEmpty()) {
            return map;
        }
        String sql = "SELECT mc.movie_id, p.id, p.name, p.profile_path FROM movie_credits mc "
            + "JOIN people p ON p.id = mc.person_id WHERE mc.role = 'DIRECTOR' AND mc.movie_id IN ("
            + placeholders(movieIds.size()) + ")";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            bind(pstmt, new ArrayList<>(movieIds));
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    map.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>())
                        .add(new PersonRef(rs.getInt(2), rs.getString(3), rs.getString(4)));
                }
            }
        }
        return map;
    }

    /** 영화 요약 목록에 장르 이름을 채운다 */
    public void fillGenres(Connection conn, List<MovieSummary> items) throws SQLException {
        if (items.isEmpty()) {
            return;
        }
        Map<Integer, MovieSummary> byId = new HashMap<>();
        for (MovieSummary s : items) {
            byId.put(s.getId(), s);
        }
        String sql = "SELECT mg.movie_id, g.name FROM movie_genres mg JOIN genres g ON g.id = mg.genre_id "
            + "WHERE mg.movie_id IN (" + placeholders(byId.size()) + ") ORDER BY mg.movie_id, g.id";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            bind(pstmt, new ArrayList<>(byId.keySet()));
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    byId.get(rs.getInt(1)).getGenres().add(rs.getString(2));
                }
            }
        }
    }

    static MovieSummary mapSummary(ResultSet rs) throws SQLException {
        MovieSummary s = new MovieSummary();
        s.setId(rs.getInt("id"));
        s.setTitle(rs.getString("title"));
        s.setOriginalTitle(rs.getString("original_title"));
        int year = rs.getInt("release_year");
        s.setYear(rs.wasNull() ? null : year);
        Date date = rs.getDate("release_date");
        s.setReleaseDate(date == null ? null : date.toLocalDate());
        s.setPosterPath(rs.getString("poster_path"));
        s.setOriginalLanguage(rs.getString("original_language"));
        int count = rs.getInt("cnt");
        s.setTierCount(count);
        double avg = rs.getDouble("avg_score");
        if (!rs.wasNull() && count >= TierStats.MIN_COUNT_FOR_AVERAGE) {
            s.setAvgScore(TierScale.round1(avg));
            s.setAvgTier(TierScale.tierOfAverage(avg));
        }
        return s;
    }

    /** TMDB가 쓰는 비표준 언어 코드(Java Locale이 모르는 것) */
    private static final Map<String, String> TMDB_LANGUAGES = Map.of("cn", "광둥어");

    /** 언어 코드의 한국어 이름(ko → 한국어). 이름을 모르는 코드는 "기타(코드)" */
    static String languageName(String code) {
        if (code == null || code.equals("xx")) {
            return "언어 없음";
        }
        String known = TMDB_LANGUAGES.get(code);
        if (known != null) {
            return known;
        }
        String name = Locale.forLanguageTag(code).getDisplayLanguage(Locale.KOREAN);
        return (name == null || name.isBlank() || name.equals(code)) ? "기타(" + code + ")" : name;
    }

    /** LIKE 검색어의 %, _ 를 글자 그대로 찾도록 이스케이프 */
    static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    static String placeholders(int n) {
        return String.join(", ", Collections.nCopies(n, "?"));
    }

    static void bind(PreparedStatement pstmt, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            pstmt.setObject(i + 1, params.get(i));
        }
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
