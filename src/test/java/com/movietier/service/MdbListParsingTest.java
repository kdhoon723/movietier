//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.movietier.model.ExternalRating;
import com.movietier.model.mdblist.MdbListMovie;
import com.movietier.util.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/** MDBList 실제 응답 샘플(기생충, GET /tmdb/movie/496243) 파싱과 캐시 규칙(BR-50) */
class MdbListParsingTest {

    private static MdbListMovie sample() throws IOException {
        try (InputStream in = MdbListParsingTest.class.getResourceAsStream("/mdblist/tmdb_movie_496243.json")) {
            return JsonUtil.API_GSON.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8),
                MdbListMovie.class);
        }
    }

    @Test
    void 응답에서_IMDb와_로튼토마토_점수를_꺼낸다() throws IOException {
        MdbListMovie m = sample();
        assertEquals("tt6751668", m.getIds().getImdb());
        assertEquals(496243, m.getIds().getTmdb());
        assertEquals(8.5, m.rating("imdb").getValue());
        assertEquals(99.0, m.rating("tomatoes").getValue());
        assertEquals(90.0, m.rating("popcorn").getValue());
        assertNull(m.rating("없는출처"));
    }

    @Test
    void 캐시_형식으로_바꾼다() throws IOException {
        LocalDateTime now = LocalDateTime.of(2026, 12, 5, 12, 0);
        ExternalRating r = ExternalInfoService.toRating(new MdbListApiService.Result(sample(), false, null), now);
        assertEquals("OK", r.status());
        assertEquals(8.5, r.imdb());
        assertEquals(1212328, r.imdbVotes());
        assertEquals(99, r.rtCritic());
        assertEquals(90, r.rtAudience());

        assertEquals("NOT_FOUND",
            ExternalInfoService.toRating(new MdbListApiService.Result(null, true, null), now).status());
        assertEquals("ERROR",
            ExternalInfoService.toRating(new MdbListApiService.Result(null, false, "HTTP 429"), now).status());
    }

    @Test
    void 상태별_캐시_기간() {
        assertEquals(Duration.ofDays(7), ExternalInfoService.ttlOf("OK"));
        assertEquals(Duration.ofDays(30), ExternalInfoService.ttlOf("NOT_FOUND"));
        assertEquals(Duration.ofHours(1), ExternalInfoService.ttlOf("ERROR"));
        LocalDateTime now = LocalDateTime.now();
        assertFalse(ExternalInfoService.isExpired(now.minusDays(6), Duration.ofDays(7)));
        assertTrue(ExternalInfoService.isExpired(now.minusDays(8), Duration.ofDays(7)));
        assertTrue(ExternalInfoService.isExpired(null, Duration.ofDays(7)));
    }
}
