//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.TierDAO;
import com.movietier.service.TasteMath.Neighbor;
import com.movietier.service.TasteMath.Similarity;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 전체 티어를 메모리에 올려 TasteMath 계산을 돌리는 객체. 요청 하나마다 새로 만든다.
 * 티어 수만 건 규모에서는 전체를 읽어도 수십 ms 안에 끝난다(NFR-07).
 */
public class TasteEngine {

    private final Map<Integer, Map<Integer, Integer>> byUser;
    private final Map<Integer, Map<Integer, Integer>> byMovie = new HashMap<>();
    private final Map<Integer, Double> means = new HashMap<>();
    private final Map<Integer, Map<Integer, Similarity>> simCache = new HashMap<>();

    public TasteEngine(Map<Integer, Map<Integer, Integer>> byUser) {
        this.byUser = byUser;
        for (Map.Entry<Integer, Map<Integer, Integer>> u : byUser.entrySet()) {
            means.put(u.getKey(), TasteMath.mean(u.getValue()));
            for (Map.Entry<Integer, Integer> r : u.getValue().entrySet()) {
                byMovie.computeIfAbsent(r.getKey(), k -> new HashMap<>()).put(u.getKey(), r.getValue());
            }
        }
    }

    public static TasteEngine load() throws SQLException {
        return new TasteEngine(new TierDAO().findAllScores());
    }

    /** 사용자 예상 결과: score가 null이면 이웃 부족 */
    public record Estimate(Double score, int neighborCount) {
    }

    public Map<Integer, Integer> ratingsOf(int userId) {
        return byUser.getOrDefault(userId, Map.of());
    }

    public int ratedCount(int userId) {
        return ratingsOf(userId).size();
    }

    public double meanOf(int userId) {
        return means.getOrDefault(userId, 0.0);
    }

    /** 영화의 우리 사이트 평균 점수(평가 없으면 0) */
    public double movieAverage(int movieId) {
        return TasteMath.mean(byMovie.getOrDefault(movieId, Map.of()));
    }

    /** 두 사용자 유사도. 공통 5편 미만이면 null */
    public Similarity similarity(int u, int v) {
        return similaritiesOf(u).get(v);
    }

    /** u와 비교 가능한(공통 5편 이상) 모든 사용자의 유사도 */
    public Map<Integer, Similarity> similaritiesOf(int u) {
        return simCache.computeIfAbsent(u, key -> {
            Map<Integer, Similarity> map = new HashMap<>();
            Map<Integer, Integer> mine = ratingsOf(u);
            if (mine.isEmpty()) {
                return map;
            }
            for (Map.Entry<Integer, Map<Integer, Integer>> other : byUser.entrySet()) {
                int v = other.getKey();
                if (v == u) {
                    continue;
                }
                Similarity s = TasteMath.similarity(mine, meanOf(u), other.getValue(), meanOf(v));
                if (s != null) {
                    map.put(v, s);
                }
            }
            return map;
        });
    }

    /** u의 영화 i 예상 점수(BR-15, BR-16) */
    public Estimate estimate(int u, int movieId) {
        Map<Integer, Similarity> sims = similaritiesOf(u);
        List<Neighbor> candidates = new ArrayList<>();
        for (Map.Entry<Integer, Integer> r : byMovie.getOrDefault(movieId, Map.of()).entrySet()) {
            Similarity s = sims.get(r.getKey());
            if (s != null) {
                candidates.add(new Neighbor(r.getKey(), s.shrunk(), r.getValue() - meanOf(r.getKey())));
            }
        }
        List<Neighbor> neighbors = TasteMath.selectNeighbors(candidates);
        return new Estimate(TasteMath.predict(meanOf(u), neighbors), neighbors.size());
    }

    /** 이웃(sim′ > 0.1)이 평가했고 u는 아직 안 매긴 영화들 */
    public List<Integer> candidateMovies(int u) {
        Map<Integer, Integer> mine = ratingsOf(u);
        List<Integer> result = new ArrayList<>();
        Map<Integer, Boolean> seen = new HashMap<>();
        for (Map.Entry<Integer, Similarity> s : similaritiesOf(u).entrySet()) {
            if (s.getValue().shrunk() <= TasteMath.MIN_NEIGHBOR_SIM) {
                continue;
            }
            for (int movieId : ratingsOf(s.getKey()).keySet()) {
                if (!mine.containsKey(movieId) && seen.putIfAbsent(movieId, true) == null) {
                    result.add(movieId);
                }
            }
        }
        return result;
    }
}
