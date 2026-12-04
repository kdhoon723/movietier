//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.GenreDAO;
import com.movietier.dao.MovieDAO;
import com.movietier.dao.TierDAO;
import com.movietier.model.MovieDetail;
import com.movietier.model.MovieSearch;
import com.movietier.model.MovieSummary;
import com.movietier.model.PageResult;
import com.movietier.model.Prediction;
import com.movietier.model.User;
import com.movietier.model.tmdb.TmdbMovie;
import com.movietier.model.tmdb.TmdbMovieDetail;
import com.movietier.model.tmdb.TmdbPerson;
import com.movietier.service.TmdbApiService.TmdbException;
import com.movietier.util.ApiException;
import com.movietier.util.TierScale;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 영화 탐색·상세·TMDB 검색(FR-15, FR-20~23) */
public class MovieService {

    public static final int PAGE_SIZE = 24;
    private static final Set<String> SORTS = Set.of("avgTier", "tierCount", "release", "releaseAsc", "popularity");
    private static final Pattern LANG = Pattern.compile("^[a-z]{2,3}$");

    private final MovieDAO movieDAO = new MovieDAO();
    private final GenreDAO genreDAO = new GenreDAO();
    private final TierDAO tierDAO = new TierDAO();
    private final TmdbApiService tmdb = new TmdbApiService();
    private final CollectService collectService = new CollectService();

    /**
     * 탐색 조건을 검증해 검색한다. 정해진 값 밖의 정렬·연대·언어는 400.
     * decade: "old"(1960년 이전) 또는 1960, 1970 … 2020
     */
    public PageResult<MovieSummary> search(String q, String person, String genre, String decade, String lang,
                                           String sort, String page, User user) throws SQLException {
        q = trimToNull(q);
        person = trimToNull(person);
        if ((q != null && q.length() > 50) || (person != null && person.length() > 50)) {
            throw ApiException.badRequest("검색어는 50자 이내로 입력해 주세요");
        }
        Integer genreId = null;
        if (trimToNull(genre) != null) {
            genreId = parsePositive(genre, "장르");
        }
        Integer yearFrom = null;
        Integer yearTo = null;
        decade = trimToNull(decade);
        if (decade != null) {
            if (decade.equals("old")) {
                yearTo = 1959;
            } else {
                int d = parsePositive(decade, "연대");
                if (d < 1960 || d > 2020 || d % 10 != 0) {
                    throw ApiException.badRequest("연대 값이 올바르지 않아요");
                }
                yearFrom = d;
                yearTo = d + 9;
            }
        }
        lang = trimToNull(lang);
        if (lang != null && !LANG.matcher(lang).matches()) {
            throw ApiException.badRequest("언어 값이 올바르지 않아요");
        }
        sort = trimToNull(sort) == null ? "popularity" : sort.trim();
        if (!SORTS.contains(sort)) {
            throw ApiException.badRequest("정렬 값이 올바르지 않아요: " + sort);
        }
        int pageNo = trimToNull(page) == null ? 1 : parsePositive(page, "페이지");

        PageResult<MovieSummary> result = movieDAO.search(
            new MovieSearch(q, person, genreId, yearFrom, yearTo, lang, sort, pageNo, PAGE_SIZE));
        fillMyTiers(result.items(), user);
        return result;
    }

    /** 로그인 사용자의 티어를 목록에 채운다 */
    public void fillMyTiers(List<MovieSummary> items, User user) throws SQLException {
        if (user == null || items.isEmpty()) {
            return;
        }
        Map<Integer, Integer> mine = tierDAO.scoresOf(user.getId(), items.stream().map(MovieSummary::getId).toList());
        for (MovieSummary s : items) {
            Integer score = mine.get(s.getId());
            s.setMyTier(score == null ? null : TierScale.letterOf(score));
        }
    }

    /**
     * 영화 상세. DB에 없으면 TMDB에서 받아 저장한 뒤 보여준다(BR-48).
     * 예상 티어는 PredictionService가 계산한다.
     */
    public MovieDetail detail(int movieId, User user, PredictionService predictionService) throws SQLException {
        ensureMovie(movieId);
        MovieDetail d = movieDAO.findDetail(movieId);
        d.setStats(tierDAO.statsOf(movieId));
        if (user == null) {
            d.setPrediction(Prediction.unavailable("LOGIN_REQUIRED", null));
        } else {
            Integer mine = tierDAO.scoresOf(user.getId(), List.of(movieId)).get(movieId);
            d.setMyTier(mine == null ? null : TierScale.letterOf(mine));
            d.setPrediction(predictionService.predict(user.getId(), movieId));
        }
        return d;
    }

    /**
     * 영화가 DB에 없으면 TMDB 상세를 받아 저장한다(source = SEARCH).
     * TMDB에 없는 id는 404, TMDB 오류는 502(EX-E06, EX-E07)
     */
    public void ensureMovie(int movieId) throws SQLException {
        if (movieId <= 0) {
            throw ApiException.notFound("MOVIE_NOT_FOUND", "영화를 찾을 수 없어요");
        }
        if (movieDAO.exists(movieId)) {
            return;
        }
        TmdbMovieDetail detail;
        try {
            detail = tmdb.movieDetail(movieId);
        } catch (TmdbException e) {
            if (e.getStatus() == 404) {
                throw ApiException.notFound("MOVIE_NOT_FOUND", "영화를 찾을 수 없어요");
            }
            throw tmdbUnavailable(e);
        }
        if (detail.isAdult()) {
            throw ApiException.notFound("MOVIE_NOT_FOUND", "영화를 찾을 수 없어요");
        }
        collectService.storeDetail(detail, "SEARCH");
    }

    /**
     * DB에 없는 영화를 TMDB에서 찾는다(FR-23). type=movie는 제목 검색,
     * type=person은 가장 잘 맞는 인물 한 명의 출연·감독 영화. DB에 이미 있는 영화는 뺀다.
     */
    public Map<String, Object> searchTmdb(String q, String type) throws SQLException {
        q = trimToNull(q);
        if (q == null || q.length() > 50) {
            throw ApiException.badRequest("검색어를 1~50자로 입력해 주세요");
        }
        type = trimToNull(type) == null ? "movie" : type.trim();
        List<TmdbMovie> found = new ArrayList<>();
        String personName = null;
        try {
            if (type.equals("movie")) {
                found.addAll(tmdb.searchMovie(q, 1).getResults());
            } else if (type.equals("person")) {
                List<TmdbPerson> people = tmdb.searchPerson(q).getResults();
                if (!people.isEmpty()) {
                    TmdbPerson.Detail p = tmdb.personWithMovies(people.get(0).getId());
                    personName = p.getName();
                    if (p.getMovieCredits() != null) {
                        found.addAll(p.getMovieCredits().getCast());
                        p.getMovieCredits().getCrew().stream()
                            .filter(c -> "Director".equals(c.getJob()))
                            .forEach(found::add);
                    }
                }
            } else {
                throw ApiException.badRequest("type은 movie 또는 person이어야 해요");
            }
        } catch (TmdbException e) {
            throw tmdbUnavailable(e);
        }

        // 중복 제거, 성인물 제외, 투표 수 많은 순 상위 20편
        Map<Integer, TmdbMovie> unique = new LinkedHashMap<>();
        found.stream()
            .filter(m -> !m.isAdult())
            .sorted(Comparator.comparingInt(TmdbMovie::getVoteCount).reversed())
            .forEach(m -> unique.putIfAbsent(m.getId(), m));
        Set<Integer> inDb = movieDAO.existingIds(new ArrayList<>(unique.keySet()));

        List<Map<String, Object>> items = new ArrayList<>();
        for (TmdbMovie m : unique.values()) {
            if (inDb.contains(m.getId()) || items.size() >= 20) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", m.getId());
            item.put("title", m.getTitle() == null || m.getTitle().isBlank() ? m.getOriginalTitle() : m.getTitle());
            item.put("originalTitle", m.getOriginalTitle());
            String date = m.getReleaseDate();
            item.put("year", date != null && date.length() >= 4 ? Integer.valueOf(date.substring(0, 4)) : null);
            item.put("posterPath", m.getPosterPath());
            item.put("inDb", false);
            items.add(item);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", type);
        body.put("person", personName);
        body.put("inDbCount", inDb.size());
        body.put("items", items);
        return body;
    }

    public GenreDAO genres() {
        return genreDAO;
    }

    public MovieDAO movies() {
        return movieDAO;
    }

    /** TMDB 실패를 502로 바꾼다. 키 설정이 없으면 그 사실을 알려 준다(EX-E19) */
    static ApiException tmdbUnavailable(TmdbException e) {
        if (e.isNotConfigured()) {
            return new ApiException(502, "TMDB_UNAVAILABLE", TmdbException.NOT_CONFIGURED);
        }
        return new ApiException(502, "TMDB_UNAVAILABLE", "영화 정보를 가져오지 못했어요. 잠시 후 다시 시도해 주세요");
    }

    static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    static int parsePositive(String value, String label) {
        try {
            int n = Integer.parseInt(value.trim());
            if (n >= 1) {
                return n;
            }
        } catch (NumberFormatException e) {
            // 아래에서 400으로 처리
        }
        throw ApiException.badRequest(label + " 값이 올바르지 않아요: " + value);
    }
}
