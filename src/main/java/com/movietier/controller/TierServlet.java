//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.movietier.model.User;
import com.movietier.service.TierService;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 티어 API(모두 로그인 필요)
 * PUT    /api/tiers/{movieId}     {"tier":"A"} 저장
 * DELETE /api/tiers/{movieId}     삭제
 * GET    /api/me/tiers            내 티어표(genre, yearFrom, yearTo)
 * GET    /api/onboarding/movies   온보딩 포스터(exclude)
 */
@WebServlet({"/api/tiers/*", "/api/me/tiers", "/api/onboarding/movies"})
public class TierServlet extends ApiServlet {

    private final TierService tierService = new TierService();

    /** 티어 저장 요청 본문 */
    private static class TierRequest {
        String tier;
    }

    @Override
    protected void handleGet(HttpServletRequest request, HttpServletResponse response) throws Exception {
        User user = requireUser(request);
        if ("/api/onboarding/movies".equals(request.getServletPath())) {
            writeJson(response, 200, tierService.onboarding(user, request.getParameter("exclude")));
        } else if ("/api/me/tiers".equals(request.getServletPath())) {
            writeJson(response, 200, tierService.board(user.getId(), request.getParameter("genre"),
                request.getParameter("yearFrom"), request.getParameter("yearTo")));
        } else {
            throw methodNotAllowedError();
        }
    }

    @Override
    protected void handlePut(HttpServletRequest request, HttpServletResponse response) throws Exception {
        User user = requireUser(request);
        int movieId = movieIdOf(request);
        TierRequest body = readJson(request, TierRequest.class);
        writeJson(response, 200, tierService.setTier(user, movieId, body.tier));
    }

    @Override
    protected void handleDelete(HttpServletRequest request, HttpServletResponse response) throws Exception {
        User user = requireUser(request);
        writeJson(response, 200, tierService.removeTier(user, movieIdOf(request)));
    }

    private int movieIdOf(HttpServletRequest request) {
        if (!"/api/tiers".equals(request.getServletPath())) {
            throw methodNotAllowedError();
        }
        return MovieServlet.parseMovieId(pathSegment(request));
    }
}
