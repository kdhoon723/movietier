//20241476-김도훈-(2026-12-05)
package com.movietier.model.tmdb;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** search/person 결과의 인물 한 명 */
public class TmdbPerson {
    private int id;
    private String name;

    @SerializedName("known_for_department")
    private String knownForDepartment;

    private double popularity;

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getKnownForDepartment() {
        return knownForDepartment;
    }

    public double getPopularity() {
        return popularity;
    }

    /** search/person 응답 { "results": [...] } */
    public static class Page {
        private List<TmdbPerson> results;

        public List<TmdbPerson> getResults() {
            return results == null ? List.of() : results;
        }
    }

    /** person/{id}?append_to_response=movie_credits 응답 */
    public static class Detail {
        private int id;
        private String name;

        @SerializedName("movie_credits")
        private MovieCredits movieCredits;

        public int getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public MovieCredits getMovieCredits() {
            return movieCredits;
        }
    }

    /** 인물이 출연(cast)하거나 만든(crew) 영화 */
    public static class MovieCredits {
        private List<TmdbMovie> cast;
        private List<CrewMovie> crew;

        public List<TmdbMovie> getCast() {
            return cast == null ? List.of() : cast;
        }

        public List<CrewMovie> getCrew() {
            return crew == null ? List.of() : crew;
        }
    }

    /** 제작진으로 참여한 영화(job으로 감독 여부 구분) */
    public static class CrewMovie extends TmdbMovie {
        private String job;

        public String getJob() {
            return job;
        }
    }
}
