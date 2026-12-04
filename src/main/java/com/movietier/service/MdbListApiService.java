//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.model.mdblist.MdbListMovie;
import com.movietier.util.AppConfig;
import com.movietier.util.JsonUtil;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.logging.Logger;

/**
 * MDBList API 호출: GET https://api.mdblist.com/tmdb/movie/{tmdbId}?apikey=키
 * 응답 코드: 200 정상, 404 {"error":"Item not found"}, 401 {"error":"Invalid API key"}.
 * 무료 등급은 하루 1,000건(x-ratelimit-limit 헤더)이라 ExternalInfoService가 캐시를 먼저 본다.
 */
public class MdbListApiService {

    private static final Logger LOG = Logger.getLogger(MdbListApiService.class.getName());
    private static final String BASE_URL = "https://api.mdblist.com";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    /** 결과 종류: 찾음, 없음(404), 오류(그 밖) */
    public record Result(MdbListMovie movie, boolean notFound, String error) {
    }

    public Result byTmdbId(int tmdbId) {
        String key = AppConfig.get(AppConfig.MDBLIST_API_KEY);
        if (key == null) {
            return new Result(null, false, "MDBList 설정 없음");
        }
        LOG.info("MDBList 호출: tmdb movie " + tmdbId);
        HttpRequest request = HttpRequest.newBuilder(
                URI.create(BASE_URL + "/tmdb/movie/" + tmdbId + "?apikey=" + key))
            .timeout(TIMEOUT)
            .header("Accept", "application/json")
            .GET()
            .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status == 200) {
                return new Result(JsonUtil.API_GSON.fromJson(response.body(), MdbListMovie.class), false, null);
            }
            if (status == 404) {
                return new Result(null, true, null);
            }
            return new Result(null, false, "HTTP " + status);
        } catch (IOException e) {
            return new Result(null, false, "연결 오류: " + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(null, false, "중단됨");
        } catch (RuntimeException e) {
            return new Result(null, false, "JSON 파싱 실패");
        }
    }
}
