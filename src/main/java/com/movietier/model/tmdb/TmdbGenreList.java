//20241476-김도훈-(2026-12-05)
package com.movietier.model.tmdb;

import java.util.List;

/** genre/movie/list 응답 { "genres": [...] } */
public class TmdbGenreList {
    private List<TmdbGenre> genres;

    public List<TmdbGenre> getGenres() {
        return genres == null ? List.of() : genres;
    }
}
