//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 영화 상세 화면 응답(FR-15) */
public class MovieDetail {
    private int id;
    private String title;
    private String originalTitle;
    private String originalLanguage;
    private LocalDate releaseDate;
    private Integer year;
    private Integer runtime;
    private String overview;
    private String posterPath;
    private String backdropPath;
    private String imdbId;
    private double tmdbVoteAverage;
    private int tmdbVoteCount;
    private List<Genre> genres = new ArrayList<>();
    private List<PersonRef> directors = new ArrayList<>();
    private List<PersonRef> cast = new ArrayList<>();
    private TierStats stats;
    private String myTier;
    private Prediction prediction;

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

    public String getOriginalLanguage() {
        return originalLanguage;
    }

    public void setOriginalLanguage(String originalLanguage) {
        this.originalLanguage = originalLanguage;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        this.releaseDate = releaseDate;
    }

    public Integer getYear() {
        return year;
    }

    public void setYear(Integer year) {
        this.year = year;
    }

    public Integer getRuntime() {
        return runtime;
    }

    public void setRuntime(Integer runtime) {
        this.runtime = runtime;
    }

    public String getOverview() {
        return overview;
    }

    public void setOverview(String overview) {
        this.overview = overview;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public void setPosterPath(String posterPath) {
        this.posterPath = posterPath;
    }

    public String getBackdropPath() {
        return backdropPath;
    }

    public void setBackdropPath(String backdropPath) {
        this.backdropPath = backdropPath;
    }

    public String getImdbId() {
        return imdbId;
    }

    public void setImdbId(String imdbId) {
        this.imdbId = imdbId;
    }

    public double getTmdbVoteAverage() {
        return tmdbVoteAverage;
    }

    public void setTmdbVoteAverage(double tmdbVoteAverage) {
        this.tmdbVoteAverage = tmdbVoteAverage;
    }

    public int getTmdbVoteCount() {
        return tmdbVoteCount;
    }

    public void setTmdbVoteCount(int tmdbVoteCount) {
        this.tmdbVoteCount = tmdbVoteCount;
    }

    public List<Genre> getGenres() {
        return genres;
    }

    public void setGenres(List<Genre> genres) {
        this.genres = genres;
    }

    public List<PersonRef> getDirectors() {
        return directors;
    }

    public void setDirectors(List<PersonRef> directors) {
        this.directors = directors;
    }

    public List<PersonRef> getCast() {
        return cast;
    }

    public void setCast(List<PersonRef> cast) {
        this.cast = cast;
    }

    public TierStats getStats() {
        return stats;
    }

    public void setStats(TierStats stats) {
        this.stats = stats;
    }

    public String getMyTier() {
        return myTier;
    }

    public void setMyTier(String myTier) {
        this.myTier = myTier;
    }

    public Prediction getPrediction() {
        return prediction;
    }

    public void setPrediction(Prediction prediction) {
        this.prediction = prediction;
    }
}
