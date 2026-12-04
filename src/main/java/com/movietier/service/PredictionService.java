//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.model.Prediction;
import com.movietier.util.TierScale;

import java.sql.SQLException;

/** 나의 예상 티어(FR-40, BR-16~18) */
public class PredictionService {

    public Prediction predict(int userId, int movieId) throws SQLException {
        return predict(TasteEngine.load(), userId, movieId);
    }

    /** 이미 만든 엔진으로 계산. 내 평가 10편 미만, 이웃 2명 미만이면 이유와 함께 unavailable */
    public Prediction predict(TasteEngine engine, int userId, int movieId) {
        int mine = engine.ratedCount(userId);
        if (mine < TierService.GOAL) {
            return Prediction.unavailable("NOT_ENOUGH_TIERS", mine);
        }
        TasteEngine.Estimate e = engine.estimate(userId, movieId);
        if (e.score() == null) {
            return new Prediction(false, null, null, e.neighborCount(), "NOT_ENOUGH_NEIGHBORS", mine);
        }
        return new Prediction(true, TierScale.round1(e.score()), TierScale.tierOfAverage(e.score()),
            e.neighborCount(), null, mine);
    }
}
