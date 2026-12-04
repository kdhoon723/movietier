//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.movietier.model.tmdb.TmdbGenreList;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** EX-E08: 가짜 TMDB 서버로 429·5xx·시간 초과 때의 재시도 규칙을 확인한다 */
class TmdbRetryTest {

    private static final String GENRES = "{\"genres\":[{\"id\":28,\"name\":\"액션\"}]}";

    /** 응답 하나: 상태 코드, Retry-After 헤더(없으면 null), 응답 전 지연(ms) */
    private record Reply(int status, String retryAfter, long delayMs) {
    }

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();

    /** 정해 둔 응답을 차례로 돌려주는 서버를 띄우고 TmdbApiService를 만든다 */
    private TmdbApiService start(Duration timeout, Reply... replies) throws IOException {
        Deque<Reply> queue = new ArrayDeque<>(List.of(replies));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            Reply reply = queue.isEmpty() ? new Reply(200, null, 0) : queue.poll();
            try {
                Thread.sleep(reply.delayMs());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (reply.retryAfter() != null) {
                exchange.getResponseHeaders().add("Retry-After", reply.retryAfter());
            }
            byte[] body = (reply.status() == 200 ? GENRES : "{}").getBytes(StandardCharsets.UTF_8);
            try {
                exchange.sendResponseHeaders(reply.status(), body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            } catch (IOException e) {
                // 클라이언트가 시간 초과로 먼저 끊은 경우
            }
        });
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        return new TmdbApiService(base, timeout, () -> "test-key");
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void 한도_초과_429면_Retry_After만큼_기다려_한_번_더_보낸다() throws Exception {
        TmdbApiService tmdb = start(Duration.ofSeconds(2), new Reply(429, "1", 0), new Reply(200, null, 0));
        long started = System.nanoTime();
        TmdbGenreList list = tmdb.getGenres();
        long waitedMs = (System.nanoTime() - started) / 1_000_000;
        assertEquals("액션", list.getGenres().get(0).getName());
        assertEquals(2, calls.get());
        assertTrue(waitedMs >= 1000, "Retry-After 1초를 기다려야 한다: " + waitedMs + "ms");
    }

    @Test
    void 두_번_모두_429면_실패로_알린다() throws Exception {
        TmdbApiService tmdb = start(Duration.ofSeconds(2), new Reply(429, "1", 0), new Reply(429, "1", 0));
        TmdbApiService.TmdbException e = assertThrows(TmdbApiService.TmdbException.class, tmdb::getGenres);
        assertEquals(429, e.getStatus());
        assertEquals(2, calls.get());
    }

    @Test
    void 서버_오류_5xx는_한_번_더_보낸다() throws Exception {
        TmdbApiService tmdb = start(Duration.ofSeconds(2), new Reply(503, null, 0), new Reply(200, null, 0));
        assertEquals(1, tmdb.getGenres().getGenres().size());
        assertEquals(2, calls.get());
    }

    @Test
    void 시간_초과가_두_번이면_시간_초과로_실패한다() throws Exception {
        TmdbApiService tmdb = start(Duration.ofMillis(300), new Reply(200, null, 1500), new Reply(200, null, 1500));
        TmdbApiService.TmdbException e = assertThrows(TmdbApiService.TmdbException.class, tmdb::getGenres);
        assertTrue(e.getMessage().contains("시간 초과"), e.getMessage());
        assertEquals(0, e.getStatus());
    }

    @Test
    void 키가_틀린_401은_다시_보내지_않는다() throws Exception {
        TmdbApiService tmdb = start(Duration.ofSeconds(2), new Reply(401, null, 0));
        TmdbApiService.TmdbException e = assertThrows(TmdbApiService.TmdbException.class, tmdb::getGenres);
        assertEquals(401, e.getStatus());
        assertEquals(1, calls.get());
    }

    @Test
    void 키가_없으면_요청하지_않고_설정_없음으로_실패한다() throws Exception {
        start(Duration.ofSeconds(2));
        TmdbApiService tmdb = new TmdbApiService("http://127.0.0.1:" + server.getAddress().getPort(),
            Duration.ofSeconds(2), () -> null);
        TmdbApiService.TmdbException e = assertThrows(TmdbApiService.TmdbException.class, tmdb::getGenres);
        assertTrue(e.getMessage().contains("TMDB 설정이 없어요"));
        assertEquals(0, calls.get());
    }
}
