//20241476-김도훈-(2026-12-05)
package com.movietier.model;

/**
 * 나의 예상 티어(BR-16~18).
 * available=false면 reason에 이유: LOGIN_REQUIRED, NOT_ENOUGH_TIERS(내 평가 10편 미만), NOT_ENOUGH_NEIGHBORS(이웃 2명 미만)
 */
public record Prediction(boolean available, Double score, String tier, int neighborCount, String reason,
                         Integer myTierCount) {

    public static Prediction unavailable(String reason, Integer myTierCount) {
        return new Prediction(false, null, null, 0, reason, myTierCount);
    }
}
