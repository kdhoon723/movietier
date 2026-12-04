//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 탐색 화면 언어 드롭다운에 보이는 이름 */
class MovieDAOTest {

    @Test
    void 표준_언어_코드는_한국어_이름() {
        assertEquals("한국어", MovieDAO.languageName("ko"));
        assertEquals("영어", MovieDAO.languageName("en"));
    }

    @Test
    void TMDB_광둥어_코드() {
        assertEquals("광둥어", MovieDAO.languageName("cn"));
    }

    @Test
    void 언어_없음() {
        assertEquals("언어 없음", MovieDAO.languageName("xx"));
        assertEquals("언어 없음", MovieDAO.languageName(null));
    }

    @Test
    void 이름을_모르는_코드는_기타() {
        assertEquals("기타(zz)", MovieDAO.languageName("zz"));
    }
}
