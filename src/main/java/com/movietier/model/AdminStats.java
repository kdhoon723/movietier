//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import java.util.ArrayList;
import java.util.List;

/** 관리자 화면 통계(FR-34) */
public class AdminStats {
    private int movieCount;
    private int koreanMovieCount;
    private int searchMovieCount;
    private int detailedMovieCount;
    private int userCount;
    private int demoUserCount;
    private int tierCount;
    private int realUserTierCount;
    private int providerCachedCount;
    private int movieWithOttCount;
    private List<NameCount> tierDistribution = new ArrayList<>();
    private List<NameCount> genreCounts = new ArrayList<>();
    private List<NameCount> ratingCache = new ArrayList<>();

    public int getMovieCount() {
        return movieCount;
    }

    public void setMovieCount(int movieCount) {
        this.movieCount = movieCount;
    }

    public int getKoreanMovieCount() {
        return koreanMovieCount;
    }

    public void setKoreanMovieCount(int koreanMovieCount) {
        this.koreanMovieCount = koreanMovieCount;
    }

    public int getSearchMovieCount() {
        return searchMovieCount;
    }

    public void setSearchMovieCount(int searchMovieCount) {
        this.searchMovieCount = searchMovieCount;
    }

    public int getDetailedMovieCount() {
        return detailedMovieCount;
    }

    public void setDetailedMovieCount(int detailedMovieCount) {
        this.detailedMovieCount = detailedMovieCount;
    }

    public int getUserCount() {
        return userCount;
    }

    public void setUserCount(int userCount) {
        this.userCount = userCount;
    }

    public int getDemoUserCount() {
        return demoUserCount;
    }

    public void setDemoUserCount(int demoUserCount) {
        this.demoUserCount = demoUserCount;
    }

    public int getTierCount() {
        return tierCount;
    }

    public void setTierCount(int tierCount) {
        this.tierCount = tierCount;
    }

    public int getRealUserTierCount() {
        return realUserTierCount;
    }

    public void setRealUserTierCount(int realUserTierCount) {
        this.realUserTierCount = realUserTierCount;
    }

    public int getProviderCachedCount() {
        return providerCachedCount;
    }

    public void setProviderCachedCount(int providerCachedCount) {
        this.providerCachedCount = providerCachedCount;
    }

    public int getMovieWithOttCount() {
        return movieWithOttCount;
    }

    public void setMovieWithOttCount(int movieWithOttCount) {
        this.movieWithOttCount = movieWithOttCount;
    }

    public List<NameCount> getTierDistribution() {
        return tierDistribution;
    }

    public List<NameCount> getGenreCounts() {
        return genreCounts;
    }

    public List<NameCount> getRatingCache() {
        return ratingCache;
    }

    /** 티어 분포 막대 길이 계산용: 가장 많은 티어의 개수 */
    public int getTierMax() {
        return tierDistribution.stream().mapToInt(NameCount::getCount).max().orElse(1);
    }
}
