//20241476-김도훈-(2026-12-05)
package com.movietier.model.tmdb;

import com.google.gson.annotations.SerializedName;

import java.util.List;
import java.util.Map;

/** watch/providers: 나라 코드(KR, US …)별 시청 가능한 곳. 데이터 출처는 JustWatch */
public class TmdbWatchProviders {
    private Map<String, Country> results;

    /** 한국(KR) 정액제(flatrate) 제공처. 없으면 빈 목록 */
    public List<Provider> koreaFlatrate() {
        if (results == null || results.get("KR") == null) {
            return List.of();
        }
        return results.get("KR").getFlatrate();
    }

    public Map<String, Country> getResults() {
        return results == null ? Map.of() : results;
    }

    public static class Country {
        private String link;
        private List<Provider> flatrate;
        private List<Provider> rent;
        private List<Provider> buy;

        public String getLink() {
            return link;
        }

        public List<Provider> getFlatrate() {
            return flatrate == null ? List.of() : flatrate;
        }

        public List<Provider> getRent() {
            return rent == null ? List.of() : rent;
        }

        public List<Provider> getBuy() {
            return buy == null ? List.of() : buy;
        }
    }

    public static class Provider {
        @SerializedName("provider_id")
        private int providerId;

        @SerializedName("provider_name")
        private String providerName;

        @SerializedName("logo_path")
        private String logoPath;

        @SerializedName("display_priority")
        private int displayPriority;

        public int getProviderId() {
            return providerId;
        }

        public String getProviderName() {
            return providerName;
        }

        public String getLogoPath() {
            return logoPath;
        }

        public int getDisplayPriority() {
            return displayPriority;
        }
    }
}
