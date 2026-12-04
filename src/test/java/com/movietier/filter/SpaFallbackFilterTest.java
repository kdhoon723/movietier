//20241476-김도훈-(2026-12-05)
package com.movietier.filter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 어떤 경로를 React 첫 화면으로 돌려줄지 */
class SpaFallbackFilterTest {

    @Test
    void React_경로는_index_html로_보낸다() {
        assertTrue(SpaFallbackFilter.isSpaRoute("GET", "/movies/603"));
        assertTrue(SpaFallbackFilter.isSpaRoute("GET", "/u/dohun_web"));
        assertTrue(SpaFallbackFilter.isSpaRoute("GET", "/me/tiers"));
        assertTrue(SpaFallbackFilter.isSpaRoute("GET", "/login"));
    }

    @Test
    void API_관리자_정적_파일은_그대로_둔다() {
        assertFalse(SpaFallbackFilter.isSpaRoute("GET", "/"));
        assertFalse(SpaFallbackFilter.isSpaRoute("GET", "/api/movies"));
        assertFalse(SpaFallbackFilter.isSpaRoute("GET", "/admin/collect"));
        assertFalse(SpaFallbackFilter.isSpaRoute("GET", "/assets/app.css"));
        assertFalse(SpaFallbackFilter.isSpaRoute("GET", "/favicon.svg"));
        assertFalse(SpaFallbackFilter.isSpaRoute("POST", "/movies/603"));
    }
}
