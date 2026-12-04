//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.movietier.service.RecommendService;
import com.movietier.service.TasteService;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 로그인 사용자 개인화 API
 * GET /api/recommendations   추천(genre, providers)
 * GET /api/me/taste          내 취향 분석
 */
@WebServlet({"/api/recommendations", "/api/me/taste"})
public class RecommendServlet extends ApiServlet {

    private final RecommendService recommendService = new RecommendService();
    private final TasteService tasteService = new TasteService();

    @Override
    protected void handleGet(HttpServletRequest request, HttpServletResponse response) throws Exception {
        var user = requireUser(request);
        if ("/api/me/taste".equals(request.getServletPath())) {
            writeJson(response, 200, tasteService.analyze(user));
        } else {
            writeJson(response, 200, recommendService.recommend(user,
                request.getParameter("genre"), request.getParameter("providers")));
        }
    }
}
