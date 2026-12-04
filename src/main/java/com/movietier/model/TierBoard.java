//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 한 사용자의 티어표 응답: S~D 행별 영화 목록.
 * 각 영화의 myTier 칸에는 티어표 주인의 티어가 들어 있다
 */
public class TierBoard {
    private final User user;
    private final Map<String, List<MovieSummary>> tiers = new LinkedHashMap<>();
    private final int count;

    public TierBoard(User user, List<MovieSummary> movies) {
        this.user = user;
        for (String letter : new String[] {"S", "A", "B", "C", "D"}) {
            tiers.put(letter, movies.stream().filter(m -> letter.equals(m.getMyTier())).toList());
        }
        this.count = movies.size();
    }

    public User getUser() {
        return user;
    }

    public Map<String, List<MovieSummary>> getTiers() {
        return tiers;
    }

    public int getCount() {
        return count;
    }
}
