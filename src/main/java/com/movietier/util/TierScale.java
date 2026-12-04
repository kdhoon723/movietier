//20241476-김도훈-(2026-12-05)
package com.movietier.util;

/**
 * 티어와 점수 변환(BR-01~03). S=5, A=4, B=3, C=2, D=1.
 * 평균 점수는 4.5 이상 S, 3.5 이상 A, 2.5 이상 B, 1.5 이상 C, 그 밖은 D.
 */
public final class TierScale {

    public static final String[] LETTERS = {"S", "A", "B", "C", "D"};

    private TierScale() {
    }

    /** "A" → 4. 잘못된 값이면 400 */
    public static int scoreOf(String letter) {
        if (letter != null) {
            switch (letter.trim().toUpperCase()) {
                case "S": return 5;
                case "A": return 4;
                case "B": return 3;
                case "C": return 2;
                case "D": return 1;
                default: break;
            }
        }
        throw ApiException.badRequest("티어는 S, A, B, C, D 중 하나여야 해요");
    }

    /** 4 → "A" */
    public static String letterOf(int score) {
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("점수 범위 밖: " + score);
        }
        return LETTERS[5 - score];
    }

    /** 평균 점수를 반올림 구간으로 티어 글자로 바꾼다 */
    public static String tierOfAverage(double average) {
        if (average >= 4.5) {
            return "S";
        }
        if (average >= 3.5) {
            return "A";
        }
        if (average >= 2.5) {
            return "B";
        }
        if (average >= 1.5) {
            return "C";
        }
        return "D";
    }

    /** 소수 첫째 자리 반올림(화면 표시용) */
    public static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
