//20241476-김도훈-(2026-12-05)
package com.movietier.model.tmdb;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** 목록 응답의 영화 한 편. JSON 이름(snake_case)을 @SerializedName으로 Java 필드에 맞춘다 */
public class TmdbMovie {
    private int id;
    private String title;

    @SerializedName("original_title")
    private String originalTitle;

    @SerializedName("original_language")
    private String originalLanguage;

    /** "2019-05-30" 형식, 개봉일이 없으면 빈 문자열 */
    @SerializedName("release_date")
    private String releaseDate;

    private String overview;

    @SerializedName("poster_path")
    private String posterPath;

    @SerializedName("backdrop_path")
    private String backdropPath;

    private double popularity;

    @SerializedName("vote_average")
    private double voteAverage;

    @SerializedName("vote_count")
    private int voteCount;

    private boolean adult;

    @SerializedName("genre_ids")
    private List<Integer> genreIds;

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public String getOriginalLanguage() {
        return originalLanguage;
    }

    public String getReleaseDate() {
        return releaseDate;
    }

    public String getOverview() {
        return overview;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public String getBackdropPath() {
        return backdropPath;
    }

    public double getPopularity() {
        return popularity;
    }

    public double getVoteAverage() {
        return voteAverage;
    }

    public int getVoteCount() {
        return voteCount;
    }

    public boolean isAdult() {
        return adult;
    }

    public List<Integer> getGenreIds() {
        return genreIds == null ? List.of() : genreIds;
    }
}
