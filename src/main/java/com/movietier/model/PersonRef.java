//20241476-김도훈-(2026-12-05)
package com.movietier.model;

/** 영화 상세에 붙는 감독·출연 한 명 */
public record PersonRef(int id, String name, String profilePath) {
}
