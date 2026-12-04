//20241476-김도훈-(2026-12-05)
package com.movietier.dao;

import com.movietier.model.tmdb.TmdbCredits;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.List;

/** people, movie_credits 테이블: 감독과 주요 출연 */
public class PersonDAO {

    /** 주요 출연으로 저장할 인원(credits.cast의 order 앞쪽 5명, BR-44) */
    public static final int MAIN_CAST = 5;

    /**
     * 영화의 감독(job = Director)과 주요 출연을 다시 저장한다.
     * 호출하는 쪽의 연결(트랜잭션)을 그대로 쓴다.
     * @return 저장한 감독 수
     */
    public int replaceCredits(Connection conn, int movieId, TmdbCredits credits) throws SQLException {
        List<TmdbCredits.Crew> directors = credits == null ? List.of()
            : credits.getCrew().stream().filter(c -> "Director".equals(c.getJob())).toList();
        List<TmdbCredits.Cast> cast = credits == null ? List.of()
            : credits.getCast().stream()
                .sorted(Comparator.comparingInt(TmdbCredits.Cast::getOrder))
                .limit(MAIN_CAST)
                .toList();

        try (PreparedStatement pstmt = conn.prepareStatement("DELETE FROM movie_credits WHERE movie_id = ?")) {
            pstmt.setInt(1, movieId);
            pstmt.executeUpdate();
        }

        String personSql = "INSERT INTO people (id, name, profile_path) VALUES (?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE name = VALUES(name), profile_path = VALUES(profile_path)";
        String creditSql = "INSERT IGNORE INTO movie_credits (movie_id, person_id, role, cast_order) "
            + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement person = conn.prepareStatement(personSql);
             PreparedStatement credit = conn.prepareStatement(creditSql)) {
            for (TmdbCredits.Crew d : directors) {
                addPerson(person, d.getId(), d.getName(), d.getProfilePath());
                addCredit(credit, movieId, d.getId(), "DIRECTOR", null);
            }
            for (TmdbCredits.Cast c : cast) {
                addPerson(person, c.getId(), c.getName(), c.getProfilePath());
                addCredit(credit, movieId, c.getId(), "CAST", c.getOrder());
            }
            person.executeBatch();
            credit.executeBatch();
        }
        return directors.size();
    }

    private static void addPerson(PreparedStatement pstmt, int id, String name, String profilePath)
            throws SQLException {
        pstmt.setInt(1, id);
        pstmt.setString(2, name == null || name.isBlank() ? "(이름 없음)" : name);
        pstmt.setString(3, profilePath == null || profilePath.isBlank() ? null : profilePath);
        pstmt.addBatch();
    }

    private static void addCredit(PreparedStatement pstmt, int movieId, int personId, String role, Integer order)
            throws SQLException {
        pstmt.setInt(1, movieId);
        pstmt.setInt(2, personId);
        pstmt.setString(3, role);
        if (order == null) {
            pstmt.setNull(4, java.sql.Types.TINYINT);
        } else {
            pstmt.setInt(4, Math.min(order, 127));
        }
        pstmt.addBatch();
    }
}
