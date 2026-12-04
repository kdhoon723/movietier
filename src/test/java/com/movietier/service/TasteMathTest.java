//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.movietier.service.TasteMath.Neighbor;
import com.movietier.service.TasteMath.Similarity;
import com.movietier.util.TierScale;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * 계산 엔진(TasteMath)을 손으로 계산한 값과 비교한다.
 *
 * ───────── 손계산 예제: 사용자 4명(U, A, B, C), 영화 8편(m1~m8) ─────────
 * 점수(S=5 A=4 B=3 C=2 D=1, 빈칸은 평가 안 함)
 *
 *          m1  m2  m3  m4  m5  m6  m7  m8 | 평균 μ
 *     U     5   4   2   1   3   3   .   . | 18/6 = 3
 *     A     5   5   3   2   4   .   5   . | 24/6 = 4
 *     B     1   2   4   5   3   .   3   . | 18/6 = 3
 *     C     4   5   2   2   3   4   1   3 | 24/8 = 3
 *
 * ① 보정 점수 d = 점수 − 자기 평균
 *     U: m1 +2, m2 +1, m3 −1, m4 −2, m5 0, m6 0
 *     A: m1 +1, m2 +1, m3 −1, m4 −2, m5 0, m7 +1
 *     B: m1 −2, m2 −1, m3 +1, m4 +2, m5 0, m7 0
 *     C: m1 +1, m2 +2, m3 −1, m4 −1, m5 0, m6 +1, m7 −2, m8 0
 *
 * ② U와 A: 공통 m1~m5 (5편, 하한 5편 충족)
 *     내적 = 2·1 + 1·1 + (−1)(−1) + (−2)(−2) + 0·0 = 2 + 1 + 1 + 4 + 0 = 8
 *     Σd(U)² = 4 + 1 + 1 + 4 + 0 = 10,  Σd(A)² = 1 + 1 + 1 + 4 + 0 = 7
 *     sim = 8 / (√10 · √7) = 8 / √70 = 8 / 8.366600 = 0.956183
 *     sim′ = 0.956183 × 5/20 = 0.239046
 *     일치도 = round((0.956183 + 1) / 2 × 100) = round(97.809) = 98%
 *
 * ③ U와 B: 공통 m1~m5 (5편)
 *     내적 = 2(−2) + 1(−1) + (−1)(1) + (−2)(2) + 0 = −4 − 1 − 1 − 4 = −10
 *     Σd(U)² = 10,  Σd(B)² = 4 + 1 + 1 + 4 + 0 = 10
 *     sim = −10 / (√10 · √10) = −1.0,  sim′ = −1.0 × 5/20 = −0.25 → 0.1 이하라 이웃 아님
 *     일치도 = round((−1 + 1) / 2 × 100) = 0%
 *
 * ④ U와 C: 공통 m1~m6 (6편)
 *     내적 = 2·1 + 1·2 + (−1)(−1) + (−2)(−1) + 0·0 + 0·1 = 2 + 2 + 1 + 2 = 7
 *     Σd(U)² = 10,  Σd(C)² = 1 + 4 + 1 + 1 + 0 + 1 = 8
 *     sim = 7 / (√10 · √8) = 7 / √80 = 7 / 8.944272 = 0.782624
 *     sim′ = 0.782624 × 6/20 = 0.234787
 *     일치도 = round((0.782624 + 1) / 2 × 100) = round(89.131) = 89%
 *
 * ⑤ U의 m7 예상: m7을 평가한 A(sim′ 0.239046, d +1), B(sim′ −0.25 → 제외), C(sim′ 0.234787, d −2)
 *     이웃 가중 평균 = (0.239046·(+1) + 0.234787·(−2)) / (0.239046 + 0.234787)
 *                    = (0.239046 − 0.469574) / 0.473833 = −0.230528 / 0.473833 = −0.486517
 *     이웃 수 보정 계수 = n/(n+3) = 2/(2+3) = 0.4   (이웃 A, C 두 명)
 *     p = μ(U) + (−0.486517) × 0.4 = 3 − 0.194607 = 2.805393 → 2.5 이상 3.5 미만이라 B 티어
 *     (보정 전 식이었다면 3 − 0.486517 = 2.513483. 손계산은 소수 여섯째 자리에서 반올림한 중간값을 써서
 *      반올림 없이 계산한 값과 마지막 자리가 다를 수 있다. 테스트 허용 오차 0.0005 안이다)
 *
 * ⑥ U의 m8 예상: m8을 평가한 사람은 C 한 명 → 이웃 2명 미만이라 예상 불가(null)
 */
class TasteMathTest {

    private static final double EPS = 0.0005;

    private static final Map<Integer, Integer> U = Map.of(1, 5, 2, 4, 3, 2, 4, 1, 5, 3, 6, 3);
    private static final Map<Integer, Integer> A = Map.of(1, 5, 2, 5, 3, 3, 4, 2, 5, 4, 7, 5);
    private static final Map<Integer, Integer> B = Map.of(1, 1, 2, 2, 3, 4, 4, 5, 5, 3, 7, 3);
    private static final Map<Integer, Integer> C = Map.of(1, 4, 2, 5, 3, 2, 4, 2, 5, 3, 6, 4, 7, 1, 8, 3);

    @Test
    void 사용자_평균() {
        assertEquals(3.0, TasteMath.mean(U), EPS);
        assertEquals(4.0, TasteMath.mean(A), EPS);
        assertEquals(3.0, TasteMath.mean(B), EPS);
        assertEquals(3.0, TasteMath.mean(C), EPS);
    }

    @Test
    void 유사도와_축소_일치도() {
        Similarity ua = TasteMath.similarity(U, 3, A, 4);
        assertEquals(5, ua.common());
        assertEquals(0.956183, ua.sim(), EPS);
        assertEquals(0.239046, ua.shrunk(), EPS);
        assertEquals(98, ua.matchPercent());

        Similarity ub = TasteMath.similarity(U, 3, B, 3);
        assertEquals(-1.0, ub.sim(), EPS);
        assertEquals(-0.25, ub.shrunk(), EPS);
        assertEquals(0, ub.matchPercent());

        Similarity uc = TasteMath.similarity(U, 3, C, 3);
        assertEquals(6, uc.common());
        assertEquals(0.782624, uc.sim(), EPS);
        assertEquals(0.234787, uc.shrunk(), EPS);
        assertEquals(89, uc.matchPercent());
    }

    @Test
    void 유사도는_순서와_무관() {
        assertEquals(TasteMath.similarity(U, 3, C, 3).sim(), TasteMath.similarity(C, 3, U, 3).sim(), 1e-12);
    }

    @Test
    void 예상_점수_m7() {
        List<Neighbor> candidates = new ArrayList<>();
        candidates.add(new Neighbor(1, TasteMath.similarity(U, 3, A, 4).shrunk(), 5 - 4.0));
        candidates.add(new Neighbor(2, TasteMath.similarity(U, 3, B, 3).shrunk(), 3 - 3.0));
        candidates.add(new Neighbor(3, TasteMath.similarity(U, 3, C, 3).shrunk(), 1 - 3.0));
        List<Neighbor> neighbors = TasteMath.selectNeighbors(candidates);
        assertEquals(2, neighbors.size(), "B는 sim′ ≤ 0.1이라 빠진다");
        assertEquals(1, neighbors.get(0).userId(), "sim′가 큰 A가 먼저");

        Double p = TasteMath.predict(3.0, neighbors);
        assertNotNull(p);
        assertEquals(2.805393, p, EPS);
        assertEquals("B", TierScale.tierOfAverage(p));
    }

    @Test
    void 이웃이_한_명이면_예상_불가_m8() {
        List<Neighbor> neighbors = TasteMath.selectNeighbors(
            List.of(new Neighbor(3, TasteMath.similarity(U, 3, C, 3).shrunk(), 3 - 3.0)));
        assertNull(TasteMath.predict(3.0, neighbors));
    }

    @Test
    void 공통_평가가_5편_미만이면_비교_불가() {
        Map<Integer, Integer> four = Map.of(1, 5, 2, 4, 3, 2, 4, 1, 9, 5);
        assertNull(TasteMath.similarity(U, 3, four, TasteMath.mean(four)));
    }

    @Test
    void 한쪽_보정_점수가_모두_0이면_유사도_0() {
        Map<Integer, Integer> flat = Map.of(1, 3, 2, 3, 3, 3, 4, 3, 5, 3);
        Similarity s = TasteMath.similarity(U, 3, flat, 3);
        assertEquals(0.0, s.sim(), EPS);
    }

    @Test
    void 공통_20편_이상이면_축소하지_않음() {
        assertEquals(0.8, TasteMath.shrink(0.8, 20), EPS);
        assertEquals(0.8, TasteMath.shrink(0.8, 35), EPS);
        assertEquals(0.4, TasteMath.shrink(0.8, 10), EPS);
    }

    @Test
    void 이웃_수_보정_계수() {
        assertEquals(0.4, TasteMath.shrinkFactor(2), EPS);
        assertEquals(0.7, TasteMath.shrinkFactor(7), EPS);
        assertEquals(20.0 / 23, TasteMath.shrinkFactor(20), EPS);
    }

    @Test
    void 이웃이_두_명이면_의견이_40퍼센트만_반영된다() {
        // 내 평균 3.5, 이웃 두 명 모두 자기 기준보다 +1.5 → 보정 전 5.0(S), 보정 후 3.5 + 1.5×0.4 = 4.1(A)
        List<Neighbor> two = List.of(new Neighbor(1, 0.3, 1.5), new Neighbor(2, 0.2, 1.5));
        assertEquals(4.1, TasteMath.predict(3.5, two), EPS);
        assertEquals("A", TierScale.tierOfAverage(TasteMath.predict(3.5, two)));
    }

    @Test
    void 예상_점수는_1에서_5_사이로_자른다() {
        List<Neighbor> high = List.of(new Neighbor(1, 0.5, 2.5), new Neighbor(2, 0.5, 2.5));
        assertEquals(5.0, TasteMath.predict(4.5, high), EPS);
        List<Neighbor> low = List.of(new Neighbor(1, 0.5, -3), new Neighbor(2, 0.5, -3));
        assertEquals(1.0, TasteMath.predict(1.5, low), EPS);
    }

    @Test
    void 티어_변환() {
        assertEquals(5, TierScale.scoreOf("S"));
        assertEquals(1, TierScale.scoreOf("d"));
        assertEquals("A", TierScale.letterOf(4));
        assertEquals("S", TierScale.tierOfAverage(4.5));
        assertEquals("A", TierScale.tierOfAverage(4.49));
        assertEquals("B", TierScale.tierOfAverage(2.5));
        assertEquals("C", TierScale.tierOfAverage(2.49));
        assertEquals("D", TierScale.tierOfAverage(1.49));
    }
}
