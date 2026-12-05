//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.MovieDAO;
import com.movietier.dao.TierDAO;
import com.movietier.dao.UserDAO;
import com.movietier.model.MovieFeatures;
import com.movietier.model.User;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import org.mindrot.jbcrypt.BCrypt;

/**
 * 시연 데이터(FR-50).
 * 1차: 취향 그룹 5개 × 4명 = 테스트 사용자 20명. 이미 있으면 건드리지 않는다(영화가 늘어도 처음 만든 티어 그대로).
 * 2차: DemoCrowd의 취향 묶음 13개, 105명. 매번 같은 씨앗으로 다시 계산해 사용자별로 티어를 지우고 다시 넣는다.
 * 모든 사용자는 is_demo = true이고 로그인할 수 없다(비밀번호는 아무도 모르는 임의 값의 해시).
 * 고정 난수 시드를 써서 다시 실행해도 같은 결과가 나오고, 중복이 생기지 않는다.
 */
public class DemoDataService {

    private static final long SEED = 20241476L;
    private static final long CROWD_SEED = 20261205L;

    /**
     * 공통 영화: 투표 수 상위 전체 45편 + 한국 영화 15편 = 60편.
     * 새 사용자의 온보딩 첫 묶음(MovieTier에서 많이 매긴 영화 순)이 이 영화들이 되므로,
     * 테스트 사용자 모두가 이 중 대부분을 보게 해서 새 사용자가 10편만 매겨도 같이 본 영화가 충분하게 한다.
     */
    static final int CORE_GLOBAL = 45;
    static final int CORE_KOREAN = 15;
    /** 공통 영화를 볼 확률: 기본 0.8, 좋아하는 장르 하나마다 +0.06(최대 0.97) */
    static final double CORE_WATCH_BASE = 0.8;

    /** 취향 그룹: 좋아하는 장르, 싫어하는 장르, 고전 선호 여부 */
    record Group(String key, String label, Set<Integer> likes, Set<Integer> dislikes, boolean classic,
                 String[] nicknames) {
    }

    /** TMDB 장르 id: 28 액션, 12 모험, 16 애니메이션, 35 코미디, 80 범죄, 18 드라마, 10751 가족, 14 판타지,
     *  36 역사, 27 공포, 10402 음악, 9648 미스터리, 10749 로맨스, 878 SF, 53 스릴러, 10752 전쟁 */
    static final List<Group> GROUPS = List.of(
        new Group("action", "액션·SF", Set.of(28, 878, 12), Set.of(18, 10749, 10402), false,
            new String[] {"액션중독", "우주덕후", "폭발이좋아", "마블정주행"}),
        new Group("drama", "드라마·로맨스", Set.of(18, 10749, 10402), Set.of(28, 27, 878), false,
            new String[] {"잔잔한밤", "로맨스장인", "눈물버튼", "감성충전"}),
        new Group("thriller", "공포·스릴러", Set.of(27, 53, 9648, 80), Set.of(10751, 16, 10749), false,
            new String[] {"새벽공포", "반전수집가", "스릴러광", "범죄극매니아"}),
        new Group("family", "애니·가족", Set.of(16, 10751, 14, 35), Set.of(27, 53, 80), false,
            new String[] {"애니보는곰", "주말가족극장", "디즈니키즈", "코미디한스푼"}),
        new Group("classic", "고전·작품성", Set.of(36, 10752, 18), Set.of(), true,
            new String[] {"흑백필름", "시네필노트", "고전산책", "명작탐험가"}));

    private final UserDAO userDAO = new UserDAO();
    private final TierDAO tierDAO = new TierDAO();
    private final MovieDAO movieDAO = new MovieDAO();

    /** 생성 결과 한 명 */
    public record SeededUser(int id, String username, String displayName, String group, int tierCount,
                             double mean) {
    }

    /** 1차 20명(없을 때만) + 2차 105명을 만든다 */
    public List<SeededUser> seed() throws SQLException {
        List<SeededUser> result = new ArrayList<>(seedFirst());
        result.addAll(seedCrowd());
        return result;
    }

    /** 2차 테스트 사용자: 개봉한 영화 전체를 후보로 DemoCrowd가 만든 티어를 사용자별로 다시 넣는다 */
    public List<SeededUser> seedCrowd() throws SQLException {
        List<SeededUser> result = new ArrayList<>();
        for (DemoCrowd.Member m : DemoCrowd.generate(movieDAO.findFeaturesByVotes(Integer.MAX_VALUE, false),
                CROWD_SEED)) {
            int userId = ensureUser(m.username(), m.nickname());
            userDAO.updateCreatedAt(userId, m.joinedAt());
            tierDAO.replaceAll(userId, m.scores(), m.times());
            result.add(new SeededUser(userId, m.username(), m.nickname(), m.persona(), m.scores().size(),
                TasteMath.mean(m.scores())));
        }
        return result;
    }

    /** 1차 테스트 사용자 20명. 이미 있는 사람은 그대로 두고 목록에만 넣는다 */
    public List<SeededUser> seedFirst() throws SQLException {
        // 평가 후보: 널리 본 영화 320편 + 한국 영화 80편. 그중 앞쪽 45편 + 한국 15편이 공통 영화
        List<MovieFeatures> global = movieDAO.findFeaturesByVotes(320, false);
        List<MovieFeatures> korean = movieDAO.findFeaturesByVotes(80, true);
        Map<Integer, MovieFeatures> core = new LinkedHashMap<>();
        global.stream().limit(CORE_GLOBAL).forEach(f -> core.put(f.id(), f));
        korean.stream().limit(CORE_KOREAN).forEach(f -> core.putIfAbsent(f.id(), f));
        Map<Integer, MovieFeatures> pool = new LinkedHashMap<>();
        global.forEach(f -> pool.put(f.id(), f));
        korean.forEach(f -> pool.putIfAbsent(f.id(), f));
        core.keySet().forEach(pool::remove);
        List<MovieFeatures> coreMovies = new ArrayList<>(core.values());
        List<MovieFeatures> movies = new ArrayList<>(pool.values());

        List<SeededUser> result = new ArrayList<>();
        Random random = new Random(SEED);
        for (Group group : GROUPS) {
            for (int i = 0; i < group.nicknames().length; i++) {
                String username = "demo_" + group.key() + (i + 1);
                String nickname = group.nicknames()[i];
                // 사람마다 기준이 다르다: 후하게(+) 또는 박하게(−) 주는 정도
                double bias = (random.nextDouble() - 0.5) * 1.2;
                boolean koreanFan = i % 2 == 1;
                int count = 80 + random.nextInt(121);

                Map<Integer, Integer> scores = new LinkedHashMap<>();
                List<MovieFeatures> watched = pickCore(coreMovies, group, random);
                watched.addAll(pickWatched(movies, group, Math.max(0, count - watched.size()), random));
                for (MovieFeatures m : watched) {
                    scores.put(m.id(), score(m, group, bias, koreanFan, random));
                }
                User existing = userDAO.findByUsername(username);
                if (existing != null && existing.getTierCount() > 0) {
                    result.add(new SeededUser(existing.getId(), username, existing.getDisplayName(), group.label(),
                        existing.getTierCount(), Double.NaN));
                    continue;
                }
                int userId = ensureUser(username, nickname);
                tierDAO.replaceAll(userId, scores);
                result.add(new SeededUser(userId, username, nickname, group.label(), scores.size(),
                    TasteMath.mean(scores)));
            }
        }
        return result;
    }

    /** 공통 영화 중 본 영화: 영화마다 CORE_WATCH_BASE + 좋아하는 장르 수 × 0.06의 확률로 본다 */
    static List<MovieFeatures> pickCore(List<MovieFeatures> core, Group group, Random random) {
        List<MovieFeatures> watched = new ArrayList<>();
        for (MovieFeatures m : core) {
            long liked = m.genreIds().stream().filter(group.likes()::contains).count();
            double p = Math.min(0.97, CORE_WATCH_BASE + 0.06 * liked);
            if (random.nextDouble() < p) {
                watched.add(m);
            }
        }
        return watched;
    }

    /** 좋아하는 장르일수록 더 많이 본다: 가중치 w로 비복원 추출(키 = u^(1/w)이 큰 순) */
    private static List<MovieFeatures> pickWatched(List<MovieFeatures> movies, Group group, int count,
                                                   Random random) {
        Map<MovieFeatures, Double> keys = new HashMap<>();
        for (MovieFeatures m : movies) {
            double w = 1.0;
            for (int g : m.genreIds()) {
                if (group.likes().contains(g)) {
                    w += 1.5;
                }
            }
            if (group.classic() && m.year() != null && m.year() < 2000) {
                w += 2.0;
            }
            keys.put(m, Math.pow(random.nextDouble(), 1.0 / w));
        }
        List<MovieFeatures> sorted = new ArrayList<>(movies);
        sorted.sort(Comparator.comparingDouble((MovieFeatures m) -> keys.get(m)).reversed()
            .thenComparingInt(MovieFeatures::id));
        return sorted.subList(0, Math.min(count, sorted.size()));
    }

    /** 점수 = 3 + 개인 기준 + 장르 취향 + 작품성 + (고전·한국 영화 선호) + 잡음, 1~5로 반올림 */
    static int score(MovieFeatures m, Group group, double bias, boolean koreanFan, Random random) {
        double affinity = 0;
        for (int g : m.genreIds()) {
            if (group.likes().contains(g)) {
                affinity += 0.9;
            }
            if (group.dislikes().contains(g)) {
                affinity -= 1.0;
            }
        }
        affinity = Math.max(-1.8, Math.min(1.8, affinity));
        double qualityWeight = group.classic() ? 1.2 : 0.6;
        double quality = (m.voteAverage() - 7.2) * qualityWeight;
        double era = 0;
        if (group.classic() && m.year() != null) {
            era = m.year() < 2000 ? 0.8 : (m.year() >= 2015 ? -0.6 : 0);
        }
        double korean = koreanFan && "ko".equals(m.language()) ? 0.5 : 0;
        double raw = 3 + bias + affinity + quality + era + korean + random.nextGaussian() * 0.55;
        return (int) Math.max(1, Math.min(5, Math.round(raw)));
    }

    private int ensureUser(String username, String nickname) throws SQLException {
        User existing = userDAO.findByUsername(username);
        if (existing != null) {
            userDAO.updateDisplayName(existing.getId(), nickname);
            return existing.getId();
        }
        String unusable = BCrypt.hashpw(UUID.randomUUID().toString(), BCrypt.gensalt());
        return userDAO.insert(username, unusable, nickname, true);
    }

    /** 같은 그룹 안 / 다른 그룹 사이의 평균 일치도(%)와 쌍 수 */
    public Map<String, double[]> groupMatchReport(List<SeededUser> users) throws SQLException {
        TasteEngine engine = TasteEngine.load();
        double withinSum = 0;
        double betweenSum = 0;
        int within = 0;
        int between = 0;
        int skipped = 0;
        for (int a = 0; a < users.size(); a++) {
            for (int b = a + 1; b < users.size(); b++) {
                var s = engine.similarity(users.get(a).id(), users.get(b).id());
                if (s == null) {
                    skipped++;
                    continue;
                }
                if (users.get(a).group().equals(users.get(b).group())) {
                    withinSum += s.matchPercent();
                    within++;
                } else {
                    betweenSum += s.matchPercent();
                    between++;
                }
            }
        }
        Map<String, double[]> report = new LinkedHashMap<>();
        report.put("within", new double[] {within == 0 ? 0 : withinSum / within, within});
        report.put("between", new double[] {between == 0 ? 0 : betweenSum / between, between});
        report.put("skipped", new double[] {skipped, skipped});
        return report;
    }

    static Set<String> groupLabels() {
        Set<String> labels = new LinkedHashSet<>();
        GROUPS.forEach(g -> labels.add(g.label()));
        return labels;
    }
}
