//20241476-김도훈-(2026-12-05)
package com.movietier.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;

/**
 * React Router 경로(/movies/603, /u/dohun 등)를 새로 고치거나 주소로 바로 열면
 * 서버에는 그 파일이 없으므로 React 첫 화면(index.html)을 돌려준다(AC-N01).
 * API(/api), 관리자 JSP(/admin), 정적 파일(확장자가 있는 경로)은 그대로 넘긴다.
 */
@WebFilter("/*")
public class SpaFallbackFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) request;
        String path = http.getRequestURI().substring(http.getContextPath().length());
        if (isSpaRoute(http.getMethod(), path)) {
            request.getRequestDispatcher("/index.html").forward(request, response);
            return;
        }
        chain.doFilter(request, response);
    }

    /** GET 요청이고 API·관리자·정적 파일이 아니면 React 화면 경로로 본다 */
    static boolean isSpaRoute(String method, String path) {
        if (!"GET".equals(method) || path.isEmpty() || path.equals("/")) {
            return false;
        }
        if (path.startsWith("/api/") || path.equals("/api") || path.startsWith("/admin")
                || path.startsWith("/WEB-INF") || path.startsWith("/assets/")) {
            return false;
        }
        String last = path.substring(path.lastIndexOf('/') + 1);
        return !last.contains(".");
    }
}
