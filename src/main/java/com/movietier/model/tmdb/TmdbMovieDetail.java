//20241476-김도훈-(2026-12-05)
package com.movietier.model.tmdb;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * movie/{id}?append_to_response=credits,watch/providers 응답.
 * 목록 응답과 같은 필드(TmdbMovie)에 상세 필드와 함께 받은 credits, watch/providers가 더해진다.
 */
public class TmdbMovieDetail extends TmdbMovie {
    private Integer runtime;

    @SerializedName("imdb_id")
    private String imdbId;

    /** 상세 응답의 장르는 id 목록이 아니라 {id, name} 객체 목록이다 */
    private List<TmdbGenre> genres;

    private TmdbCredits credits;

    /** JSON 키에 '/'가 들어 있어 이름을 직접 지정한다 */
    @SerializedName("watch/providers")
    private TmdbWatchProviders watchProviders;

    public Integer getRuntime() {
        return runtime;
    }

    public String getImdbId() {
        return imdbId;
    }

    public List<TmdbGenre> getGenres() {
        return genres == null ? List.of() : genres;
    }

    public TmdbCredits getCredits() {
        return credits;
    }

    public TmdbWatchProviders getWatchProviders() {
        return watchProviders;
    }
}
