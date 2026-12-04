//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.movietier.service.MovieService;
import com.movietier.service.PredictionService;
import com.movietier.util.ApiException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 영화 API
 * GET /api/movies            탐색(검색·필터·정렬·페이지)
 * GET /api/movies/{id}       상세
 * GET /api/genres            장르 목록
 * GET /api/languages         제작 언어 목록
 * GET /api/search/tmdb       DB에 없는 영화 TMDB 검색
 */
@WebServlet({"/api/movies/*", "/api/genres", "/api/languages", "/api/search/tmdb"})
public class MovieServlet extends ApiServlet {

    private final MovieService movieService = new MovieService();
    private final PredictionService predictionService = new PredictionService();

    @Override
    protected void handleGet(HttpServletRequest request, HttpServletResponse response) throws Exception {
        switch (request.getServletPath()) {
            case "/api/genres" -> writeJson(response, 200, movieService.genres().findAll());
            case "/api/languages" -> writeJson(response, 200, movieService.movies().findLanguages());
            case "/api/search/tmdb" -> writeJson(response, 200,
                movieService.searchTmdb(request.getParameter("q"), request.getParameter("type")));
            default -> handleMovies(request, response);
        }
    }

    private void handleMovies(HttpServletRequest request, HttpServletResponse response) throws Exception {
        String segment = pathSegment(request);
        if (segment == null) {
            writeJson(response, 200, movieService.search(
                request.getParameter("q"), request.getParameter("person"), request.getParameter("genre"),
                request.getParameter("decade"), request.getParameter("lang"), request.getParameter("sort"),
                request.getParameter("page"), currentUser(request)));
            return;
        }
        int movieId = parseMovieId(segment);
        writeJson(response, 200, movieService.detail(movieId, currentUser(request), predictionService));
    }

    static int parseMovieId(String segment) {
        try {
            return Integer.parseInt(segment);
        } catch (NumberFormatException e) {
            throw ApiException.notFound("MOVIE_NOT_FOUND", "영화를 찾을 수 없어요");
        }
    }
}
