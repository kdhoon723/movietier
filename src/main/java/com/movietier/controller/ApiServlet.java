//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.google.gson.JsonParseException;
import com.movietier.model.User;
import com.movietier.util.ApiException;
import com.movietier.util.JsonUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JSON API Servlet의 공통 부모.
 * 하위 Servlet은 handleGet/handlePost/handlePut/handleDelete만 구현한다.
 * 여기서 예외를 {"error":{"code","message"}} 형식으로 바꾸고(NFR-09), 로그인 확인과 JSON 읽기·쓰기 도구를 제공한다.
 */
public abstract class ApiServlet extends HttpServlet {

    /** 세션에 저장하는 로그인 사용자 속성 이름 */
    public static final String LOGIN_USER = "loginUser";

    protected void handleGet(HttpServletRequest request, HttpServletResponse response) throws Exception {
        throw methodNotAllowed();
    }

    protected void handlePost(HttpServletRequest request, HttpServletResponse response) throws Exception {
        throw methodNotAllowed();
    }

    protected void handlePut(HttpServletRequest request, HttpServletResponse response) throws Exception {
        throw methodNotAllowed();
    }

    protected void handleDelete(HttpServletRequest request, HttpServletResponse response) throws Exception {
        throw methodNotAllowed();
    }

    protected static ApiException methodNotAllowedError() {
        return methodNotAllowed();
    }

    private static ApiException methodNotAllowed() {
        return new ApiException(405, "METHOD_NOT_ALLOWED", "허용되지 않은 요청 방식이에요");
    }

    /** 로그인 사용자. 없으면 null */
    protected User currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (User) session.getAttribute(LOGIN_USER);
    }

    /** 로그인 사용자. 없으면 401(EX-E04) */
    protected User requireUser(HttpServletRequest request) {
        User user = currentUser(request);
        if (user == null) {
            throw ApiException.loginRequired();
        }
        return user;
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            String method = request.getMethod();
            // 상태를 바꾸는 요청은 JSON 본문만 받아 다른 사이트의 폼 전송을 막는다(NFR-05)
            // 본문 유무는 Content-Length(없으면 -1)와 Transfer-Encoding으로 판단한다
            boolean hasBody = request.getContentLengthLong() > 0
                || request.getHeader("Transfer-Encoding") != null;
            if (!"GET".equals(method) && !"HEAD".equals(method) && !"OPTIONS".equals(method) && hasBody) {
                String type = request.getContentType();
                if (type == null || !type.toLowerCase().startsWith("application/json")) {
                    throw new ApiException(415, "UNSUPPORTED_MEDIA_TYPE",
                        "요청 형식은 application/json 이어야 해요");
                }
            }
            switch (method) {
                case "GET" -> handleGet(request, response);
                case "POST" -> handlePost(request, response);
                case "PUT" -> handlePut(request, response);
                case "DELETE" -> handleDelete(request, response);
                default -> throw methodNotAllowed();
            }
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
