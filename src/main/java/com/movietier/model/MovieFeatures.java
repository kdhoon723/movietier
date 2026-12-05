//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import java.util.Set;

/** 시연 데이터 생성에 쓰는 영화 특징(장르·개봉 연도·TMDB 평점·투표 수·언어) */
public record MovieFeatures(int id, Integer year, double voteAverage, int voteCount, String language,
                            Set<Integer> genreIds) {
}
