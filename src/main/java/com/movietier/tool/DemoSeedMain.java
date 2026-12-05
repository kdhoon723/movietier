//20241476-김도훈-(2026-12-05)
package com.movietier.tool;

import com.movietier.service.DemoDataService;
import com.movietier.service.DemoDataService.SeededUser;

import java.util.List;
import java.util.Map;

/**
 * 시연 데이터 생성 도구(FR-50): 1차 20명(없을 때만) + 2차 105명. 환경변수 MOVIETIER_ENV가 설정 파일을 가리켜야 한다.
 * 실행: mvn -q compile exec:java -Dexec.mainClass=com.movietier.tool.DemoSeedMain
 */
public class DemoSeedMain {

    public static void main(String[] args) throws Exception {
        DemoDataService service = new DemoDataService();
        List<SeededUser> users = service.seed();
        int total = 0;
        for (SeededUser u : users) {
            total += u.tierCount();
            System.out.printf("%-18s %-10s %-8s 티어 %3d편, %s%n", u.username(), u.displayName(), u.group(),
                u.tierCount(), Double.isNaN(u.mean()) ? "이미 있어 그대로 둠" : String.format("평균 %.2f", u.mean()));
        }
        System.out.println("테스트 사용자 " + users.size() + "명, 티어 " + total + "건");
        Map<String, double[]> report = service.groupMatchReport(users);
        System.out.printf("같은 그룹 평균 일치도 %.1f%% (%d쌍), 다른 그룹 평균 일치도 %.1f%% (%d쌍), 비교 불가 %d쌍%n",
            report.get("within")[0], (int) report.get("within")[1],
            report.get("between")[0], (int) report.get("between")[1],
            (int) report.get("skipped")[0]);
    }
}
