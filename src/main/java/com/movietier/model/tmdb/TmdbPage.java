//20241476-김도훈-(2026-12-05)
package com.movietier.model.tmdb;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** discover/movie, movie/top_rated, trending/movie/week 처럼 페이지로 나뉜 목록 응답 */
public class TmdbPage {
    private int page;

    @SerializedName("total_pages")
    private int totalPages;

    @SerializedName("total_results")
    private int totalResults;

    private List<TmdbMovie> results;

    public int getPage() {
        return page;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public int getTotalResults() {
        return totalResults;
    }

    public List<TmdbMovie> getResults() {
        return results == null ? List.of() : results;
    }
}
