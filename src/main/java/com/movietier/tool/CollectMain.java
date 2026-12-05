//20241476-김도훈-(2026-12-05)
package com.movietier.tool;

import com.movietier.dao.GenreDAO;
import com.movietier.model.tmdb.TmdbGenreList;
import com.movietier.model.tmdb.TmdbMovie;
import com.movietier.model.tmdb.TmdbPage;
import com.movietier.service.CollectService;
import com.movietier.service.TmdbApiService;

import java.util.Map;

/**
 * 수집 명령줄 도구. 환경변수 MOVIETIER_ENV가 설정 파일을 가리켜야 한다.
 * 실행: mvn -q compile exec:java -Dexec.args="명령"
 *   genres  장르 목록 저장
 *   sample  인기 영화 1페이지를 받아 파싱 결과 출력(연동 확인용)
 *   initial 초기 목록 수집(인기·평점 상위·한국 영화·트렌딩)
 *   detail  상세를 아직 받지 않은 영화의 감독·출연·국내 OTT·IMDb ID 보강
 *   wellknown TMDB 투표 1,000표 이상 영화 중 없는 것 추가 + 상세 보강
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
            case "initial" -> print(new CollectService().collectInitialList(null));
            case "detail" -> print(new CollectService().collectDetails(null));
            case "wellknown" -> print(new CollectService().collectWellKnown(null));
            default -> {
                System.out.println("사용법: genres | sample | initial | detail | wellknown");
                System.exit(1);
            }
        }
    }

    private static void print(CollectService.Result r) {
        System.out.println("수집 기록 #" + r.logId() + " " + r.status()
            + " | 받은 " + r.requested() + "편, 신규 " + r.inserted() + ", 갱신 " + r.updated()
            + ", 실패 " + r.failed());
        System.out.println(r.message());
        if (!"SUCCESS".equals(r.status())) {
            System.exit(2);
        }
    }
}
