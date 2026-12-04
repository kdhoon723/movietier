//20241476-김도훈-(2026-12-05)
package com.movietier.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 설정 값 읽기.
 * 환경변수 MOVIETIER_ENV가 가리키는 파일(KEY=VALUE 줄)을 먼저 보고, 없으면 같은 이름의 환경변수를 본다.
 * 값은 로그나 화면에 절대 출력하지 않는다.
 */
public final class AppConfig {

    public static final String TMDB_API_KEY = "TMDB_API_KEY";
    public static final String MDBLIST_API_KEY = "MDBLIST_API_KEY";
    public static final String DB_URL = "DB_URL";
    public static final String DB_USER = "DB_USER";
    public static final String DB_PASSWORD = "DB_PASSWORD";

    private static final Map<String, String> FILE_VALUES = loadFile();

    private AppConfig() {
    }

    /** 설정 값. 없으면 null */
    public static String get(String key) {
        String value = FILE_VALUES.get(key);
        if (value == null || value.isEmpty()) {
            value = System.getenv(key);
        }
        return (value == null || value.isEmpty()) ? null : value;
    }

    /** 반드시 있어야 하는 설정 값. 없으면 예외(메시지에는 키 이름만 넣는다) */
    public static String require(String key) {
        String value = get(key);
        if (value == null) {
            throw new IllegalStateException("설정 값이 없습니다: " + key);
        }
        return value;
    }

    private static Map<String, String> loadFile() {
        String path = System.getenv("MOVIETIER_ENV");
        if (path == null || path.isBlank()) {
            path = System.getProperty("MOVIETIER_ENV");
        }
        if (path == null || path.isBlank()) {
            return Map.of();
        }
        try {
            return parse(Files.readAllLines(Path.of(path), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("MOVIETIER_ENV 파일을 읽을 수 없습니다", e);
        }
    }

    /** KEY=VALUE 줄 목록을 맵으로 바꾼다. # 주석과 빈 줄은 건너뛰고, 값을 감싼 따옴표는 벗긴다 */
    static Map<String, String> parse(List<String> lines) {
        Map<String, String> map = new HashMap<>();
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("export ")) {
                line = line.substring(7).trim();
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).trim();
            String value = line.substring(eq + 1).trim();
            if (value.length() >= 2
                    && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
                value = value.substring(1, value.length() - 1);
            }
            map.put(key, value);
        }
        return map;
    }
}
