//20241476-김도훈-(2026-12-05)
package com.movietier.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
        assertTrue(SpaFallbackFilter.isSpaRoute("HEAD", "/recommend"));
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

    @Test
    void 첫_화면은_매번_확인하고_해시_파일은_오래_캐시한다() {
        assertEquals("no-cache", SpaFallbackFilter.cacheControl("GET", "/"));
        assertEquals("no-cache", SpaFallbackFilter.cacheControl("GET", "/index.html"));
        assertEquals("no-cache", SpaFallbackFilter.cacheControl("GET", "/recommend"));
        assertEquals("no-cache", SpaFallbackFilter.cacheControl("HEAD", "/movies/603"));
        assertEquals("public, max-age=31536000, immutable", SpaFallbackFilter.cacheControl("GET", "/assets/index-Bb-Hv0fJ.js"));
        assertEquals("public, max-age=31536000, immutable", SpaFallbackFilter.cacheControl("GET", "/assets/app-D3x_9kQa.css"));
        assertEquals("public, max-age=31536000, immutable", SpaFallbackFilter.cacheControl("GET", "/assets/PretendardVariable.subset.0-BHUkWNFR.woff2"));
        assertEquals("no-cache", SpaFallbackFilter.cacheControl("GET", "/assets/app.css"));
        assertNull(SpaFallbackFilter.cacheControl("GET", "/api/movies"));
        assertNull(SpaFallbackFilter.cacheControl("GET", "/admin/collect"));
        assertNull(SpaFallbackFilter.cacheControl("POST", "/recommend"));
    }
}
