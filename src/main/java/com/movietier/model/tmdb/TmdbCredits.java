//20241476-김도훈-(2026-12-05)
package com.movietier.model.tmdb;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** credits: 출연(cast)과 제작진(crew) */
public class TmdbCredits {
    private List<Cast> cast;
    private List<Crew> crew;

    public List<Cast> getCast() {
        return cast == null ? List.of() : cast;
    }

    public List<Crew> getCrew() {
        return crew == null ? List.of() : crew;
    }

    /** 출연자. order가 작을수록 주연 */
    public static class Cast {
        private int id;
        private String name;

        @SerializedName("profile_path")
        private String profilePath;

        private String character;
        private int order;

        public int getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public String getProfilePath() {
            return profilePath;
        }

        public String getCharacter() {
            return character;
        }

        public int getOrder() {
            return order;
        }
    }

    /** 제작진. 감독은 job = "Director" */
    public static class Crew {
        private int id;
        private String name;

        @SerializedName("profile_path")
        private String profilePath;

        private String job;
        private String department;

        public int getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public String getProfilePath() {
            return profilePath;
        }

        public String getJob() {
            return job;
        }

        public String getDepartment() {
            return department;
        }
    }
}
