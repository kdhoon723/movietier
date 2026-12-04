//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import com.movietier.util.TierScale;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 영화 하나의 우리 사이트 티어 통계(BR-05, BR-06).
 * 티어 수가 3개 미만이면 평균 티어는 null(화면에서 "평가 부족")
 */
public class TierStats {

    public static final int MIN_COUNT_FOR_AVERAGE = 3;

    private Double avgScore;
    private String avgTier;
    private int tierCount;
    private final Map<String, Integer> distribution = new LinkedHashMap<>();

    /** counts[score] = 그 점수를 받은 횟수(1~5) */
    public static TierStats of(int[] counts) {
        TierStats stats = new TierStats();
        int total = 0;
        int sum = 0;
        for (int score = 5; score >= 1; score--) {
            stats.distribution.put(TierScale.letterOf(score), counts[score]);
            total += counts[score];
            sum += counts[score] * score;
        }
        stats.tierCount = total;
        if (total >= MIN_COUNT_FOR_AVERAGE) {
            double avg = (double) sum / total;
            stats.avgScore = TierScale.round1(avg);
            stats.avgTier = TierScale.tierOfAverage(avg);
        }
        return stats;
    }

    public Double getAvgScore() {
        return avgScore;
    }

    public String getAvgTier() {
        return avgTier;
    }

    public int getTierCount() {
        return tierCount;
    }

    public Map<String, Integer> getDistribution() {
        return distribution;
    }
}
