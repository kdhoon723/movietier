//20241476-김도훈-(2026-12-05)
package com.movietier.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.regex.Pattern;

/**
 * React Router 경로(/movies/603, /u/dohun 등)를 새로 고치거나 주소로 바로 열면
 * 서버에는 그 파일이 없으므로 React 첫 화면(index.html)을 돌려준다(AC-N01).
 * API(/api), 관리자 JSP(/admin), 정적 파일(확장자가 있는 경로)은 그대로 넘긴다.
 * 캐시 헤더도 여기서 붙인다. index.html은 배포 때마다 바뀌므로 매번 서버에 확인하게 하고(no-cache),
 * 이름에 해시가 붙은 /assets/* 파일(index-Bb-Hv0fJ.js)은 내용이 바뀌면 이름도 바뀌므로 오래 캐시하고,
 * /assets/ 아래라도 해시가 없는 이름은 바뀌어도 주소가 같으므로 매번 확인하게 한다.
 */
@WebFilter("/*")
public class SpaFallbackFilter implements Filter {

    static final String NO_CACHE = "no-cache";
    static final String IMMUTABLE = "public, max-age=31536000, immutable";
    /** Vite가 붙이는 8글자 해시: 이름-해시.확장자 */
    private static final Pattern HASHED = Pattern.compile("[^/]+-[A-Za-z0-9_-]{8}\\.[A-Za-z0-9]+");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) request;
        String path = http.getRequestURI().substring(http.getContextPath().length());
        String cache = cacheControl(http.getMethod(), path);
        if (cache != null) {
            ((HttpServletResponse) response).setHeader("Cache-Control", cache);
        }
        if (isSpaRoute(http.getMethod(), path)) {
            request.getRequestDispatcher("/index.html").forward(request, response);
            return;
        }
        chain.doFilter(request, response);
    }

    /** GET·HEAD 요청이고 API·관리자·정적 파일이 아니면 React 화면 경로로 본다 */
    static boolean isSpaRoute(String method, String path) {
        if (!isRead(method) || path.isEmpty() || path.equals("/")) {
            return false;
        }
        if (path.startsWith("/api/") || path.equals("/api") || path.startsWith("/admin")
                || path.startsWith("/WEB-INF") || path.startsWith("/assets/")) {
            return false;
        }
        String last = path.substring(path.lastIndexOf('/') + 1);
        return !last.contains(".");
    }

    /** 경로별 Cache-Control 값. API·관리자 등 정하지 않는 경로는 null(헤더를 붙이지 않음) */
    static String cacheControl(String method, String path) {
        if (!isRead(method)) {
            return null;
        }
        if (path.isEmpty() || path.equals("/") || path.equals("/index.html") || isSpaRoute(method, path)) {
            return NO_CACHE;
        }
        if (path.startsWith("/assets/")) {
            String name = path.substring(path.lastIndexOf('/') + 1);
            return HASHED.matcher(name).matches() ? IMMUTABLE : NO_CACHE;
        }
        return null;
    }

    private static boolean isRead(String method) {
        return "GET".equals(method) || "HEAD".equals(method);
    }
}
