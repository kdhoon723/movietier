//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.ExternalRatingDAO;
import com.movietier.dao.WatchProviderDAO;
import com.movietier.model.ExternalRating;
import com.movietier.model.ProviderView;
import com.movietier.model.mdblist.MdbListMovie;
import com.movietier.service.TmdbApiService.TmdbException;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * 외부 정보 캐시(BR-49, BR-50): 국내 OTT(TMDB watch/providers)와 외부 평점(MDBList).
 * 캐시가 유효하면 DB 값을 쓰고, 없거나 만료됐을 때만 외부 API를 부른다.
 */
public class ExternalInfoService {

    private static final Logger LOG = Logger.getLogger(ExternalInfoService.class.getName());

    static final Duration PROVIDER_TTL = Duration.ofDays(7);
    static final Duration RATING_OK_TTL = Duration.ofDays(7);
    static final Duration RATING_NOT_FOUND_TTL = Duration.ofDays(30);
    static final Duration RATING_ERROR_TTL = Duration.ofHours(1);

    private final WatchProviderDAO providerDAO = new WatchProviderDAO();
    private final ExternalRatingDAO ratingDAO = new ExternalRatingDAO();
    private final MdbListApiService mdbList = new MdbListApiService();
    private final CollectService collectService = new CollectService();
    private final MovieService movieService = new MovieService();

    /** 영화 상세의 외부 정보(M3): { providers: {status, items, fetchedAt}, ratings: {...} } */
    public Map<String, Object> external(int movieId) throws SQLException {
        movieService.ensureMovie(movieId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("providers", providers(movieId));
        body.put("ratings", rating(movieId));
        return body;
    }

    /** 국내 OTT. 캐시가 7일 지났거나 없으면 TMDB에서 다시 받는다. 실패하면 있던 캐시를 status=ERROR로 돌려준다 */
    public Map<String, Object> providers(int movieId) throws SQLException {
        String status = "OK";
        if (isExpired(providerDAO.fetchedAt(List.of(movieId)).get(movieId), PROVIDER_TTL)) {
            status = refreshProviders(movieId) ? "OK" : "ERROR";
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", status);
        result.put("items", providerDAO.findForMovies(List.of(movieId)).getOrDefault(movieId, List.of()));
        result.put("fetchedAt", providerDAO.fetchedAt(List.of(movieId)).get(movieId));
        return result;
    }

    /** 추천 목록용: 캐시가 만료된 영화만 최대 limit편 새로 받은 뒤 전체 OTT를 돌려준다(BR-23) */
    public Map<Integer, List<ProviderView>> providersFor(List<Integer> movieIds, int refreshLimit)
            throws SQLException {
        Map<Integer, LocalDateTime> fetched = providerDAO.fetchedAt(movieIds);
        int refreshed = 0;
        for (int id : movieIds) {
            if (refreshed >= refreshLimit) {
                break;
            }
            if (isExpired(fetched.get(id), PROVIDER_TTL)) {
                refreshProviders(id);
                refreshed++;
            }
        }
        return providerDAO.findForMovies(movieIds);
    }

    /** TMDB 상세(watch/providers 포함)를 다시 받아 저장. 성공 여부 */
    boolean refreshProviders(int movieId) {
        try {
            LOG.info("TMDB OTT 갱신: movie " + movieId);
            collectService.saveDetail(movieId);
            return true;
        } catch (TmdbException | SQLException e) {
            LOG.warning("OTT 갱신 실패: " + e.getMessage());
            return false;
        }
    }

    /** 외부 평점. 상태별 캐시 기간이 지났을 때만 MDBList를 부른다 */
    public ExternalRating rating(int movieId) throws SQLException {
        ExternalRating cached = ratingDAO.find(movieId);
        if (cached != null && !isExpired(cached.fetchedAt(), ttlOf(cached.status()))) {
            return cached;
        }
        MdbListApiService.Result result = mdbList.byTmdbId(movieId);
        ExternalRating fresh = toRating(result, LocalDateTime.now());
        if ("ERROR".equals(fresh.status())) {
            LOG.warning("MDBList 실패: movie " + movieId + " " + result.error());
        }
        ratingDAO.save(movieId, fresh);
        return fresh;
    }

    /** MDBList 결과를 캐시 형식으로 바꾼다. IMDb와 로튼토마토 점수가 모두 없으면 NOT_FOUND */
    static ExternalRating toRating(MdbListApiService.Result result, LocalDateTime now) {
        if (result.notFound()) {
            return new ExternalRating("NOT_FOUND", null, null, null, null, now);
        }
        if (result.movie() == null) {
            return new ExternalRating("ERROR", null, null, null, null, now);
        }
        MdbListMovie m = result.movie();
        MdbListMovie.Rating imdb = m.rating("imdb");
        MdbListMovie.Rating critic = m.rating("tomatoes");
        MdbListMovie.Rating audience = m.rating("popcorn");
        Double imdbValue = imdb == null ? null : imdb.getValue();
        Integer imdbVotes = imdb == null || imdb.getVotes() == null ? null : imdb.getVotes().intValue();
        Integer rtCritic = critic == null || critic.getValue() == null ? null : (int) Math.round(critic.getValue());
        Integer rtAudience = audience == null || audience.getValue() == null ? null
            : (int) Math.round(audience.getValue());
        if (imdbValue == null && rtCritic == null && rtAudience == null) {
            return new ExternalRating("NOT_FOUND", null, null, null, null, now);
        }
        return new ExternalRating("OK", imdbValue, imdbVotes, rtCritic, rtAudience, now);
    }

    static Duration ttlOf(String status) {
        return switch (status) {
            case "OK" -> RATING_OK_TTL;
            case "NOT_FOUND" -> RATING_NOT_FOUND_TTL;
            default -> RATING_ERROR_TTL;
        };
    }

    static boolean isExpired(LocalDateTime fetchedAt, Duration ttl) {
        return fetchedAt == null || fetchedAt.plus(ttl).isBefore(LocalDateTime.now());
    }
}
