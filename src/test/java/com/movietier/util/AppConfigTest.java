//20241476-김도훈-(2026-12-05)
package com.movietier.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class AppConfigTest {

    @Test
    void 설정_파일_줄을_키와_값으로_나눈다() {
        Map<String, String> map = AppConfig.parse(List.of(
            "# 주석",
            "",
            "A=1",
            "export B = two ",
            "DB_URL=jdbc:mysql://h:1/db?x=1&y=2",
            "Q=\"quoted\"",
            "EMPTY=",
            "잘못된줄"));
        assertEquals("1", map.get("A"));
        assertEquals("two", map.get("B"));
        assertEquals("jdbc:mysql://h:1/db?x=1&y=2", map.get("DB_URL"));
        assertEquals("quoted", map.get("Q"));
        assertEquals("", map.get("EMPTY"));
        assertFalse(map.containsKey("잘못된줄"));
    }
}
