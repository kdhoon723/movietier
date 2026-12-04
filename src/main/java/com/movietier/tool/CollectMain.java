//20241476-김도훈-(2026-12-05)
package com.movietier.tool;

import com.movietier.dao.GenreDAO;
import com.movietier.model.tmdb.TmdbGenreList;
import com.movietier.model.tmdb.TmdbMovie;
import com.movietier.model.tmdb.TmdbPage;
import com.movietier.service.TmdbApiService;

import java.util.Map;

/**
 * 수집 명령줄 도구. 환경변수 MOVIETIER_ENV가 설정 파일을 가리켜야 한다.
 * 실행: mvn -q compile exec:java -Dexec.args="명령"
 *   genres  장르 목록 저장
 *   sample  인기 영화 1페이지를 받아 파싱 결과 출력(연동 확인용)
 */
public class CollectMain {

    public static void main(String[] args) throws Exception {
        String command = args.length > 0 ? args[0] : "";
        switch (command) {
            case "genres" -> {
                TmdbGenreList list = new TmdbApiService().getGenres();
                int n = new GenreDAO().upsertAll(list.getGenres());
                System.out.println("장르 저장: " + n + "개");
            }
            case "sample" -> {
                TmdbPage page = new TmdbApiService().discover(
                    Map.of("sort_by", "popularity.desc", "vote_count.gte", "200"), 1);
                System.out.println("전체 " + page.getTotalResults() + "편, " + page.getTotalPages() + "페이지");
                for (TmdbMovie m : page.getResults()) {
                    System.out.println(m.getId() + "\t" + m.getTitle() + "\t" + m.getReleaseDate()
                        + "\t투표 " + m.getVoteCount() + "\t장르 " + m.getGenreIds());
                }
            }
            default -> {
                System.out.println("사용법: genres | sample");
                System.exit(1);
            }
        }
    }
}
