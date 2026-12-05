//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.model.MovieFeatures;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 시연 데이터 2차(FR-50): 처음 20명 뒤에 붙는 테스트 사용자 105명과 그들의 티어를 만든다(DB는 건드리지 않는 순수 계산).
 * 취향 묶음 13개마다 좋아하는·싫어하는 장르, 작품성을 따지는 정도, 좋아하는 연대가 있고,
 * 같은 묶음 안에서도 사람마다 후한 정도·연대·한국 영화 선호·덤으로 좋아하는 장르가 다르다.
 * 영화는 TMDB 투표 수가 많을수록(유명할수록) 많이 뽑히고, 매긴 편수는 적은 사람이 많고 많은 사람이 적다.
 * 같은 영화 목록과 같은 씨앗이면 언제나 같은 결과가 나온다.
 */
public final class DemoCrowd {

    /** 이만큼 투표를 받으면 "유명한 영화"로 본다 */
    static final double FAMOUS = 3000;

    /** 매긴 시각을 흩어 놓는 기간의 끝(고정값이라 다시 돌려도 같은 시각이 나온다)과 길이 */
    static final LocalDateTime UNTIL = LocalDateTime.of(2026, 12, 5, 21, 0);
    static final int SPAN_DAYS = 90;

    /** 취향 묶음: 좋아하는·싫어하는 장르, 인원, 작품성 가중치, 좋아하는 연대 중심, 한국 영화 선호(0~1) */
    record Persona(String key, String label, Set<Integer> likes, Set<Integer> dislikes, int members,
                   double quality, int era, double koreanLove) {
    }

    /** TMDB 장르 id: 28 액션, 12 모험, 16 애니메이션, 35 코미디, 80 범죄, 99 다큐멘터리, 18 드라마, 10751 가족,
     *  14 판타지, 36 역사, 27 공포, 10402 음악, 9648 미스터리, 10749 로맨스, 878 SF, 53 스릴러, 10752 전쟁 */
    static final List<Persona> PERSONAS = List.of(
        new Persona("action", "액션·SF", Set.of(28, 878, 12), Set.of(18, 10749, 10402), 8, 0.5, 2012, 0.1),
        new Persona("drama", "드라마·로맨스", Set.of(18, 10749, 10402), Set.of(28, 27, 878), 7, 0.7, 2008, 0.3),
        new Persona("thriller", "공포·스릴러", Set.of(53, 9648, 80), Set.of(10751, 16, 10749), 8, 0.6, 2008, 0.3),
        new Persona("family", "애니·가족", Set.of(16, 10751, 14, 35), Set.of(27, 53, 80), 6, 0.5, 2010, 0.1),
        new Persona("classic", "고전·작품성", Set.of(36, 10752, 18), Set.of(), 6, 1.1, 1975, 0.2),
        new Persona("romance", "로맨스", Set.of(10749, 35, 18), Set.of(27, 10752, 878), 8, 0.5, 2010, 0.4),
        new Persona("horror", "공포", Set.of(27, 53, 9648), Set.of(10751, 10749, 16), 7, 0.4, 2012, 0.3),
        new Persona("sf", "SF·판타지", Set.of(878, 14, 12), Set.of(10749, 18), 8, 0.7, 2005, 0.1),
        new Persona("anime", "애니메이션", Set.of(16, 14, 10751), Set.of(27, 80, 10752), 7, 0.6, 2008, 0.1),
        new Persona("comedy", "코미디", Set.of(35, 10751, 10749), Set.of(27, 10752, 36), 8, 0.3, 2010, 0.3),
        new Persona("korean", "한국 영화", Set.of(80, 18, 53), Set.of(16, 10751), 11, 0.6, 2010, 1.0),
        new Persona("arthouse", "예술 영화", Set.of(18, 36, 99), Set.of(28, 35, 10751), 6, 1.4, 1990, 0.4),
        new Persona("allround", "이것저것", Set.of(), Set.of(), 15, 0.6, 2008, 0.3));

    /** 장르 id 전체(덤으로 좋아하는 장르를 고를 때 쓴다) */
    private static final int[] ALL_GENRES = {28, 12, 16, 35, 80, 18, 10751, 14, 36, 27, 10402, 9648, 10749, 878, 53,
        10752};

    /** 실제 가입자 같은 닉네임 105개(처음 20명·보고서용 계정과 겹치지 않음) */
    static final String[] NICKNAMES = {
        "민트초코", "하루한편", "팝콘각", "jiwoo", "밤샘시청", "영화는핑계", "소파감독", "겨울잠", "코코아한잔", "yoon_film",
        "주말엔극장", "엔딩크레딧", "봄날의곰", "무비로그", "seoyeon", "퇴근후영화", "자막파", "더빙파", "필름카메라", "하늘색우산",
        "카라멜팝콘", "새벽세시", "리뷰는짧게", "감자칩", "hyunwoo", "조조할인", "심야상영", "명대사수집", "토요일밤", "냥집사",
        "커피중독", "산책하는날", "별점은짜게", "mint_movie", "은하수", "구름빵", "오늘도정주행", "엄지척", "가을타는중", "포카칩",
        "chanmi", "꿈꾸는소파", "보리차", "레몬사탕", "영화한스푼", "taeyang", "블루레이", "삼색고양이", "두번본영화", "모모",
        "jun_k", "빨간목도리", "느긋한오후", "파란하늘", "스포금지", "OST무한반복", "치즈볼", "dahye", "기차여행", "책갈피",
        "운동후영화", "아이스라떼", "동네극장", "minseo", "고구마라떼", "밤바다", "nightowl", "초록잎", "별헤는밤", "모닝빵",
        "영화일기", "jaehyun", "수요일의영화", "만두", "달빛산책", "희망찬", "곰돌이", "sooa", "체리콕", "휴일엔영화",
        "단골손님", "평론가지망생", "한밤의관객", "younghee", "귤까먹기", "눈사람", "바닐라", "4DX러버", "앞자리관객", "인생영화찾기",
        "hojun", "후추", "솜사탕", "자전거출근", "goeun", "솔방울", "다람쥐", "주말농부", "피크닉", "hana_m",
        "늦잠", "오렌지", "모카", "영화관가는길", "도토리"};

    /** 사람 하나: 아이디, 닉네임, 묶음 이름, 가입 시각, 티어(movieId → 1~5), 매긴 시각 */
    public record Member(String username, String nickname, String persona, LocalDateTime joinedAt,
                         Map<Integer, Integer> scores, Map<Integer, LocalDateTime> times) {
    }

    private DemoCrowd() {
    }

    /** movies: 후보 영화 전체(투표 수·장르·연도·언어). 씨앗이 같으면 결과도 같다 */
    public static List<Member> generate(List<MovieFeatures> movies, long seed) {
        List<MovieFeatures> sorted = new ArrayList<>(movies);
        sorted.sort(Comparator.comparingInt(MovieFeatures::id));
        Random random = new Random(seed);
        List<Draft> drafts = new ArrayList<>();
        for (Persona p : PERSONAS) {
            int start = FIRST_KEYS.contains(p.key()) ? 5 : 1;
            for (int i = 0; i < p.members(); i++) {
                Taste taste = Taste.of(p, random);
                int count = tierCount(random);
                LocalDateTime joined = UNTIL.minusMinutes(random.nextInt(SPAN_DAYS * 24 * 60));
                Draft d = new Draft("demo_" + p.key() + (start + i), NICKNAMES[drafts.size()], taste, joined,
                    new LinkedHashMap<>(), new LinkedHashMap<>());
                for (MovieFeatures m : pick(sorted, taste, count, random)) {
                    d.rate(m, random);
                }
                drafts.add(d);
            }
        }
        fillFamous(sorted, drafts, random);
        return drafts.stream().map(d -> new Member(d.username(), d.nickname(), d.taste().persona().label(),
            d.joined(), d.scores(), d.times())).toList();
    }

    /** 처음 20명이 쓰는 묶음 이름. 이 묶음의 새 사람은 5번부터 번호를 붙인다 */
    private static final Set<String> FIRST_KEYS = Set.of("action", "drama", "thriller", "family", "classic");

    /** 유명한 영화(투표 FAMOUS 이상)마다 이 인원 이상이 매기게 채운다 */
    static final int MIN_FAMOUS_RATERS = 3;

    /**
     * 유명한 영화인데 매긴 사람이 MIN_FAMOUS_RATERS명보다 적으면, 아직 안 본 사람 중
     * 많이 매기는 사람·그 장르를 좋아하는 사람일수록 먼저(가중 추출) 골라 더 매기게 한다
     */
    static void fillFamous(List<MovieFeatures> movies, List<Draft> drafts, Random random) {
        for (MovieFeatures m : movies) {
            if (m.voteCount() < FAMOUS) {
                continue;
            }
            List<Draft> others = new ArrayList<>();
            int have = 0;
            for (Draft d : drafts) {
                if (d.scores().containsKey(m.id())) {
                    have++;
                } else {
                    others.add(d);
                }
            }
            Map<Draft, Double> keys = new HashMap<>();
            for (Draft d : others) {
                keys.put(d, Math.log(random.nextDouble()) / (d.taste().lean(m) * d.scores().size()));
            }
            others.sort(Comparator.comparingDouble((Draft d) -> keys.get(d)).reversed());
            for (int i = 0; have < MIN_FAMOUS_RATERS && i < others.size(); i++, have++) {
                others.get(i).rate(m, random);
            }
        }
    }

    /** 만드는 중인 한 사람 */
    private record Draft(String username, String nickname, Taste taste, LocalDateTime joined,
                         Map<Integer, Integer> scores, Map<Integer, LocalDateTime> times) {

        /** 점수를 매기고, 가입 뒤 지금까지 중 한 시각에 매긴 것으로 한다(앞쪽에 몰리게 제곱) */
        void rate(MovieFeatures m, Random random) {
            scores.put(m.id(), taste.score(m, random));
            long span = Duration.between(joined, UNTIL).toMinutes();
            double u = random.nextDouble();
            times.put(m.id(), joined.plusMinutes((long) (u * u * span)));
        }
    }

    /** 매긴 편수: 60%는 30~80편(적은 쪽에 몰림), 12%는 80~150편, 28%는 150~300편 */
    static int tierCount(Random random) {
        double r = random.nextDouble();
        double u = random.nextDouble();
        if (r < 0.60) {
            return 30 + (int) Math.round(50 * Math.pow(u, 1.4));
        }
        if (r < 0.72) {
            return 80 + (int) Math.round(70 * u);
        }
        return 150 + (int) Math.round(150 * Math.pow(u, 0.6));
    }

    /** 누구나 봤을 법한 영화 수: 투표 수 상위 이만큼은 따로 확률로 뽑는다 */
    static final int MUST_SEE = 60;

    /**
     * 본 영화 고르기. 투표 수 상위 MUST_SEE편은 순위가 높을수록 높은 확률(0.52 → 0.28)로 보고,
     * 나머지는 가중치 w로 비복원 추출한다(키 = ln(u)/w가 큰 순).
     */
    static List<MovieFeatures> pick(List<MovieFeatures> movies, Taste taste, int count, Random random) {
        List<MovieFeatures> byVotes = new ArrayList<>(movies);
        byVotes.sort(Comparator.comparingInt(MovieFeatures::voteCount).reversed().thenComparingInt(MovieFeatures::id));
        List<MovieFeatures> picked = new ArrayList<>();
        for (int rank = 0; rank < Math.min(MUST_SEE, byVotes.size()); rank++) {
            MovieFeatures m = byVotes.get(rank);
            double p = (0.52 - 0.004 * rank) * taste.lean(m);
            if (random.nextDouble() < p && picked.size() < count) {
                picked.add(m);
            }
        }
        List<MovieFeatures> rest = byVotes.subList(Math.min(MUST_SEE, byVotes.size()), byVotes.size());
        double[] keys = new double[rest.size()];
        Integer[] order = new Integer[rest.size()];
        for (int i = 0; i < rest.size(); i++) {
            keys[i] = Math.log(random.nextDouble()) / taste.weight(rest.get(i));
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> Double.compare(keys[b], keys[a]));
        for (int i = 0; i < order.length && picked.size() < count; i++) {
            picked.add(rest.get(order[i]));
        }
        return picked;
    }

    /** 한 사람의 취향: 묶음 취향 + 개인차 */
    record Taste(Persona persona, Set<Integer> likes, double bias, double quality, int era, double eraStrength,
                 boolean koreanFan) {

        static Taste of(Persona p, Random random) {
            Set<Integer> likes = new HashSet<>(p.likes());
            if (random.nextDouble() < 0.5) {
                int extra = ALL_GENRES[random.nextInt(ALL_GENRES.length)];
                if (!p.dislikes().contains(extra)) {
                    likes.add(extra);
                }
            }
            double bias = Math.max(-0.9, Math.min(0.9, random.nextGaussian() * 0.4));
            double quality = Math.max(0.1, p.quality() + random.nextGaussian() * 0.2);
            int era = p.era() + (int) Math.round(random.nextGaussian() * 8);
            double eraStrength = random.nextDouble() * 0.6;
            boolean koreanFan = random.nextDouble() < p.koreanLove();
            return new Taste(p, likes, bias, quality, era, eraStrength, koreanFan);
        }

        /**
         * 이 사람이 영화를 볼 가능성. 투표 3,000표 이상은 유명할수록 완만하게, 그 아래는 가파르게 줄어든다.
         * 한국 영화는 TMDB 투표가 국내 인기보다 훨씬 적어 투표 수를 4배로, 한국 영화를 즐겨 보는 사람은 15배로 본다
         */
        double weight(MovieFeatures m) {
            boolean ko = "ko".equals(m.language());
            double votes = m.voteCount() * (ko ? (koreanFan ? 15.0 : 4.0) : 1.0);
            double fame = votes >= FAMOUS ? 1 + 0.6 * Math.log(votes / FAMOUS) : Math.pow(votes / FAMOUS, 4.0);
            double w = fame * lean(m);
            if (m.year() != null && Math.abs(m.year() - era) <= 12) {
                w *= 1 + eraStrength * 2;
            }
            return w;
        }

        /** 장르 취향에 따른 보는 정도: 좋아하는 장르마다 ×1.25(최대 1.6), 싫어하는 장르가 있으면 ×0.6 */
        double lean(MovieFeatures m) {
            double f = 1;
            boolean disliked = false;
            for (int g : m.genreIds()) {
                if (likes.contains(g)) {
                    f *= 1.25;
                }
                disliked |= persona.dislikes().contains(g);
            }
            return Math.min(1.6, f) * (disliked ? 0.6 : 1);
        }

        /** 점수 = 2.85 + 후한 정도 + 장르 취향 + 작품성 + 연대 + 한국 영화 + 잡음, 1~5로 반올림 */
        int score(MovieFeatures m, Random random) {
            double affinity = 0;
            for (int g : m.genreIds()) {
                if (likes.contains(g)) {
                    affinity += 0.7;
                }
                if (persona.dislikes().contains(g)) {
                    affinity -= 0.9;
                }
            }
            affinity = Math.max(-1.6, Math.min(1.6, affinity));
            double q = (m.voteAverage() - 7.0) * quality;
            double e = 0;
            if (m.year() != null) {
                e = Math.abs(m.year() - era) <= 12 ? eraStrength : -eraStrength * 0.5;
            }
            double k = koreanFan && "ko".equals(m.language()) ? 0.4 : 0;
            double raw = 2.85 + bias + affinity + q + e + k + random.nextGaussian() * 0.6;
            return (int) Math.max(1, Math.min(5, Math.round(raw)));
        }
    }
}
