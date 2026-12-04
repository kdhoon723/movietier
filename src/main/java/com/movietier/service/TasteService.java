//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.MovieDAO;
import com.movietier.dao.UserDAO;
import com.movietier.model.MovieSummary;
import com.movietier.model.PersonRef;
import com.movietier.model.TierBoard;
import com.movietier.model.User;
import com.movietier.service.TasteMath.Similarity;
import com.movietier.util.ApiException;
import com.movietier.util.TierScale;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** 내 취향 분석(FR-42), 사용자 목록·일치도(FR-43, FR-44), 다른 사람 티어표(FR-45) */
public class TasteService {

    static final int MIN_GENRE = 3;
    static final int MIN_DECADE = 3;
    static final int MIN_DIRECTOR = 2;
    static final int TOP = 5;

    private final MovieDAO movieDAO = new MovieDAO();
    private final UserDAO userDAO = new UserDAO();
    private final TierService tierService = new TierService();

    /** 그룹 하나의 보정 점수 평균 */
    public record GroupDelta(String name, double delta, int count) {
    }

    /** 내 취향 분석(BR-30~33) */
    public Map<String, Object> analyze(User user) throws SQLException {
        TasteEngine engine = TasteEngine.load();
        Map<Integer, Integer> mine = engine.ratingsOf(user.getId());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tierCount", mine.size());
        body.put("goal", TierService.GOAL);
        Map<String, Integer> distribution = new LinkedHashMap<>();
        for (String letter : TierScale.LETTERS) {
            distribution.put(letter, 0);
        }
        mine.values().forEach(s -> distribution.merge(TierScale.letterOf(s), 1, Integer::sum));
        body.put("distribution", distribution);
        if (mine.size() < TierService.GOAL) {
            body.put("locked", true);
            return body;
        }
        double mean = engine.meanOf(user.getId());
        List<Integer> ids = new ArrayList<>(mine.keySet());
        List<MovieSummary> movies = movieDAO.findSummaries(ids);
        Map<Integer, List<PersonRef>> directors = movieDAO.findDirectors(ids);

        // 영화마다 보정 점수 d를 각 그룹(장르, 감독, 연대)에 더한다
        Map<String, double[]> genres = new HashMap<>();
        Map<String, double[]> directorSums = new HashMap<>();
        Map<String, double[]> decades = new HashMap<>();
        for (MovieSummary m : movies) {
            double d = mine.get(m.getId()) - mean;
            for (String g : m.getGenres()) {
                add(genres, g, d);
            }
            for (PersonRef p : directors.getOrDefault(m.getId(), List.of())) {
                add(directorSums, p.name(), d);
            }
            if (m.getYear() != null) {
                add(decades, decadeOf(m.getYear()), d);
            }
        }
        body.put("locked", false);
        body.put("mean", TierScale.round1(mean));
        body.put("genres", ranked(genres, MIN_GENRE));
        body.put("directors", ranked(directorSums, MIN_DIRECTOR));
        body.put("decades", ranked(decades, MIN_DECADE));
        return body;
    }

    private static void add(Map<String, double[]> sums, String key, double d) {
        double[] s = sums.computeIfAbsent(key, k -> new double[2]);
        s[0] += d;
        s[1]++;
    }

    /** 표본 기준 이상인 그룹을 후한 순(+)·박한 순(−) 상위 5개씩 */
    static Map<String, List<GroupDelta>> ranked(Map<String, double[]> sums, int minCount) {
        List<GroupDelta> all = new ArrayList<>();
        sums.forEach((name, s) -> {
            if (s[1] >= minCount) {
                all.add(new GroupDelta(name, Math.round(s[0] / s[1] * 100) / 100.0, (int) s[1]));
            }
        });
        Map<String, List<GroupDelta>> result = new LinkedHashMap<>();
        result.put("generous", all.stream().filter(g -> g.delta() > 0)
            .sorted(Comparator.comparingDouble(GroupDelta::delta).reversed().thenComparing(GroupDelta::name))
            .limit(TOP).toList());
        result.put("harsh", all.stream().filter(g -> g.delta() < 0)
            .sorted(Comparator.comparingDouble(GroupDelta::delta).thenComparing(GroupDelta::name))
            .limit(TOP).toList());
        return result;
    }

    /** BR-33 연대 구분 */
    static String decadeOf(int year) {
        if (year < 1960) {
            return "1960년대 이전";
        }
        return (year / 10 * 10) + "년대";
    }

    /** 사용자 목록(평가 1편 이상). 로그인했으면 나와의 일치도를 붙인다. sort: match, tierCount */
    public List<Map<String, Object>> users(User me, String sort) throws SQLException {
        sort = MovieService.trimToNull(sort) == null ? (me == null ? "tierCount" : "match") : sort.trim();
        if (!sort.equals("match") && !sort.equals("tierCount")) {
            throw ApiException.badRequest("정렬 값이 올바르지 않아요: " + sort);
        }
        TasteEngine engine = TasteEngine.load();
        List<Map<String, Object>> list = new ArrayList<>();
        for (User u : userDAO.findAll()) {
            if (u.getTierCount() == 0 || (me != null && u.getId() == me.getId())) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("username", u.getUsername());
            item.put("displayName", u.getDisplayName());
            item.put("isDemo", u.isDemo());
            item.put("tierCount", u.getTierCount());
            item.put("match", me == null ? null : match(engine, me.getId(), u.getId()));
            list.add(item);
        }
        Function<Map<String, Object>, Integer> percent = item -> {
            Object m = item.get("match");
            if (m instanceof Map<?, ?> map && map.get("percent") instanceof Integer p) {
                return p;
            }
            return -1;
        };
        Comparator<Map<String, Object>> byCount = Comparator.comparingInt(i -> (Integer) i.get("tierCount"));
        if (sort.equals("match")) {
            list.sort(Comparator.comparing(percent).reversed().thenComparing(byCount.reversed()));
        } else {
            list.sort(byCount.reversed());
        }
        return list;
    }

    /** 다른 사람 티어표(FR-45): 필터한 티어표 + (로그인 시) 일치도와 나와 다르게 평가한 영화 5편 */
    public Map<String, Object> userBoard(User me, String username, String genre, String yearFrom, String yearTo)
            throws SQLException {
        User owner = username == null ? null : userDAO.findByUsername(username);
        if (owner == null) {
            throw ApiException.notFound("USER_NOT_FOUND", "사용자를 찾을 수 없어요");
        }
        TierBoard board = tierService.board(owner.getId(), genre, yearFrom, yearTo);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("user", board.getUser());
        body.put("tiers", board.getTiers());
        body.put("count", board.getCount());
        if (me == null || me.getId() == owner.getId()) {
            body.put("match", null);
            body.put("differences", List.of());
            return body;
        }
        TasteEngine engine = TasteEngine.load();
        body.put("match", match(engine, me.getId(), owner.getId()));
        body.put("differences", differences(engine, me.getId(), owner.getId()));
        return body;
    }

    /** 일치도: 공통 5편 이상이면 %(BR-25), 아니면 available=false와 공통 편수(BR-26) */
    static Map<String, Object> match(TasteEngine engine, int me, int other) {
        Map<String, Object> m = new LinkedHashMap<>();
        Similarity s = engine.similarity(me, other);
        if (s == null) {
            int common = (int) engine.ratingsOf(me).keySet().stream()
                .filter(engine.ratingsOf(other)::containsKey).count();
            m.put("available", false);
            m.put("percent", null);
            m.put("common", common);
        } else {
            m.put("available", true);
            m.put("percent", s.matchPercent());
            m.put("common", s.common());
        }
        return m;
    }

    /** BR-27: 같이 평가한 영화 중 보정 점수 차이가 큰 5편 */
    private List<Map<String, Object>> differences(TasteEngine engine, int me, int other) throws SQLException {
        Map<Integer, Integer> mine = engine.ratingsOf(me);
        Map<Integer, Integer> theirs = engine.ratingsOf(other);
        double myMean = engine.meanOf(me);
        double theirMean = engine.meanOf(other);
        Map<Integer, Double> gapOf = new HashMap<>();
        for (Map.Entry<Integer, Integer> e : mine.entrySet()) {
            Integer t = theirs.get(e.getKey());
            if (t != null) {
                gapOf.put(e.getKey(), Math.abs((e.getValue() - myMean) - (t - theirMean)));
            }
        }
        List<Integer> top = gapOf.entrySet().stream()
            .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
            .limit(TOP).map(Map.Entry::getKey).toList();
        List<Map<String, Object>> result = new ArrayList<>();
        for (MovieSummary s : movieDAO.findSummaries(top)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("movie", s);
            item.put("theirTier", TierScale.letterOf(theirs.get(s.getId())));
            item.put("myTier", TierScale.letterOf(mine.get(s.getId())));
            result.add(item);
        }
        return result;
    }
}
