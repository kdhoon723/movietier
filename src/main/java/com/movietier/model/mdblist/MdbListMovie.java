//20241476-김도훈-(2026-12-05)
package com.movietier.model.mdblist;

import java.util.List;

/**
 * MDBList GET /tmdb/movie/{tmdbId} 응답 중 쓰는 부분.
 * ratings의 source: imdb(10점), tomatoes(로튼토마토 평론가 %), popcorn(로튼토마토 관객 %) 등
 */
public class MdbListMovie {
    private String title;
    private Integer year;
    private Ids ids;
    private List<Rating> ratings;

    public String getTitle() {
        return title;
    }

    public Integer getYear() {
        return year;
    }

    public Ids getIds() {
        return ids;
    }

    public List<Rating> getRatings() {
        return ratings == null ? List.of() : ratings;
    }

    /** source 이름으로 평점 하나 찾기. 없으면 null */
    public Rating rating(String source) {
        return getRatings().stream().filter(r -> source.equals(r.getSource())).findFirst().orElse(null);
    }

    public static class Ids {
        private String imdb;
        private Integer tmdb;

        public String getImdb() {
            return imdb;
        }

        public Integer getTmdb() {
            return tmdb;
        }
    }

    public static class Rating {
        private String source;
        private Double value;
        private Double score;
        private Long votes;

        public String getSource() {
            return source;
        }

        public Double getValue() {
            return value;
        }

        public Double getScore() {
            return score;
        }

        public Long getVotes() {
            return votes;
        }
    }
}
