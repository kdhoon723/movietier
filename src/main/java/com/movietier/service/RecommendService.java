//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.MovieDAO;
import com.movietier.model.MovieSearch;
import com.movietier.model.MovieSummary;
import com.movietier.model.ProviderView;
import com.movietier.model.User;
import com.movietier.util.ProviderNames;
import com.movietier.util.TierScale;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 추천(FR-41, FR-47, BR-20~24) */
public class RecommendService {

    static final int MAX_ITEMS = 30;
    static final int WIDEN_BELOW = 10;
    static final double A_TIER = 3.5;
    static final double B_TIER = 2.5;
    static final int PROVIDER_REFRESH_LIMIT = 12;
    /** EX-E12: 추천 후보가 없을 때 대신 보여줄 우리 평균 상위 영화 수 */
    static final int FALLBACK_ITEMS = 12;

    private final MovieDAO movieDAO = new MovieDAO();
    private final ExternalInfoService externalInfo = new ExternalInfoService();
    private final MovieService movieService = new MovieService();

    /** 계산한 후보 하나 */
    record Scored(int movieId, double score, int neighborCount, double avg) {
    }

    /**
     * genre: 장르 id(선택), providers: 대표 OTT id 쉼표 목록(선택)
     */
    public Map<String, Object> recommend(User user, String genre, String providers) throws SQLException {
        Integer genreId = MovieService.trimToNull(genre) == null ? null : MovieService.parsePositive(genre, "장르");
        List<Integer> providerIds = new ArrayList<>();
        if (MovieService.trimToNull(providers) != null) {
            for (String part : providers.split(",")) {
                if (!part.isBlank()) {
                    providerIds.addAll(ProviderNames.expand(MovieService.parsePositive(part, "OTT")));
                }
            }
        }

        TasteEngine engine = TasteEngine.load();
        int mine = engine.ratedCount(user.getId());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("myTierCount", mine);
        body.put("goal", TierService.GOAL);
        if (mine < TierService.GOAL) {
            body.put("locked", true);
            body.put("items", List.of());
            return body;
        }

        // 이웃이 평가했고 내가 안 매긴 영화 → 조건 필터 → 예상 점수 계산
        List<Integer> candidates = engine.candidateMovies(user.getId());
        Set<Integer> allowed = movieDAO.filterIds(candidates, genreId, providerIds);
        List<Scored> scored = new ArrayList<>();
        for (int movieId : candidates) {
            if (!allowed.contains(movieId)) {
                continue;
            }
            TasteEngine.Estimate e = engine.estimate(user.getId(), movieId);
            if (e.score() != null) {
                scored.add(new Scored(movieId, e.score(), e.neighborCount(), engine.movieAverage(movieId)));
            }
        }
        // BR-21: 예상 점수, 이웃 수, 우리 평균 점수 내림차순
        scored.sort(Comparator.comparingDouble(Scored::score).reversed()
            .thenComparing(Comparator.comparingInt(Scored::neighborCount).reversed())
            .thenComparing(Comparator.comparingDouble(Scored::avg).reversed())
            .thenComparingInt(Scored::movieId));

        // BR-22: A 이상 최대 30편, 10편 미만이면 B까지
        List<Scored> picked = scored.stream().filter(s -> s.score() >= A_TIER).limit(MAX_ITEMS).toList();
        boolean widened = false;
        if (picked.size() < WIDEN_BELOW) {
            picked = scored.stream().filter(s -> s.score() >= B_TIER).limit(MAX_ITEMS).toList();
            widened = true;
        }

        List<Integer> ids = picked.stream().map(Scored::movieId).toList();
        Map<Integer, MovieSummary> summaries = new LinkedHashMap<>();
        for (MovieSummary s : movieDAO.findSummaries(ids)) {
            summaries.put(s.getId(), s);
        }
        Map<Integer, List<ProviderView>> ott = externalInfo.providersFor(ids, PROVIDER_REFRESH_LIMIT);

        List<Map<String, Object>> items = new ArrayList<>();
        for (Scored s : picked) {
            MovieSummary movie = summaries.get(s.movieId());
            if (movie == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("movie", movie);
            Map<String, Object> prediction = new LinkedHashMap<>();
            prediction.put("score", TierScale.round1(s.score()));
            prediction.put("tier", TierScale.tierOfAverage(s.score()));
            prediction.put("neighborCount", s.neighborCount());
            item.put("prediction", prediction);
            item.put("providers", ott.getOrDefault(s.movieId(), List.of()));
            items.add(item);
        }
        body.put("locked", false);
        body.put("widened", widened);
        body.put("candidateCount", scored.size());
        body.put("items", items);
        // EX-E12: 조건 없이도 추천이 0편이면(비슷한 사용자가 없음) 내가 안 매긴 우리 평균 상위 영화를 대신 준다.
        // 장르·OTT 조건 때문에 0편이면 조건을 바꾸라는 안내가 맞으므로 대신 주지 않는다
        if (items.isEmpty() && genreId == null && providerIds.isEmpty()) {
            body.put("fallback", averageTop(user));
        }
        return body;
    }

    /** 우리 평균 티어 상위(BR-07 정렬) 중 내가 아직 안 매긴 영화 */
    private List<MovieSummary> averageTop(User user) throws SQLException {
        List<MovieSummary> top = movieDAO.search(
            new MovieSearch(null, null, null, null, null, null, "avgTier", 1, 60)).items();
        movieService.fillMyTiers(top, user);
        return top.stream()
            .filter(m -> m.getMyTier() == null && m.getAvgTier() != null)
            .limit(FALLBACK_ITEMS)
            .toList();
    }
}
