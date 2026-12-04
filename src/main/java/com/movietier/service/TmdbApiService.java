//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.model.tmdb.TmdbGenreList;
import com.movietier.model.tmdb.TmdbMovieDetail;
import com.movietier.model.tmdb.TmdbPage;
import com.movietier.model.tmdb.TmdbPerson;
import com.movietier.util.AppConfig;
import com.movietier.util.JsonUtil;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * TMDB API v3 호출과 JSON 파싱.
 * - 모든 요청에 language=ko-KR (BR-40)
 * - 요청 간격을 50ms 이상 두어 초당 20건 이하로 조절 (NFR-08)
 * - 429(한도 초과)는 Retry-After만큼(최대 10초) 기다려 한 번 더, 시간 초과·5xx는 1초 뒤 한 번 더 시도 (EX-E08)
 * - API 키는 URL 쿼리에만 넣고 로그에는 경로만 남긴다
 */
public class TmdbApiService {

    private static final Logger LOG = Logger.getLogger(TmdbApiService.class.getName());
    private static final String DEFAULT_BASE_URL = "https://api.themoviedb.org/3";
    private static final long MIN_INTERVAL_NANOS = 50_000_000L;
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);

    private static final Object THROTTLE_LOCK = new Object();
    private static long nextRequestAt = 0;

    private final String baseUrl;
    private final Duration timeout;
    private final Supplier<String> apiKey;
    private final HttpClient client;

    public TmdbApiService() {
        this(DEFAULT_BASE_URL, DEFAULT_TIMEOUT, () -> AppConfig.get(AppConfig.TMDB_API_KEY));
    }

    /** 테스트에서 가짜 TMDB 서버 주소·짧은 시간 제한·키를 넣을 때 쓴다 */
    TmdbApiService(String baseUrl, Duration timeout, Supplier<String> apiKey) {
        this.baseUrl = baseUrl;
        this.timeout = timeout;
        this.apiKey = apiKey;
        this.client = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    /** 장르 목록 */
    public TmdbGenreList getGenres() throws TmdbException {
        return get("/genre/movie/list", Map.of(), TmdbGenreList.class);
    }

    /** discover/movie. 조건(sort_by, vote_count.gte, with_original_language 등)은 params로 받는다 */
    public TmdbPage discover(Map<String, String> params, int page) throws TmdbException {
        Map<String, String> query = new LinkedHashMap<>(params);
        query.put("include_adult", "false");
        query.put("page", String.valueOf(page));
        return get("/discover/movie", query, TmdbPage.class);
    }

    /** movie/top_rated: TMDB 평점 상위(TMDB가 자체 최소 투표 수 기준을 적용) */
    public TmdbPage topRated(int page) throws TmdbException {
        return get("/movie/top_rated", Map.of("page", String.valueOf(page)), TmdbPage.class);
    }

    /** trending/movie/week: 이번 주 트렌딩 */
    public TmdbPage trendingWeek(int page) throws TmdbException {
        return get("/trending/movie/week", Map.of("page", String.valueOf(page)), TmdbPage.class);
    }

    /** 영화 상세 + 출연진 + 시청 가능한 곳을 한 번에 받는다 */
    public TmdbMovieDetail movieDetail(int movieId) throws TmdbException {
        return get("/movie/" + movieId,
            Map.of("append_to_response", "credits,watch/providers"),
            TmdbMovieDetail.class);
    }

    /** search/movie: 제목으로 영화 검색 */
    public TmdbPage searchMovie(String query, int page) throws TmdbException {
        return get("/search/movie", Map.of("query", query, "page", String.valueOf(page),
            "include_adult", "false"), TmdbPage.class);
    }

    /** search/person: 이름으로 인물 검색 */
    public TmdbPerson.Page searchPerson(String query) throws TmdbException {
        return get("/search/person", Map.of("query", query, "include_adult", "false"), TmdbPerson.Page.class);
    }

    /** person/{id}?append_to_response=movie_credits: 인물과 그 인물의 영화 */
    public TmdbPerson.Detail personWithMovies(int personId) throws TmdbException {
        return get("/person/" + personId, Map.of("append_to_response", "movie_credits"), TmdbPerson.Detail.class);
    }

    /** GET 요청을 보내고 JSON 응답을 type 객체로 바꾼다 */
    <T> T get(String path, Map<String, String> params, Class<T> type) throws TmdbException {
        String body = getBody(path, params);
        try {
            return JsonUtil.API_GSON.fromJson(body, type);
        } catch (RuntimeException e) {
            throw new TmdbException(path, 0, "JSON 파싱 실패: " + e.getMessage());
        }
    }

    private String getBody(String path, Map<String, String> params) throws TmdbException {
        String key = apiKey.get();
        if (key == null) {
            throw TmdbException.notConfigured(path);
        }
        StringBuilder url = new StringBuilder(baseUrl).append(path)
            .append("?language=ko-KR");
        for (Map.Entry<String, String> e : params.entrySet()) {
            url.append('&').append(encode(e.getKey())).append('=').append(encode(e.getValue()));
        }
        url.append("&api_key=").append(encode(key));
        HttpRequest request = HttpRequest.newBuilder(URI.create(url.toString()))
            .timeout(timeout)
            .header("Accept", "application/json")
            .GET()
            .build();

        for (int attempt = 1; ; attempt++) {
            boolean last = attempt >= 2;
            try {
                throttle();
                HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int status = response.statusCode();
                if (status == 200) {
                    return response.body();
                }
                if (status == 429 && !last) {
                    long waitSec = response.headers().firstValue("Retry-After")
                        .map(TmdbApiService::parseLongOrOne).orElse(1L);
                    sleep(Math.min(10, Math.max(1, waitSec)) * 1000);
                    continue;
                }
                if (status >= 500 && !last) {
                    sleep(1000);
                    continue;
                }
                throw new TmdbException(path, status, "HTTP " + status);
            } catch (HttpTimeoutException e) {
                if (last) {
                    throw new TmdbException(path, 0, "시간 초과");
                }
                sleep(1000);
            } catch (IOException e) {
                if (last) {
                    throw new TmdbException(path, 0, "연결 오류: " + e.getClass().getSimpleName());
                }
                sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new TmdbException(path, 0, "중단됨");
            }
            LOG.fine(() -> "TMDB 재시도: " + path);
        }
    }

    /** 모든 스레드가 공유하는 요청 간격 조절 */
    private static void throttle() throws InterruptedException {
        long waitNanos;
        synchronized (THROTTLE_LOCK) {
            long now = System.nanoTime();
            long start = Math.max(now, nextRequestAt);
            nextRequestAt = start + MIN_INTERVAL_NANOS;
            waitNanos = start - now;
        }
        if (waitNanos > 0) {
            Thread.sleep(waitNanos / 1_000_000, (int) (waitNanos % 1_000_000));
        }
    }

    private static long parseLongOrOne(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private static void sleep(long millis) throws TmdbException {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TmdbException("", 0, "중단됨");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /** TMDB 호출 실패. 메시지에는 경로와 상태만 넣고 키는 넣지 않는다 */
    public static class TmdbException extends Exception {
        /** 키가 없을 때 화면에 그대로 보여줄 문구(EX-E19) */
        public static final String NOT_CONFIGURED = "TMDB 설정이 없어요";

        private final int status;
        private final boolean notConfigured;

        public TmdbException(String path, int status, String message) {
            this(path, status, message, false);
        }

        private TmdbException(String path, int status, String message, boolean notConfigured) {
            super("TMDB " + path + " 실패: " + message);
            this.status = status;
            this.notConfigured = notConfigured;
        }

        static TmdbException notConfigured(String path) {
            return new TmdbException(path, 0, NOT_CONFIGURED, true);
        }

        /** TMDB_API_KEY 설정이 없어서 요청을 보내지 않았으면 true */
        public boolean isNotConfigured() {
            return notConfigured;
        }

        /** HTTP 상태 코드(연결 오류·시간 초과는 0) */
        public int getStatus() {
            return status;
        }
    }
}
