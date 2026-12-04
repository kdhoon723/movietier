//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.movietier.model.tmdb.TmdbCredits;
import com.movietier.model.tmdb.TmdbGenreList;
import com.movietier.model.tmdb.TmdbMovie;
import com.movietier.model.tmdb.TmdbMovieDetail;
import com.movietier.model.tmdb.TmdbPage;
import com.movietier.model.tmdb.TmdbWatchProviders;
import com.movietier.util.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

/** 실제 TMDB 응답을 저장한 샘플 JSON(src/test/resources/tmdb)을 Gson으로 파싱해 확인한다 */
class TmdbParsingTest {

    private static String read(String name) throws IOException {
        try (InputStream in = TmdbParsingTest.class.getResourceAsStream("/tmdb/" + name)) {
            assertNotNull(in, name + " 샘플이 없음");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void 장르_목록() throws IOException {
        TmdbGenreList list = JsonUtil.API_GSON.fromJson(read("genre_list.json"), TmdbGenreList.class);
        assertEquals(19, list.getGenres().size());
        assertTrue(list.getGenres().stream().anyMatch(g -> g.getId() == 28 && g.getName().equals("액션")));
    }

    @Test
    void 인기_영화_목록_페이지() throws IOException {
        TmdbPage page = JsonUtil.API_GSON.fromJson(read("discover_page1.json"), TmdbPage.class);
        assertEquals(1, page.getPage());
        assertTrue(page.getTotalPages() > 1);
        assertEquals(20, page.getResults().size());
        TmdbMovie first = page.getResults().get(0);
        assertTrue(first.getId() > 0);
        assertFalse(first.getTitle().isBlank());
        assertFalse(first.getGenreIds().isEmpty());
        assertTrue(first.getVoteCount() >= 200, "vote_count.gte=200 조건");
        System.out.println("1페이지 첫 영화: " + first.getTitle() + " (" + first.getReleaseDate()
            + ", 투표 " + first.getVoteCount() + ", 장르 " + first.getGenreIds() + ")");
    }

    @Test
    void 영화_상세와_출연진_OTT() throws IOException {
        TmdbMovieDetail d = JsonUtil.API_GSON.fromJson(read("movie_detail_496243.json"), TmdbMovieDetail.class);
        assertEquals(496243, d.getId());
        assertEquals("기생충", d.getTitle());
        assertEquals("ko", d.getOriginalLanguage());
        assertEquals("tt6751668", d.getImdbId());
        assertTrue(d.getRuntime() > 100);
        assertEquals("2019-05-30", d.getReleaseDate());
        assertFalse(d.getGenres().isEmpty());

        List<String> directors = d.getCredits().getCrew().stream()
            .filter(c -> "Director".equals(c.getJob()))
            .map(TmdbCredits.Crew::getName)
            .toList();
        assertEquals(List.of("봉준호"), directors);
        assertEquals(0, d.getCredits().getCast().get(0).getOrder());

        List<TmdbWatchProviders.Provider> kr = d.getWatchProviders().koreaFlatrate();
        assertTrue(kr.stream().anyMatch(p -> p.getProviderId() == 8), "넷플릭스(8) 정액제 제공");
        System.out.println("기생충 감독 " + directors + ", 국내 정액제 OTT "
            + kr.stream().map(TmdbWatchProviders.Provider::getProviderName).toList());
    }
}
