//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 수집 상태 판정 규칙(BR-47) */
class CollectServiceTest {

    @Test
    void 실패가_없으면_SUCCESS() {
        assertEquals("SUCCESS", CollectService.statusOf(0, 205));
    }

    @Test
    void 일부_실패면_PARTIAL() {
        assertEquals("PARTIAL", CollectService.statusOf(3, 202));
    }

    @Test
    void 성공한_요청이_없으면_FAILED() {
        assertEquals("FAILED", CollectService.statusOf(205, 0));
    }
}
