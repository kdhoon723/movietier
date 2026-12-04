//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.movietier.dao.UserDAO;
import com.movietier.model.User;
import com.movietier.service.AuthService;
import com.movietier.util.ApiException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


/**
 * 회원 API
 * POST /api/auth/signup, POST /api/auth/login, POST /api/auth/logout, GET /api/auth/me
 */
@WebServlet("/api/auth/*")
public class AuthServlet extends ApiServlet {

    private final AuthService authService = new AuthService();
    private final UserDAO userDAO = new UserDAO();

    /** 가입·로그인 요청 본문 */
    private static class Credentials {
        String username;
        String password;
        String displayName;
    }

    @Override
    protected void handleGet(HttpServletRequest request, HttpServletResponse response) throws Exception {
        if (!"me".equals(pathSegment(request))) {
            throw ApiException.notFound("NOT_FOUND", "없는 주소예요");
        }
        User user = currentUser(request);
        if (user == null) {
            writeJson(response, 200, null);
            return;
        }
        // 평가 수 등 최신 값을 DB에서 다시 읽는다
        writeJson(response, 200, userDAO.findById(user.getId()));
    }

    @Override
    protected void handlePost(HttpServletRequest request, HttpServletResponse response) throws Exception {
        String action = pathSegment(request);
        switch (action == null ? "" : action) {
                case "signup" -> {
                    Credentials c = readJson(request, Credentials.class);
                    User user = authService.signup(c.username, c.password, c.displayName);
                    startSession(request, user);
                    writeJson(response, 201, user);
                }
                case "login" -> {
                    Credentials c = readJson(request, Credentials.class);
                    User user = authService.login(c.username, c.password);
                    startSession(request, user);
                    writeJson(response, 200, user);
                }
                case "logout" -> {
                    requireUser(request);
                    HttpSession session = request.getSession(false);
                    if (session != null) {
                        session.invalidate();
                    }
                    response.setStatus(204);
                }
                default -> throw ApiException.notFound("NOT_FOUND", "없는 주소예요");
        }
    }

    /** 로그인 성공 시 세션 ID를 새로 발급해 세션 고정 공격을 막는다(NFR-05) */
    private void startSession(HttpServletRequest request, User user) {
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        request.getSession(true).setAttribute(LOGIN_USER, user);
    }
}
