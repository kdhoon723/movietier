//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 취향 계산식(업무 규칙 BR-10~16, BR-25). DB를 모르는 순수 계산이라 JUnit으로 손계산과 비교해 검증한다.
 *
 * 1. 사용자 평균  μ(u) = u가 매긴 모든 점수의 평균
 * 2. 보정 점수    d(u,i) = r(u,i) − μ(u)
 * 3. 유사도       sim(u,v) = Σ d(u,i)·d(v,i) / (√Σ d(u,i)² · √Σ d(v,i)²),  i = 둘 다 평가한 영화(5편 이상일 때만)
 * 4. 축소         sim′ = sim × min(공통 편수, 20) / 20
 * 5. 예상 점수    p(u,i) = μ(u) + (Σ sim′·d(v,i) / Σ sim′) × n / (n + 3)
 *                v = i를 평가했고 sim′ > 0.1인 사용자 중 상위 20명, n = 그 이웃 수(2명 이상일 때만)
 *                n/(n+3)은 이웃이 적을수록 예상을 내 평균 쪽으로 당기는 계수(n=2 → 0.4, n=7 → 0.7, n=20 → 0.87)
 * 6. 일치도(%)    round((sim + 1) / 2 × 100)
 */
public final class TasteMath {

    /** 유사도를 계산하는 최소 공통 평가 편수(BR-13) */
    public static final int MIN_COMMON = 5;
    /** 이 편수 이상 같이 평가해야 유사도를 깎지 않는다(BR-14) */
    public static final int FULL_TRUST_COMMON = 20;
    /** 이웃이 되는 최소 축소 유사도(BR-15) */
    public static final double MIN_NEIGHBOR_SIM = 0.1;
    /** 영화 하나에 쓰는 최대 이웃 수(BR-15) */
    public static final int MAX_NEIGHBORS = 20;
    /** 예상 티어를 내는 최소 이웃 수(BR-17) */
    public static final int MIN_NEIGHBORS = 2;
    /** 이웃 수 보정 상수 k: 계수 n/(n+k)(BR-16) */
    public static final int NEIGHBOR_DAMPING = 3;

    private TasteMath() {
    }

    /** 두 사용자 비교 결과. sim은 축소 전 값, common은 같이 평가한 편수 */
    public record Similarity(double sim, int common) {
        /** 축소 유사도 sim′ */
        public double shrunk() {
            return shrink(sim, common);
        }

        public int matchPercent() {
            return TasteMath.matchPercent(sim);
        }
    }

    /** 예상에 쓰는 이웃 한 명: 가중치(sim′)와 그 사람의 보정 점수 d(v,i) */
    public record Neighbor(int userId, double weight, double deviation) {
    }

    /** 점수들의 평균. 비어 있으면 0 */
    public static double mean(Map<Integer, Integer> ratings) {
        if (ratings.isEmpty()) {
            return 0;
        }
        double sum = 0;
        for (int score : ratings.values()) {
            sum += score;
        }
        return sum / ratings.size();
    }

    /**
     * 보정 점수 코사인 유사도. 공통 평가가 MIN_COMMON편 미만이면 null(비교 불가).
     * 분모가 0이면(공통 영화에 한쪽이 모두 자기 평균과 같은 점수) 0.
     */
    public static Similarity similarity(Map<Integer, Integer> a, double meanA,
                                        Map<Integer, Integer> b, double meanB) {
        Map<Integer, Integer> small = a.size() <= b.size() ? a : b;
        Map<Integer, Integer> large = small == a ? b : a;
        double dot = 0;
        double normA = 0;
        double normB = 0;
        int common = 0;
        for (Map.Entry<Integer, Integer> e : small.entrySet()) {
            Integer other = large.get(e.getKey());
            if (other == null) {
                continue;
            }
            double da = (small == a ? e.getValue() : other) - meanA;
            double db = (small == a ? other : e.getValue()) - meanB;
            dot += da * db;
            normA += da * da;
            normB += db * db;
            common++;
        }
        if (common < MIN_COMMON) {
            return null;
        }
        if (normA == 0 || normB == 0) {
            return new Similarity(0, common);
        }
        return new Similarity(dot / (Math.sqrt(normA) * Math.sqrt(normB)), common);
    }

    /** 이웃 수 보정 계수 n/(n+3) */
    public static double shrinkFactor(int neighborCount) {
        return (double) neighborCount / (neighborCount + NEIGHBOR_DAMPING);
    }

    /** sim′ = sim × min(common, 20) / 20 */
    public static double shrink(double sim, int common) {
        return sim * Math.min(common, FULL_TRUST_COMMON) / FULL_TRUST_COMMON;
    }

    /** 일치도(%) = round((sim + 1) / 2 × 100) */
    public static int matchPercent(double sim) {
        return (int) Math.round((sim + 1) / 2 * 100);
    }

    /**
     * 후보 이웃 중 sim′ > 0.1인 사람을 sim′ 내림차순으로 최대 20명 고른다(BR-15).
     */
    public static List<Neighbor> selectNeighbors(List<Neighbor> candidates) {
        return candidates.stream()
            .filter(n -> n.weight() > MIN_NEIGHBOR_SIM)
            .sorted(Comparator.comparingDouble(Neighbor::weight).reversed()
                .thenComparingInt(Neighbor::userId))
            .limit(MAX_NEIGHBORS)
            .toList();
    }

    /**
     * 예상 점수 p = μ(u) + (Σ sim′·d / Σ sim′) × n/(n+3). 이웃이 2명 미만이면 null.
     * 이웃 두세 명의 의견만으로 S가 나오지 않도록, 이웃이 적을수록 내 평균 쪽으로 당긴다.
     * 결과는 1~5로 자른다(BR-16).
     */
    public static Double predict(double myMean, List<Neighbor> neighbors) {
        if (neighbors.size() < MIN_NEIGHBORS) {
            return null;
        }
        double num = 0;
        double den = 0;
        for (Neighbor n : neighbors) {
            num += n.weight() * n.deviation();
            den += n.weight();
        }
        int n = neighbors.size();
        double p = myMean + (num / den) * shrinkFactor(n);
        return Math.max(1, Math.min(5, p));
    }
}
