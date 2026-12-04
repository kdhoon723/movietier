//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.CollectLogDAO;
import com.movietier.dao.GenreDAO;
import com.movietier.dao.MovieDAO;
import com.movietier.model.tmdb.TmdbMovie;
import com.movietier.model.tmdb.TmdbPage;
import com.movietier.service.TmdbApiService.TmdbException;
import com.movietier.util.DBUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * TMDB 수집(BR-40~47). 수집 기록(collect_logs)을 남기고, 한 페이지·한 영화의 실패는 세고 넘어간다.
 */
public class CollectService {

    private static final Logger LOG = Logger.getLogger(CollectService.class.getName());

    private final TmdbApiService tmdb = new TmdbApiService();
    private final MovieDAO movieDAO = new MovieDAO();
    private final GenreDAO genreDAO = new GenreDAO();
    private final CollectLogDAO logDAO = new CollectLogDAO();

    /** 수집할 목록 하나: 이름, 최대 페이지 수, 페이지 받는 방법 */
    private record Source(String name, int maxPages, PageFetcher fetcher) {
    }

    @FunctionalInterface
    private interface PageFetcher {
        TmdbPage fetch(int page) throws TmdbException;
    }

    /** 수집 결과 요약 */
    public record Result(long logId, String status, int requested, int inserted, int updated, int failed,
                         String message) {
    }

    /** 초기 대량 수집 목록(BR-41) */
    private List<Source> initialSources() {
        return List.of(
            new Source("인기", 100, page -> tmdb.discover(
                Map.of("sort_by", "popularity.desc", "vote_count.gte", "200"), page)),
            new Source("평점상위", 50, tmdb::topRated),
            new Source("한국", 50, page -> tmdb.discover(
                Map.of("sort_by", "popularity.desc", "vote_count.gte", "20", "with_original_language", "ko"), page)),
            new Source("트렌딩", 5, tmdb::trendingWeek));
    }

    /** 초기 목록 수집: 장르 저장 후 네 가지 목록을 받아 movies에 upsert */
    public Result collectInitialList(Integer triggeredBy) throws SQLException {
        long logId = logDAO.startIfIdle("INITIAL_LIST", triggeredBy);
        if (logId < 0) {
            return new Result(-1, "BUSY", 0, 0, 0, 0, "이미 수집이 진행 중이에요");
        }
        try {
            genreDAO.upsertAll(tmdb.getGenres().getGenres());
        } catch (TmdbException | SQLException e) {
            logDAO.finish(logId, "FAILED", 0, 0, 0, 1, "장르 목록 실패: " + e.getMessage());
            return new Result(logId, "FAILED", 0, 0, 0, 1, e.getMessage());
        }
        return collectSources(logId, initialSources());
    }

    /** 목록들을 페이지별로 받아 저장하고 수집 기록을 마무리한다 */
    private Result collectSources(long logId, List<Source> sources) throws SQLException {
        int requested = 0;
        int inserted = 0;
        int updated = 0;
        int failed = 0;
        int pagesOk = 0;
        List<String> summary = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        try (Connection conn = DBUtil.getConnection()) {
            Set<Integer> known = movieDAO.findAllIds(conn);
            for (Source source : sources) {
                int sourceMovies = 0;
                int sourcePages = 0;
                for (int page = 1; page <= source.maxPages(); page++) {
                    TmdbPage result;
                    try {
                        result = source.fetcher().fetch(page);
                    } catch (TmdbException e) {
                        failed++;
                        if (errors.size() < 5) {
                            errors.add(source.name() + " " + page + "p: " + e.getMessage());
                        }
                        continue;
                    }
                    pagesOk++;
                    sourcePages++;
                    for (TmdbMovie m : result.getResults()) {
                        if (m.isAdult()) {
                            continue;
                        }
                        requested++;
                        sourceMovies++;
                        try {
                            movieDAO.upsertBasic(conn, m);
                            if (known.add(m.getId())) {
                                inserted++;
                            } else {
                                updated++;
                            }
                        } catch (SQLException e) {
                            failed++;
                            if (errors.size() < 5) {
                                errors.add("영화 " + m.getId() + " 저장: " + e.getMessage());
                            }
                        }
                    }
                    if (page >= result.getTotalPages()) {
                        break;
                    }
                }
                summary.add(source.name() + " " + sourcePages + "p " + sourceMovies + "편");
                LOG.info("수집 " + source.name() + ": " + sourcePages + "페이지, " + sourceMovies + "편");
            }
        } catch (SQLException e) {
            logDAO.finish(logId, "FAILED", requested, inserted, updated, failed + 1, "DB 오류: " + e.getMessage());
            throw e;
        }

        String status = statusOf(failed, pagesOk);
        String message = String.join(", ", summary)
            + (errors.isEmpty() ? "" : " | 오류: " + String.join("; ", errors));
        logDAO.finish(logId, status, requested, inserted, updated, failed, message);
        return new Result(logId, status, requested, inserted, updated, failed, message);
    }

    /** BR-47: 실패 0이면 SUCCESS, 성공한 요청이 하나도 없으면 FAILED, 그 밖은 PARTIAL */
    static String statusOf(int failed, int succeeded) {
        if (failed == 0) {
            return "SUCCESS";
        }
        return succeeded == 0 ? "FAILED" : "PARTIAL";
    }
}
