//20241476-김도훈-(2026-12-05)
package com.movietier.model;

/** 화면에 보이는 OTT 제공처(대표 id, 한국어 표시명). movieCount는 목록 API에서만 쓴다 */
public record ProviderView(int id, String name, String logoPath, Integer movieCount) {
}
