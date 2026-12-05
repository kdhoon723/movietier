//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.movietier.model.MovieFeatures;
import com.movietier.service.DemoCrowd.Member;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** 시연 데이터 2차(DemoCrowd): 가짜 영화 3,000편으로 만들어 규칙을 확인한다 */
class DemoCrowdTest {

    private static final int[] GENRES = {28, 12, 16, 35, 80, 18, 10751, 14, 36, 27, 10402, 9648, 10749, 878, 53, 10752};

    /** 투표 수가 긴 꼬리 분포인 가짜 영화 목록(씨앗 고정) */
    private static List<MovieFeatures> fakeMovies() {
        Random r = new Random(7);
        List<MovieFeatures> list = new ArrayList<>();
        for (int i = 1; i <= 3000; i++) {
            int votes = (int) (40000 * Math.pow(r.nextDouble(), 4)) + 50;
            Set<Integer> genres = new HashSet<>(List.of(GENRES[r.nextInt(GENRES.length)], GENRES[r.nextInt(GENRES.length)]));
            list.add(new MovieFeatures(i, 1950 + r.nextInt(76), 5 + r.nextDouble() * 4, votes,
                r.nextInt(6) == 0 ? "ko" : "en", genres));
        }
        return list;
    }

    @Test
    void sameSeedGivesSameResult() {
        List<MovieFeatures> movies = fakeMovies();
        assertEquals(DemoCrowd.generate(movies, 1L), DemoCrowd.generate(movies, 1L));
    }

    @Test
    void usernamesAndNicknamesAreUniqueAndDemoPrefixed() {
        List<Member> crowd = DemoCrowd.generate(fakeMovies(), 1L);
        assertEquals(105, crowd.size());
        Set<String> names = new HashSet<>();
        Set<String> nicks = new HashSet<>();
        Set<String> first = new HashSet<>();
        DemoDataService.GROUPS.forEach(g -> first.addAll(List.of(g.nicknames())));
        for (Member m : crowd) {
            assertTrue(m.username().startsWith("demo_") && m.username().length() <= 20, m.username());
            assertTrue(names.add(m.username()), "아이디 중복 " + m.username());
            assertTrue(nicks.add(m.nickname()), "닉네임 중복 " + m.nickname());
            assertFalse(first.contains(m.nickname()), "처음 20명과 닉네임 중복 " + m.nickname());
            assertTrue(m.nickname().length() <= 20);
        }
        // 처음 20명의 아이디(demo_action1~4 등)와 겹치지 않는다
        for (var g : DemoDataService.GROUPS) {
            for (int i = 1; i <= g.nicknames().length; i++) {
                assertFalse(names.contains("demo_" + g.key() + i));
            }
        }
    }

    @Test
    void scoresAndTimesStayInRange() {
        for (Member m : DemoCrowd.generate(fakeMovies(), 1L)) {
            assertTrue(m.scores().size() >= 30 && m.scores().size() <= 320, m.username() + " " + m.scores().size());
            assertEquals(m.scores().keySet(), m.times().keySet());
            m.scores().values().forEach(s -> assertTrue(s >= 1 && s <= 5));
            assertFalse(m.joinedAt().isBefore(DemoCrowd.UNTIL.minusDays(DemoCrowd.SPAN_DAYS)));
            m.times().values().forEach(t -> assertTrue(!t.isBefore(m.joinedAt()) && !t.isAfter(DemoCrowd.UNTIL)));
        }
    }

    @Test
    void famousMoviesGetAtLeastThreeRaters() {
        List<MovieFeatures> movies = fakeMovies();
        Map<Integer, Integer> raters = new HashMap<>();
        for (Member m : DemoCrowd.generate(movies, 1L)) {
            m.scores().keySet().forEach(id -> raters.merge(id, 1, Integer::sum));
        }
        for (MovieFeatures f : movies) {
            if (f.voteCount() >= DemoCrowd.FAMOUS) {
                assertTrue(raters.getOrDefault(f.id(), 0) >= DemoCrowd.MIN_FAMOUS_RATERS, "영화 " + f.id());
            }
        }
    }

    @Test
    void lightRatersOutnumberHeavyRaters() {
        int light = 0;
        int heavy = 0;
        for (Member m : DemoCrowd.generate(fakeMovies(), 1L)) {
            if (m.scores().size() <= 80) {
                light++;
            } else if (m.scores().size() >= 150) {
                heavy++;
            }
        }
        assertTrue(light > heavy, "적게 매긴 " + light + "명, 많이 매긴 " + heavy + "명");
    }
}
