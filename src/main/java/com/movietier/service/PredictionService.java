//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.model.Prediction;

import java.sql.SQLException;

/** 나의 예상 티어 계산(FR-40). 계산 엔진은 다음 단계에서 붙인다 */
public class PredictionService {

    public Prediction predict(int userId, int movieId) throws SQLException {
        return Prediction.unavailable("NOT_READY", null);
    }
}
