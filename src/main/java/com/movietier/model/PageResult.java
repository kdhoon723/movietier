//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import java.util.List;

/** 페이지로 나뉜 목록 응답 { items, page, size, total } */
public record PageResult<T>(List<T> items, int page, int size, int total) {
}
