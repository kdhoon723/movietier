//20241476-김도훈-(2026-12-05)
package com.movietier.model;

/**
 * 영화 탐색 조건(FR-20~22). 값 검증은 MovieService가 끝낸 뒤 DAO로 넘긴다.
 * yearFrom/yearTo는 연대 필터를 연도 범위로 바꾼 값, null이면 조건 없음
 */
public record MovieSearch(String q, String person, Integer genreId, Integer yearFrom, Integer yearTo,
                          String lang, String sort, int page, int size) {
}
