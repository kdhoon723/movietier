//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.MovieDAO;
import com.movietier.dao.TierDAO;
import com.movietier.dao.UserDAO;
import com.movietier.model.MovieSummary;
import com.movietier.model.TierBoard;
import com.movietier.model.User;
import com.movietier.util.ApiException;
import com.movietier.util.TierScale;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 티어 매기기·삭제, 티어표, 온보딩(FR-10~13) */
public class TierService {

    /** 예상 티어·추천·취향 분석이 열리는 내 평가 수(BR-17) */
    public static final int GOAL = 10;

    private final TierDAO tierDAO = new TierDAO();
    private final MovieDAO movieDAO = new MovieDAO();
    private final UserDAO userDAO = new UserDAO();
    private final MovieService movieService = new MovieService();

    /** 티어 저장. DB에 없는 영화면 TMDB에서 받아 저장한 뒤 티어를 저장한다(EX-E07) */
    public Map<String, Object> setTier(User user, int movieId, String letter) throws SQLException {
        int score = TierScale.scoreOf(letter);
        movieService.ensureMovie(movieId);
        tierDAO.upsert(user.getId(), movieId, score);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("movieId", movieId);
        body.put("tier", TierScale.letterOf(score));
        body.put("score", score);
        body.put("myTierCount", tierDAO.countByUser(user.getId()));
        body.put("movieStats", tierDAO.statsOf(movieId));
        return body;
    }

    public Map<String, Object> removeTier(User user, int movieId) throws SQLException {
        tierDAO.delete(user.getId(), movieId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("movieId", movieId);
        body.put("myTierCount", tierDAO.countByUser(user.getId()));
        body.put("movieStats", tierDAO.statsOf(movieId));
        return body;
    }

    /** 사용자 티어표. genre는 장르 id, yearFrom·yearTo는 개봉 연도 범위(모두 생략 가능) */
    public TierBoard board(int userId, String genre, String yearFrom, String yearTo) throws SQLException {
        Integer genreId = MovieService.trimToNull(genre) == null ? null : MovieService.parsePositive(genre, "장르");
        Integer from = parseYear(yearFrom);
        Integer to = parseYear(yearTo);
        if (from != null && to != null && from > to) {
            throw ApiException.badRequest("시작 연도가 끝 연도보다 늦어요");
        }
        User owner = userDAO.findById(userId);
        return new TierBoard(owner, tierDAO.findTierList(userId, genreId, from, to));
    }

    /** 온보딩 포스터 30편과 진행도(FR-12) */
    public Map<String, Object> onboarding(User user, String exclude) throws SQLException {
        List<Integer> skip = new ArrayList<>();
        if (MovieService.trimToNull(exclude) != null) {
            for (String part : exclude.split(",")) {
                if (!part.isBlank() && skip.size() < 500) {
                    skip.add(MovieService.parsePositive(part, "exclude"));
                }
            }
        }
        List<MovieSummary> items = movieDAO.findSummaries(tierDAO.findOnboardingIds(user.getId(), skip));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", items);
        body.put("myTierCount", tierDAO.countByUser(user.getId()));
        body.put("goal", GOAL);
        return body;
    }

    private static Integer parseYear(String value) {
        if (MovieService.trimToNull(value) == null) {
            return null;
        }
        int year = MovieService.parsePositive(value, "연도");
        if (year < 1870 || year > 2100) {
            throw ApiException.badRequest("연도 값이 올바르지 않아요: " + value);
        }
        return year;
    }
}
