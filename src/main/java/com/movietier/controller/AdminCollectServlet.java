//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.movietier.dao.CollectLogDAO;
import com.movietier.dao.StatsDAO;
import com.movietier.model.CollectLog;
import com.movietier.model.User;
import com.movietier.service.CollectService;
import com.movietier.util.AppConfig;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 관리자 수집 관리·통계 화면(FR-32~34). JSON이 아니라 JSP로 서버에서 그린다.
 * GET  /admin/collect  수집 기록·통계(JSP)
 * POST /admin/collect  action=latest 최신 영화 수집 시작(백그라운드), 처리 후 303으로 GET 화면으로 보낸다
 */
@WebServlet("/admin/collect")
public class AdminCollectServlet extends HttpServlet {

    private static final String CSRF = "adminCsrfToken";
    private static final String FLASH = "adminFlash";

    private final CollectLogDAO logDAO = new CollectLogDAO();
    private final StatsDAO statsDAO = new StatsDAO();
    private final CollectService collectService = new CollectService();
    /** 수집은 오래 걸려 요청 스레드와 분리한다. 한 번에 하나만 돈다 */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User admin = checkAdmin(request, response);
        if (admin == null) {
            return;
        }
        try {
            List<CollectLog> logs = logDAO.findRecent(20);
            HttpSession session = request.getSession();
            request.setAttribute("logs", logs);
            request.setAttribute("running", logs.stream().anyMatch(l -> "RUNNING".equals(l.getStatus())));
            request.setAttribute("stats", statsDAO.load());
            request.setAttribute("admin", admin);
            request.setAttribute("csrfToken", csrfToken(session));
            // EX-E19: 키가 없으면 수집을 못 하므로 화면에 경고하고 버튼을 막는다(값은 넘기지 않고 있는지만)
            request.setAttribute("tmdbConfigured", AppConfig.get(AppConfig.TMDB_API_KEY) != null);
            request.setAttribute("flash", session.getAttribute(FLASH));
            session.removeAttribute(FLASH);
        } catch (Exception e) {
            throw new ServletException(e);
        }
        request.getRequestDispatcher("/WEB-INF/views/admin/collect.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User admin = checkAdmin(request, response);
        if (admin == null) {
            return;
        }
        HttpSession session = request.getSession();
        String token = request.getParameter("csrfToken");
        if (token == null || !token.equals(session.getAttribute(CSRF))) {
            response.sendError(400, "잘못된 요청입니다(보안 토큰 불일치)");
            return;
        }
        if (!"latest".equals(request.getParameter("action"))) {
            response.sendError(400, "알 수 없는 작업입니다");
            return;
        }
        try {
            boolean running = logDAO.findRecent(1).stream().anyMatch(l -> "RUNNING".equals(l.getStatus()));
            if (running) {
                session.setAttribute(FLASH, "이미 수집이 진행 중이에요");
            } else {
                worker.submit(() -> {
                    try {
                        collectService.collectLatest(admin.getId());
                    } catch (Exception e) {
                        log("최신 영화 수집 실패", e);
                    }
                });
                session.setAttribute(FLASH, "최신 영화 수집을 시작했어요. 이 화면이 5초마다 새로 고쳐집니다.");
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }
        response.setStatus(303);
        response.setHeader("Location", request.getContextPath() + "/admin/collect");
    }

    /** 로그인 안 했으면 로그인 화면으로, 관리자가 아니면 403 화면. 관리자면 그 사용자 */
    private User checkAdmin(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User user = session == null ? null : (User) session.getAttribute(ApiServlet.LOGIN_USER);
        if (user == null) {
            String next = URLEncoder.encode("/admin/collect", StandardCharsets.UTF_8);
            response.sendRedirect(request.getContextPath() + "/login?next=" + next);
            return null;
        }
        if (!user.isAdmin()) {
            response.setStatus(403);
            request.getRequestDispatcher("/WEB-INF/views/admin/error403.jsp").forward(request, response);
            return null;
        }
        return user;
    }

    private static String csrfToken(HttpSession session) {
        String token = (String) session.getAttribute(CSRF);
        if (token == null) {
            byte[] bytes = new byte[16];
            new SecureRandom().nextBytes(bytes);
            token = HexFormat.of().formatHex(bytes);
            session.setAttribute(CSRF, token);
        }
        return token;
    }

    @Override
    public void destroy() {
        worker.shutdownNow();
    }
}
