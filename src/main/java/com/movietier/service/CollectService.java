//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.CollectLogDAO;
import com.movietier.dao.GenreDAO;
import com.movietier.dao.MovieDAO;
import com.movietier.dao.PersonDAO;
import com.movietier.dao.WatchProviderDAO;
import com.movietier.model.tmdb.TmdbMovie;
import com.movietier.model.tmdb.TmdbMovieDetail;
import com.movietier.model.tmdb.TmdbPage;
import com.movietier.model.tmdb.TmdbWatchProviders;
import com.movietier.service.TmdbApiService.TmdbException;
import com.movietier.util.DBUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
    private final PersonDAO personDAO = new PersonDAO();
    private final WatchProviderDAO providerDAO = new WatchProviderDAO();

    private static final int DETAIL_THREADS = 4;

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

    /**
     * 최신 영화 수집(FR-32, BR-45): 최근 60일 개봉작 10페이지와 주간 트렌딩 3페이지를 받은 뒤,
     * 새로 들어온 영화의 상세를 보강한다(상세 보강은 수집 기록을 따로 남긴다).
     */
    public Result collectLatest(Integer triggeredBy) throws SQLException {
        long logId = logDAO.startIfIdle("LATEST", triggeredBy);
        if (logId < 0) {
            return new Result(-1, "BUSY", 0, 0, 0, 0, "이미 수집이 진행 중이에요");
        }
        LocalDate today = LocalDate.now();
        Map<String, String> recent = Map.of(
            "sort_by", "popularity.desc",
            "vote_count.gte", "10",
            "primary_release_date.gte", today.minusDays(60).toString(),
            "primary_release_date.lte", today.toString());
        Result list = collectSources(logId, List.of(
            new Source("최근 60일 개봉", 10, page -> tmdb.discover(recent, page)),
            new Source("트렌딩", 3, tmdb::trendingWeek)));
        if (!"FAILED".equals(list.status())) {
            collectDetails(triggeredBy);
        }
        return list;
    }

    /**
     * 유명 영화 보충 수집: TMDB 투표 1,000표 이상 영화를 투표 수 순으로 끝까지 받아 DB에 없는 것만 넣고,
     * 이어서 새로 들어온 영화의 상세를 보강한다(상세 보강은 수집 기록을 따로 남긴다)
     */
    public Result collectWellKnown(Integer triggeredBy) throws SQLException {
        long logId = logDAO.startIfIdle("WELL_KNOWN", triggeredBy);
        if (logId < 0) {
            return new Result(-1, "BUSY", 0, 0, 0, 0, "이미 수집이 진행 중이에요");
        }
        Result list = collectSources(logId, List.of(new Source("투표 1,000표 이상", 500, page -> tmdb.discover(
            Map.of("sort_by", "vote_count.desc", "vote_count.gte", "1000"), page))), true);
        if (!"FAILED".equals(list.status())) {
            collectDetails(triggeredBy);
        }
        return list;
    }

    private Result collectSources(long logId, List<Source> sources) throws SQLException {
        return collectSources(logId, sources, false);
    }

    /** 목록들을 페이지별로 받아 저장하고 수집 기록을 마무리한다. newOnly면 이미 있는 영화는 건너뛴다 */
    private Result collectSources(long logId, List<Source> sources, boolean newOnly) throws SQLException {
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
                        if (newOnly && known.contains(m.getId())) {
                            continue;
                        }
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

    /**
     * 상세 보강(BR-44): 상세를 아직 받지 않은 영화마다 movie/{id}?append_to_response=credits,watch/providers를 받아
     * 러닝타임·IMDb ID·장르, 감독·주요 출연, 국내 정액제 OTT를 영화 하나당 한 트랜잭션으로 저장한다.
     * TMDB 응답을 기다리는 시간이 대부분이라 4개 스레드로 나눠 받고, 요청 속도는 TmdbApiService가 조절한다.
     */
    public Result collectDetails(Integer triggeredBy) throws SQLException {
        long logId = logDAO.startIfIdle("DETAIL", triggeredBy);
        if (logId < 0) {
            return new Result(-1, "BUSY", 0, 0, 0, 0, "이미 수집이 진행 중이에요");
        }
        List<Integer> ids;
        try {
            ids = movieDAO.findIdsWithoutDetail();
        } catch (SQLException e) {
            logDAO.finish(logId, "FAILED", 0, 0, 0, 1, "DB 오류: " + e.getMessage());
            throw e;
        }

        AtomicInteger done = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        AtomicInteger noDirector = new AtomicInteger();
        List<String> errors = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool = Executors.newFixedThreadPool(DETAIL_THREADS);
        try {
            for (int id : ids) {
                pool.submit(() -> {
                    try {
                        if (saveDetail(id) == 0) {
                            noDirector.incrementAndGet();
                        }
                    } catch (TmdbException | SQLException | RuntimeException e) {
                        failed.incrementAndGet();
                        if (errors.size() < 5) {
                            errors.add("영화 " + id + ": " + e.getMessage());
                        }
                    }
                    int n = done.incrementAndGet();
                    if (n % 500 == 0) {
                        LOG.info("상세 보강 " + n + "/" + ids.size());
                    }
                });
            }
        } finally {
            pool.shutdown();
        }
        try {
            if (!pool.awaitTermination(2, TimeUnit.HOURS)) {
                pool.shutdownNow();
            }
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }

        int requested = ids.size();
        int fail = failed.get();
        int ok = done.get() - fail;
        String status = statusOf(fail, ok);
        String message = "상세 " + ok + "편 보강, 감독 정보 없음 " + noDirector.get() + "편"
            + (errors.isEmpty() ? "" : " | 오류: " + String.join("; ", errors));
        logDAO.finish(logId, status, requested, 0, ok, fail, message);
        return new Result(logId, status, requested, 0, ok, fail, message);
    }

    /** 영화 한 편의 상세를 받아 저장한다. 저장한 감독 수를 돌려준다 */
    public int saveDetail(int movieId) throws TmdbException, SQLException {
        return storeDetail(tmdb.movieDetail(movieId), null);
    }

    /**
     * 받아 둔 상세 응답을 한 트랜잭션으로 저장한다. 저장한 감독 수를 돌려준다.
     * insertSource가 있으면 DB에 없던 영화를 그 출처(SEARCH)로 먼저 넣는다(BR-48)
     */
    public int storeDetail(TmdbMovieDetail detail, String insertSource) throws SQLException {
        int movieId = detail.getId();
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (insertSource != null) {
                    movieDAO.upsertBasic(conn, detail, insertSource);
                }
                movieDAO.updateDetail(conn, detail);
                int directors = personDAO.replaceCredits(conn, movieId, detail.getCredits());
                List<TmdbWatchProviders.Provider> kr = detail.getWatchProviders() == null
                    ? List.of() : detail.getWatchProviders().koreaFlatrate();
                providerDAO.replaceKoreaFlatrate(conn, movieId, kr);
                conn.commit();
                return directors;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    /** BR-47: 실패 0이면 SUCCESS, 성공한 요청이 하나도 없으면 FAILED, 그 밖은 PARTIAL */
    static String statusOf(int failed, int succeeded) {
        if (failed == 0) {
            return "SUCCESS";
        }
        return succeeded == 0 ? "FAILED" : "PARTIAL";
    }
}
