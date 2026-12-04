//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.google.gson.JsonParseException;
import com.movietier.util.ApiException;
import com.movietier.util.JsonUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JSON API Servlet의 공통 부모.
 * 오류를 {"error":{"code","message"}} 형식으로 바꾸고, JSON 읽기·쓰기 도구를 제공한다.
 */
public abstract class ApiServlet extends HttpServlet {

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            String method = request.getMethod();
            // 상태를 바꾸는 요청은 JSON 본문만 받아 다른 사이트의 폼 전송을 막는다(NFR-05)
            if (!"GET".equals(method) && !"HEAD".equals(method) && !"OPTIONS".equals(method)
                    && request.getContentLengthLong() != 0) {
                String type = request.getContentType();
                if (type == null || !type.toLowerCase().startsWith("application/json")) {
                    throw new ApiException(415, "UNSUPPORTED_MEDIA_TYPE",
                        "요청 형식은 application/json 이어야 해요");
                }
            }
            super.service(request, response);
        } catch (ApiException e) {
            writeError(response, e.getStatus(), e.getCode(), e.getMessage());
        } catch (JsonParseException e) {
            writeError(response, 400, "INVALID_INPUT", "요청 본문이 올바른 JSON이 아니에요");
        } catch (Exception e) {
            log("API 처리 중 오류: " + request.getMethod() + " " + request.getRequestURI(), e);
            writeError(response, 500, "SERVER_ERROR", "서버에 문제가 생겼어요");
        }
    }

    /** 객체를 JSON으로 응답한다 */
    protected void writeJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        JsonUtil.GSON.toJson(body, response.getWriter());
    }

    protected void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.resetBuffer();
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        writeJson(response, status, Map.of("error", error));
    }

    /** 요청 본문 JSON을 객체로 읽는다. 본문이 없으면 400 */
    protected <T> T readJson(HttpServletRequest request, Class<T> type) throws IOException {
        try (Reader reader = request.getReader()) {
            T value = JsonUtil.GSON.fromJson(reader, type);
            if (value == null) {
                throw ApiException.badRequest("요청 본문이 비어 있어요");
            }
            return value;
        }
    }

    /** /api/movies/123 처럼 Servlet 경로 뒤의 조각. "/123" → "123", 없으면 null */
    protected String pathSegment(HttpServletRequest request) {
        String info = request.getPathInfo();
        if (info == null || info.equals("/")) {
            return null;
        }
        return info.startsWith("/") ? info.substring(1) : info;
    }

    protected int parseInt(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("숫자가 아닌 값이 들어왔어요: " + value);
        }
    }
}
