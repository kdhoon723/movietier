//20241476-김도훈-(2026-12-05)
package com.movietier.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Gson 인스턴스 모음.
 * java.time 타입은 Gson이 기본으로 다루지 못해(모듈 접근 제한) ISO 문자열로 바꾸는 어댑터를 등록한다.
 */
public final class JsonUtil {

    /** 서버 응답용: null 필드도 그대로 내보내 화면이 항목 유무를 일정하게 다룰 수 있게 한다 */
    public static final Gson GSON = new GsonBuilder()
        .serializeNulls()
        .registerTypeAdapter(LocalDate.class, isoAdapter(LocalDate::parse).nullSafe())
        .registerTypeAdapter(LocalDateTime.class, isoAdapter(LocalDateTime::parse).nullSafe())
        .create();

    /** 외부 API 응답 파싱용 */
    public static final Gson API_GSON = new GsonBuilder().create();

    private JsonUtil() {
    }

    private interface Parser<T> {
        T parse(String text);
    }

    private static <T> TypeAdapter<T> isoAdapter(Parser<T> parser) {
        return new TypeAdapter<>() {
            @Override
            public void write(JsonWriter out, T value) throws IOException {
                out.value(value.toString());
            }

            @Override
            public T read(JsonReader in) throws IOException {
                if (in.peek() == JsonToken.NULL) {
                    in.nextNull();
                    return null;
                }
                return parser.parse(in.nextString());
            }
        };
    }
}
