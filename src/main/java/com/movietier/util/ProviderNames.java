//20241476-김도훈-(2026-12-05)
package com.movietier.util;

import java.util.Map;

/**
 * OTT 제공처 화면 표시용 매핑. DB에는 TMDB 원본(id, 영어 이름)을 그대로 두고 화면에 보일 때만 바꾼다.
 * - 같은 서비스의 요금제 구분(넷플릭스 광고형 1796)은 넷플릭스(8) 하나로 합친다
 * - 국내 서비스는 한국어 이름으로 보여준다
 */
public final class ProviderNames {

    /** 합칠 제공처 → 대표 제공처 */
    private static final Map<Integer, Integer> CANONICAL = Map.of(1796, 8);

    private static final Map<Integer, String> KOREAN = Map.of(
        8, "넷플릭스",
        97, "왓챠",
        356, "웨이브",
        1883, "티빙",
        337, "디즈니+",
        119, "아마존 프라임 비디오",
        350, "Apple TV+");

    private ProviderNames() {
    }

    /** 화면에서 쓰는 대표 id */
    public static int canonicalId(int providerId) {
        return CANONICAL.getOrDefault(providerId, providerId);
    }

    /** 대표 id로 찾을 때 실제 DB에서 함께 찾아야 하는 id들 */
    public static java.util.List<Integer> expand(int canonicalId) {
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        ids.add(canonicalId);
        CANONICAL.forEach((from, to) -> {
            if (to == canonicalId) {
                ids.add(from);
            }
        });
        return ids;
    }

    /** 표시 이름. 모르는 제공처는 TMDB 이름 그대로(쿠팡플레이는 이름으로 판별) */
    public static String displayName(int canonicalId, String tmdbName) {
        String name = KOREAN.get(canonicalId);
        if (name != null) {
            return name;
        }
        if (tmdbName != null && tmdbName.toLowerCase().contains("coupang")) {
            return "쿠팡플레이";
        }
        return tmdbName;
    }
}
