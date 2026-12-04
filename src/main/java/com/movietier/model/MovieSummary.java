//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 목록·카드에 쓰는 영화 요약 */
public class MovieSummary {
    private int id;
    private String title;
    private String originalTitle;
    private Integer year;
    private LocalDate releaseDate;
    private String posterPath;
    private String originalLanguage;
    private List<String> genres = new ArrayList<>();
    private Double avgScore;
    private String avgTier;
    private int tierCount;
    private String myTier;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public void setOriginalTitle(String originalTitle) {
        this.originalTitle = originalTitle;
    }

    public Integer getYear() {
        return year;
    }

    public void setYear(Integer year) {
        this.year = year;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        this.releaseDate = releaseDate;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public void setPosterPath(String posterPath) {
        this.posterPath = posterPath;
    }

    public String getOriginalLanguage() {
        return originalLanguage;
    }

    public void setOriginalLanguage(String originalLanguage) {
        this.originalLanguage = originalLanguage;
    }

    public List<String> getGenres() {
        return genres;
    }

    public void setGenres(List<String> genres) {
        this.genres = genres;
    }

    public Double getAvgScore() {
        return avgScore;
    }

    public void setAvgScore(Double avgScore) {
        this.avgScore = avgScore;
    }

    public String getAvgTier() {
        return avgTier;
    }

    public void setAvgTier(String avgTier) {
        this.avgTier = avgTier;
    }

    public int getTierCount() {
        return tierCount;
    }

    public void setTierCount(int tierCount) {
        this.tierCount = tierCount;
    }

    public String getMyTier() {
        return myTier;
    }

    public void setMyTier(String myTier) {
        this.myTier = myTier;
    }
}
