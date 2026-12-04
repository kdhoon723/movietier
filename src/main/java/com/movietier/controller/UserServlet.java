//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.movietier.service.TasteService;
import com.movietier.util.ApiException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Map;

/**
 * 사용자 API(로그인 없이 볼 수 있고, 로그인하면 일치도가 붙는다)
 * GET /api/users                       사용자 목록(sort=match|tierCount)
 * GET /api/users/{username}/tiers      그 사람의 티어표(genre, yearFrom, yearTo)
 */
@WebServlet("/api/users/*")
public class UserServlet extends ApiServlet {

    private final TasteService tasteService = new TasteService();

    @Override
    protected void handleGet(HttpServletRequest request, HttpServletResponse response) throws Exception {
        String segment = pathSegment(request);
        if (segment == null) {
            writeJson(response, 200, Map.of("items", tasteService.users(currentUser(request),
                request.getParameter("sort"))));
            return;
        }
        String[] parts = segment.split("/");
        if (parts.length != 2 || !"tiers".equals(parts[1])) {
            throw ApiException.notFound("NOT_FOUND", "없는 주소예요");
        }
        writeJson(response, 200, tasteService.userBoard(currentUser(request), parts[0],
            request.getParameter("genre"), request.getParameter("yearFrom"), request.getParameter("yearTo")));
    }
}
