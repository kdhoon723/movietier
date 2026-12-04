//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.movietier.util.ApiException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 다른 API Servlet에 걸리지 않은 /api/ 경로. Tomcat 기본 HTML 404 대신
 * 다른 API와 같은 JSON 오류 형식으로 404를 돌려준다(EX-E18, NFR-09).
 * Servlet 매핑은 가장 긴 경로가 이기므로 /api/movies/* 같은 기존 매핑은 그대로 동작한다.
 */
@WebServlet("/api/*")
public class ApiNotFoundServlet extends ApiServlet {

    private static ApiException notFound() {
        return new ApiException(404, "NOT_FOUND", "없는 API 주소예요");
    }

    @Override
    protected void handleGet(HttpServletRequest request, HttpServletResponse response) {
        throw notFound();
    }

    @Override
    protected void handlePost(HttpServletRequest request, HttpServletResponse response) {
        throw notFound();
    }

    @Override
    protected void handlePut(HttpServletRequest request, HttpServletResponse response) {
        throw notFound();
    }

    @Override
    protected void handleDelete(HttpServletRequest request, HttpServletResponse response) {
        throw notFound();
    }
}
