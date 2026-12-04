# 개발 중 겪은 오류와 해결

실제로 겪은 오류만 날짜순으로 적는다. 형식: 상황 → 오류 메시지 → 원인 → 해결 → 확인.

## 1. 설계 문서의 Mermaid 다이어그램 렌더링 확인 실패 (2026-12-05)
- 상황: design.md의 Mermaid 다이어그램이 제대로 그려지는지 mermaid-cli(`npx @mermaid-js/mermaid-cli`)로 SVG를 만들어 확인했다.
- 오류: `Failed to launch the browser process ... No usable sandbox!`
- 원인: mermaid-cli가 내부에서 쓰는 Chromium이 서버(Ubuntu)의 사용자 네임스페이스 제한 때문에 샌드박스를 만들지 못했다. 다이어그램 문법 문제가 아니었다.
- 해결: puppeteer 설정 파일 `{"args":["--no-sandbox"]}`을 `-p` 옵션으로 넘겨 다시 실행했다.
- 확인: 다이어그램 4개 모두 SVG로 그려졌고, 출력에 "Syntax error"가 없었다.

## 2. 설정 파일을 셸에서 읽을 때 문법 오류 (2026-12-05)
- 상황: DB 접속 정보를 셸 환경변수로 쓰려고 설정 파일(movietier.env)을 `. movietier.env`로 읽었다.
- 오류: `movietier.env:3: parse error near '&'`
- 원인: `DB_URL=jdbc:mysql://...?serverTimezone=Asia/Seoul&characterEncoding=UTF-8` 값에 `&`가 따옴표 없이 들어 있어, 셸이 이를 백그라운드 실행 기호로 해석했다.
- 해결: 설정 파일을 셸 코드로 실행하지 않기로 했다. Java의 `AppConfig`는 줄마다 첫 번째 `=`를 기준으로 키와 값을 나누어 직접 파싱하고(값 안의 `&`, `=`는 그대로 유지), 셸 도구도 `while IFS='=' read -r k v` 방식으로 읽는다.
- 확인: `AppConfigTest`에서 `DB_URL=jdbc:mysql://h:1/db?x=1&y=2`가 그대로 읽히는지 검사해 통과했고, `/api/health`가 `{"db":"ok"}`를 돌려줬다.

## 3. 개발용 Tomcat 설정 복사 실패 (2026-12-05)
- 상황: Tomcat 설치본을 고치지 않으려고 `.run/tomcat`에 CATALINA_BASE를 만들며 설치본의 conf 파일을 복사했다.
- 오류: `cp: cannot stat '.../tomcat11/conf/catalina.policy': No such file or directory`
- 원인: 보안 관리자(Security Manager) 정책 파일 catalina.policy를 Tomcat 11에서는 배포하지 않는다(Tomcat 11은 Java Security Manager를 지원하지 않는다). 예전 버전 기준으로 복사 목록을 적은 것이 문제였다.
- 해결: `scripts/dev-tomcat.sh`의 복사 목록에서 catalina.policy를 뺐다.
- 확인: setup → deploy → start 후 `curl http://127.0.0.1:18480/api/health`가 200을 돌려줬다.

## 4. 본문 없는 로그아웃 요청이 415로 막힘 (2026-12-05)
- 상황: 회원 API를 curl로 확인하던 중 `curl -X POST /api/auth/logout`(본문 없음)을 보냈다.
- 오류: HTTP 415 `{"error":{"code":"UNSUPPORTED_MEDIA_TYPE","message":"요청 형식은 application/json 이어야 해요"}}`, 로그아웃이 되지 않아 다음 `/api/auth/me`가 여전히 사용자 정보를 돌려줬다.
- 원인: 다른 사이트의 폼 전송을 막으려고 "본문이 있는 POST/PUT/DELETE는 Content-Type이 application/json이어야 한다"는 검사를 `ApiServlet`에 넣었는데, 본문 유무를 `request.getContentLengthLong() != 0`으로 판단했다. Content-Length 헤더가 없으면 이 값은 0이 아니라 -1이라서, 본문이 없는 요청도 "본문 있음"으로 처리됐다.
- 해결: `getContentLengthLong() > 0`이거나 `Transfer-Encoding` 헤더가 있을 때만 본문이 있다고 보도록 고쳤다.
- 확인: 로그아웃 204 → `/api/auth/me`가 `null`, 비로그인 로그아웃은 401, `application/x-www-form-urlencoded` 폼 전송은 여전히 415.

## 5. 시연 데이터 도구 대신 수집 도구가 실행됨 (2026-12-05)
- 상황: 시연 데이터 생성 도구를 `mvn exec:java -Dexec.mainClass=com.movietier.tool.DemoSeedMain`으로 실행했다.
- 오류: 시연 데이터가 만들어지지 않고 수집 도구의 안내 문구 `사용법: genres | sample | initial | detail`만 출력됐다.
- 원인: pom.xml의 exec-maven-plugin `<configuration>`에 `<mainClass>com.movietier.tool.CollectMain</mainClass>`를 직접 적어 두었다. 플러그인 설정에 직접 쓴 값은 명령줄 `-Dexec.mainClass` 속성보다 우선해서, 명령줄 값이 무시됐다.
- 해결: `<configuration>`의 mainClass를 지우고 `<properties>`에 `<exec.mainClass>com.movietier.tool.CollectMain</exec.mainClass>`를 기본값으로 두었다. 속성 기본값은 명령줄 `-D` 값으로 덮어쓸 수 있다.
- 확인: `-Dexec.mainClass=...DemoSeedMain`은 테스트 사용자 20명을 만들었고, 옵션 없이 `mvn exec:java`를 실행하면 여전히 수집 도구가 실행됐다.

## 6. 온보딩에서 A칸에 놓은 포스터가 S칸에 저장됨 (2026-12-05)
- 상황: 온보딩 티어 보드에서 "아직 안 매긴 영화" 포스터를 마우스로 끌어 A칸 가운데에 놓았다(Playwright로 확인).
- 오류: 오류 메시지는 없었고 진행도도 1 늘었지만, `/api/me/tiers`를 보니 영화가 A가 아니라 S칸에 저장돼 있었다. 다시 해도 매번 S칸으로 들어갔다.
- 원인: dnd-kit의 기본 충돌 판정(`rectIntersection`)은 끌고 있는 포스터 사각형과 각 칸이 겹친 넓이로 놓을 칸을 고른다. 포스터는 작고 티어 칸은 가로로 길어서, 놓는 순간 포인터 위치와 다른 칸(맨 위 S칸)이 고른 결과로 나왔다.
- 해결: 포인터(마우스·손가락)가 들어가 있는 칸을 먼저 고르는 `pointerWithin`을 쓰고, 포인터가 없는 키보드 끌기에서만 겹친 넓이 판정을 쓰도록 `tierCollision`을 만들어 `DndContext`에 넘겼다(`frontend/src/components/TierDnd.tsx`).
- 확인: 풀 → A, 새로고침 후 A칸 유지, A → C, C → "안 봤어요"(티어 삭제)가 모두 서버 값과 일치했다. 412px 터치 끌기(S → D)도 D칸에 저장됐다.

## 7. 상세 화면에서 고른 티어 버튼이 선택되지 않은 것처럼 보임 (2026-12-05)
- 상황: 영화 상세의 "내 티어"에서 S 버튼을 눌렀다. 저장은 됐다(분포가 바로 바뀜).
- 오류: 눌린 S 버튼이 다른 버튼처럼 어두운 배경 그대로 보여서 무엇을 골랐는지 알 수 없었다.
- 원인: 선택된 버튼에 `tier-bg-S` 클래스를 붙였지만, 같은 요소의 `.tier-choice` 배경 규칙이 CSS 파일에서 더 뒤에 있어 같은 우선순위에서 이겼다. 처음엔 Bootstrap `.btn`의 hover 배경도 덮어썼다.
- 해결: `theme.scss`에 티어마다 `.tier-choice.selected.tier-bg-S` 같은 더 구체적인 규칙을 만들었다.
- 확인: Playwright에서 선택된 S 버튼의 계산된 배경색이 `rgb(255, 84, 104)`(S 색)로 나왔고 캡처에서도 구분됐다.

## 8. 휴대폰에서 관리자 수집 기록 표의 글자가 세로로 쪼개짐 (2026-12-05)
- 상황: 관리자 JSP를 React와 같은 테마 CSS로 바꾼 뒤 412px 화면에서 `/admin/collect`를 캡처했다.
- 오류: 표의 열이 좁아지면서 "상세 보강", "걸린 시간" 같은 글자가 한두 글자씩 세로로 줄바꿈돼 표를 읽을 수 없었다.
- 원인: 표는 `table-responsive`로 가로 스크롤이 가능했지만, 칸 안의 글자가 줄바꿈될 수 있어 브라우저가 스크롤 대신 열을 최대한 좁혔다.
- 해결: 표에 `text-nowrap`을 붙여 글자가 줄바꿈되지 않게 하고, 화면보다 넓으면 가로로 스크롤되게 했다.
- 확인: 412px 다시 캡처(`docs/screenshots/admin-collect-mobile.png`)에서 각 행이 한 줄로 나오고 오른쪽 열은 스크롤로 볼 수 있었다.

## 9. 없는 API 주소에 HTML 404가 나옴 (2026-12-05)
- 상황: 테스트 케이스 TC-90에서 `curl /api/nothing`의 응답을 jq로 읽었다.
- 오류: `jq: parse error: Invalid numeric literal at line 1, column 10`. 응답이 Tomcat 기본 HTML 오류 화면이었다.
- 원인: API Servlet들은 `/api/movies/*`처럼 각자 경로에만 매핑돼 있어, 어디에도 걸리지 않는 `/api/` 경로는 Tomcat이 HTML로 404를 냈다. 요구사항 EX-E18·NFR-09는 JSON 오류 형식이다.
- 해결: `/api/*`에 매핑한 `ApiNotFoundServlet`을 추가했다. Servlet 매핑은 더 긴 경로가 먼저 걸리므로 기존 API에는 영향이 없다.
- 확인: `/api/nothing` → 404 `{"error":{"code":"NOT_FOUND",...}}`, 기존 API TC 67개도 그대로 통과.

## 10. 관리자 화면 숫자 형식이 요청마다 다름 (2026-12-05)
- 상황: TC-81에서 curl로 받은 관리자 화면에 영화 수 `3,682편`이 있는지 확인했다.
- 오류: 브라우저 캡처에는 `3,681편`처럼 쉼표가 있었는데 curl 응답에는 `3682편`으로 쉼표가 없어 확인이 실패했다.
- 원인: JSTL `fmt:formatNumber`는 요청의 Accept-Language 헤더로 지역 형식을 정한다. 브라우저는 ko를 보내지만 curl은 보내지 않아 기본 형식이 쓰였다.
- 해결: `collect.jsp` 위쪽에 `<fmt:setLocale value="ko_KR"/>`를 넣어 항상 한국어 형식으로 그린다.
- 확인: curl 응답도 `3,682편`, TC-81 통과.

## 11. 비슷한 사용자가 없을 때 추천 화면이 비어 있음 (2026-12-05)
- 상황: TC-58에서 아무도 매기지 않은 영화 10편만 매긴 사용자로 `/api/recommendations`를 불렀다.
- 오류: 오류 응답은 아니었지만 `items`가 0편이고 대신 보여줄 목록이 없었다. 요구사항 EX-E12는 이때 "우리 평균 티어 상위 영화를 대신 보여준다"고 정했다.
- 원인: 설계와 구현 때 EX-E12의 이 부분을 빠뜨렸다.
- 해결: 장르·OTT 조건 없이 추천이 0편이면 `RecommendService`가 내가 아직 안 매긴 우리 평균 상위 12편을 `fallback`으로 주고, 추천 화면이 "대신 우리 평균 상위 영화"로 보여준다. 조건 때문에 0편인 경우는 조건을 바꾸라는 안내만 둔다.
- 확인: TC-58(API)과 UI-08(화면, `docs/screenshots/recommend-fallback-desktop.png`) 통과, 조건 때문에 0편인 TC-57은 fallback 없음.

## 12. TMDB 키가 없을 때 원인을 알 수 없는 안내 (2026-12-05)
- 상황: 예외 EX-E19(설정 누락) 테스트 케이스를 쓰면서 코드를 확인했다.
- 오류: 키가 없어도 TMDB 검색이 "영화 정보를 가져오지 못했어요. 잠시 후 다시 시도해 주세요"를 돌려줘, 기다려도 풀리지 않는 설정 문제를 알 수 없었다. 관리자 화면에도 경고가 없었다.
- 원인: TMDB 호출 실패를 모두 같은 502 문구로 바꿨다.
- 해결: 키 없음을 따로 표시하는 예외로 만들어 API가 "TMDB 설정이 없어요"를 돌려주게 했고, 관리자 화면은 경고를 보여주고 수집 버튼을 막는다.
- 확인: `scripts/tc-env.sh`로 키를 뺀 설정에서 TC-42(502 "TMDB 설정이 없어요"), TC-45(경고·버튼 막힘) 통과.
