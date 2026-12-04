//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import java.time.LocalDateTime;

/** MDBList 외부 평점 캐시(external_ratings). status: OK, NOT_FOUND, ERROR */
public record ExternalRating(String status, Double imdb, Integer imdbVotes, Integer rtCritic, Integer rtAudience,
                             LocalDateTime fetchedAt) {
}
