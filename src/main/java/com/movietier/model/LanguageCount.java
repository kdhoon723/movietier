//20241476-김도훈-(2026-12-05)
package com.movietier.model;

/** 제작 언어와 그 언어의 영화 수(탐색 필터용) */
public record LanguageCount(String code, String name, int count) {
}
