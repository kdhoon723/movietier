<!-- 20241476-김도훈-(2026-12-05) -->
# 구현보고서 자료 (JSP_외부API_웹서비스_구현보고서_양식 항목 순서)

보고서 양식의 칸을 채울 자료다. 숫자는 2026-12-05에 운영 DB, 테스트 실행 결과, 실제 API 호출로 확인한 값이다. 그림 파일은 모두 이 폴더(`docs/report/`)에 있고, 칸별 위치는 맨 아래 "그림 넣을 위치" 표에 정리했다.

## 기본 정보

| 항목 | 내용 |
|---|---|
| 프로젝트명 | MovieTier (영화 티어 평가·취향 기반 추천 웹 서비스) |
| 학번 / 이름 | 20241476 / 김도훈 |
| 개발 주제 | 본 영화를 S~D 티어로 매기면, 취향이 비슷한 사용자의 평가로 아직 안 본 영화의 예상 티어와 추천을 보여주는 서비스 |
| 외부 API | TMDB API v3(영화·인물·국내 OTT), MDBList API(IMDb·로튼토마토 점수) |
| 개발 환경 | Java 21 / Apache Tomcat 11.0 / Maven 3.9 / MySQL 8.4 (+ React 19, TypeScript) |
| GitHub URL | https://github.com/kdhoon723/movietier |
| 서비스 주소 | https://movietier.kdhoon.me |

## 1.2 서비스 주요 기능

| 번호 | 기능명 | 기능 설명 |
|---|---|---|
| 1 | 티어 매기기(온보딩·내 티어표) | 영화 포스터를 S·A·B·C·D 칸에 끌어 놓거나 눌러서 티어를 매긴다. 가입 직후 MovieTier에서 많이 매긴 영화 30편을 보여주고, 10편을 매기면 예상 티어와 추천이 열린다. |
| 2 | 나에게 맞는 예상 티어 | 사람마다 다른 채점 기준(평균)을 빼고 취향이 비슷한 사용자를 찾아, 그 사람들의 평가로 아직 안 본 영화의 예상 티어와 근거 인원("비슷한 8명 기준")을 보여준다. |
| 3 | 취향 기반 추천과 OTT 필터 | 비슷한 사용자들이 좋게 본 영화를 예상 점수순으로 최대 30편 추천하고, 장르와 국내 정액제 OTT(넷플릭스, 티빙 등)로 거를 수 있다. |
| 4 | 영화 탐색과 상세 정보 | TMDB에서 수집한 영화 6,699편을 제목·인물로 검색하고 장르·연대·언어로 걸러 정렬한다. 상세 화면에는 우리 평균·나의 예상·외부 평점(IMDb, 로튼토마토) 세 점수와 국내 OTT가 나온다. |
| 5 | 취향 비교·공유와 관리자 수집 | 다른 사용자와의 취향 일치도(%)와 티어표를 보고, 내 티어표를 링크나 PNG 이미지로 공유한다. 관리자는 JSP 화면에서 TMDB 최신 영화 수집을 실행하고 수집 기록을 본다. |

## 2.1 개발 환경

| 구분 | 사용 기술 |
|---|---|
| 개발 언어 | Java 21 (OpenJDK 21.0.10, 컴파일 대상 17), TypeScript 7 (프론트엔드) |
| 웹 기술 | Servlet 6.1, JSP 4.0, JSTL 3.0 (Jakarta EE). 사용자 화면은 React 19 SPA(React Router 8, Vite 8 빌드), 관리자 수집 화면은 JSP |
| 개발 도구 | VS Code, Claude Code(생성형 AI), 터미널(Maven·npm), Playwright(브라우저 확인) |
| 웹 서버 | Apache Tomcat 11.0.29 |
| 프로젝트 관리 | Maven 3.9.16 (war 패키징, `mvn package` 때 npm 빌드 결과를 WAR에 포함), Git·GitHub |
| 데이터베이스 | MySQL 8.4.13 (Docker 컨테이너), JDBC 드라이버 mysql-connector-j 9.3.0 |
| UI 프레임워크 | Bootstrap 5.3 + Sass로 만든 자체 다크 테마(React 화면과 JSP 화면이 같은 CSS 사용), 드래그는 dnd-kit 6.3 |
| JSON 라이브러리 | Gson 2.11.0 (외부 API 응답 파싱, 서버 JSON 응답 생성) |
| 기타 | jBCrypt 0.4(비밀번호 해시), JUnit 5.11(단위 테스트), html-to-image(티어표 PNG), Node.js 22·npm 10(프론트 빌드), Cloudflare 터널(공개 주소 https), systemd 사용자 서비스(운영 실행) |

## 2.3 프로젝트 구조 (패키지 / 클래스 역할)

| 패키지 / 클래스 | 역할 |
|---|---|
| Controller (Servlet) `com.movietier.controller` | 요청을 받아 로그인·입력을 확인하고 Service를 불러 결과를 JSON 또는 JSP로 돌려준다. `ApiServlet`(공통: JSON 읽기·쓰기, 오류 형식 `{"error":{code,message}}`), `AuthServlet`(가입·로그인·로그아웃), `MovieServlet`(탐색·상세·외부 정보·TMDB 검색), `TierServlet`(티어 저장·삭제, 온보딩, 내 티어표), `RecommendServlet`(추천·취향 분석), `UserServlet`(사용자 목록·다른 사람 티어표), `AdminCollectServlet`(관리자 수집 화면, JSP로 forward), `HealthServlet`, `ApiNotFoundServlet`(없는 API 주소 → JSON 404). 9개 |
| Model (Java 클래스) `com.movietier.model` | 화면과 DB 사이에서 쓰는 데이터 클래스. `User`, `MovieSummary`, `MovieDetail`, `TierBoard`, `Prediction`, `CollectLog`, `AdminStats` 등 17개. 하위 패키지 `model.tmdb`(TMDB JSON 매핑 8개: `TmdbMovie`, `TmdbMovieDetail`, `TmdbCredits`, `TmdbWatchProviders` 등), `model.mdblist`(`MdbListMovie`) |
| DAO `com.movietier.dao` | JDBC와 PreparedStatement로 SQL을 실행한다. `MovieDAO`(영화 저장·검색·필터), `TierDAO`(티어 저장·집계·온보딩 후보), `UserDAO`, `GenreDAO`, `PersonDAO`, `WatchProviderDAO`, `ExternalRatingDAO`, `CollectLogDAO`(수집 기록, 동시 실행 방지), `StatsDAO`(관리자 통계). 9개 |
| Service `com.movietier.service` | 업무 규칙과 계산, 외부 API 연동. `TmdbApiService`·`MdbListApiService`(외부 API 호출·재시도·Gson 파싱), `CollectService`(초기·최신·유명 영화 보충 수집, 상세 보강), `TierService`, `MovieService`, `ExternalInfoService`(OTT·외부 평점 캐시), `PredictionService`, `RecommendService`, `TasteService`(취향 분석), `TasteEngine`·`TasteMath`(유사도·예상 점수·일치도 계산), `AuthService`, `DemoDataService`·`DemoCrowd`(시연 데이터). 14개 |
| JSP `src/main/webapp/WEB-INF/views/admin` | `collect.jsp`: 관리자 수집 화면. 통계 카드와 수집 기록 표를 서버에서 그린다(JSTL `c:forEach`, `fmt:formatNumber`, CSRF 토큰 hidden 필드). `error403.jsp`: 관리자가 아닐 때 |
| React 화면 `frontend/src` | `pages/`(화면 파일 13개: 홈, 탐색, 영화 상세, 온보딩, 추천, 내 티어(`MePage`와 티어표·취향 분석 탭 `MyTiersTab`·`TasteTab`), 다른 사람 티어표, 사용자 목록, 로그인, 가입, 404), `components/`(티어 보드 `TierDnd`, 아직 안 매긴 영화 목록 `UnratedPool`, `MovieCard`, `Distribution` 등 14개), `hooks/`(`useAsync`, `useUnrated`, `useMediaQuery`), `api/`(`client.ts`: fetch로 `/api/*` 호출, `types.ts`: 응답 타입) |
| 기타 | `filter/`(`EncodingFilter`: UTF-8, `SpaFallbackFilter`: React 주소를 index.html로), `util/`(`DBUtil`, `AppConfig`: 설정 파일에서 키 읽기, `JsonUtil`, `TierScale`: S~D ↔ 5~1), `tool/`(`CollectMain`: 초기 수집, `DemoSeedMain`: 시연 데이터. `mvn exec:java`로 실행) |

## 3.1 API 조사

| 항목 | TMDB | MDBList |
|---|---|---|
| API 명칭 | The Movie Database API v3 | MDBList API |
| 제공 기관 | TMDB (themoviedb.org) | MDBList (mdblist.com) |
| 공식 사이트 | https://www.themoviedb.org | https://mdblist.com |
| API 문서 URL | https://developer.themoviedb.org/reference | https://api.mdblist.com/docs |
| 제공 데이터 | 영화 목록(discover, top_rated, trending), 영화 상세(제목·개봉일·장르·러닝타임·IMDb ID·포스터 경로·줄거리), 출연·감독(credits), 국가별 시청 가능 OTT(watch/providers, JustWatch 데이터), 인물 검색, 장르 목록 | TMDB id로 조회한 영화의 IMDb 평점·투표 수, 로튼토마토 평론가(tomatoes)·관객(popcorn) 점수 |
| 데이터 형식 | JSON | JSON |
| 인증 방식 | API Key (쿼리 파라미터 `api_key`) | API Key (쿼리 파라미터 `apikey`) |
| 사용량 제한 | 초당 약 50건 수준(서버는 초당 20건 이하로 조절) | 하루 1,000건(응답 헤더 `x-ratelimit-limit`), DB 캐시로 절약 |
| 이 서비스에서 쓰는 요청 | `genre/movie/list`, `discover/movie`, `movie/top_rated`, `trending/movie/week`, `movie/{id}?append_to_response=credits,watch/providers`, `search/movie`, `search/person`, `person/{id}` | `GET /tmdb/movie/{tmdbId}` |

키는 저장소에 넣지 않고, 서버의 설정 파일(환경변수 `MOVIETIER_ENV`가 가리키는 파일)에서 `AppConfig`가 읽는다. 저장소에는 값이 빈 `.env.example`만 있다.

## 3.2 API 요청 및 응답

그림: `api-request-code.png`(요청 코드), `json-response.png`(실제 응답).

요청 코드 설명(`TmdbApiService`, 82~169줄):
- `movieDetail(id)`는 `/movie/{id}`에 `append_to_response=credits,watch/providers`를 붙여 상세·출연진·OTT를 한 번의 요청으로 받는다.
- `getBody()`는 기본 주소 + 경로 + `language=ko-KR` + 파라미터(URL 인코딩) + `api_key`로 URL을 만들고, `java.net.http.HttpClient`로 GET 요청을 보낸다(시간 제한 5초, `Accept: application/json`).
- 응답이 200이면 본문 문자열을 돌려준다. 429(한도 초과)면 `Retry-After` 헤더만큼(1~10초) 기다려 한 번 더, 5xx·시간 초과·연결 오류면 1초 뒤 한 번 더 시도한다. 두 번째도 실패하면 `TmdbException`을 던진다. 키가 없으면 요청하지 않고 "TMDB 설정이 없어요" 예외를 던진다.
- `throttle()`이 모든 스레드의 요청 간격을 50ms 이상으로 맞춰 초당 20건을 넘지 않게 한다.

응답: 기생충(496243) 상세를 2026-12-05에 실제로 호출한 결과, HTTP 200, JSON. 그림에는 이 서비스가 쓰는 필드만 남겼다(장르 `{id, name}` 목록, `credits.cast`·`credits.crew`, `watch/providers.results.KR.flatrate`).

## 3.3 JSON 데이터 파싱

그림: `parse-code.png`(파싱 코드), `parse-result.png`(실행 결과).

파싱 코드 설명:
- `TmdbApiService.get()`(105~113줄)이 응답 문자열을 `JsonUtil.API_GSON.fromJson(body, type)`으로 지정한 클래스 객체로 바꾼다. JSON 구조가 예상과 달라 Gson이 실패하면 "JSON 파싱 실패" 예외로 바꿔 호출한 쪽이 처리하게 한다.
- `TmdbMovieDetail`은 JSON 키와 같은 이름의 필드를 두고, 이름이 다른 키는 `@SerializedName`으로 연결한다(`imdb_id` → `imdbId`, `watch/providers` → `watchProviders`). 중첩 객체(`credits`, `watch/providers`)는 별도 클래스(`TmdbCredits`, `TmdbWatchProviders`)로 받는다.
- `TmdbWatchProviders.koreaFlatrate()`는 국가별 결과 Map에서 `KR`의 정액제(`flatrate`) 목록만 꺼내고, 한국 정보가 없으면 빈 목록을 돌려준다.
- 파싱한 객체는 `CollectService.storeDetail()`이 `movies`, `movie_genres`, `people`·`movie_credits`(감독, 출연 상위 5명), `movie_watch_providers` 테이블에 나눠 저장한다.
- MDBList는 `MdbListMovie`(`ratings` 배열의 `source`가 `imdb`·`tomatoes`·`popcorn`인 항목)로 같은 방식으로 파싱해 `external_ratings`에 저장한다.

파싱 결과: 프로젝트의 `TmdbApiService.movieDetail(496243)`을 실제로 실행해 Gson이 채운 객체의 값을 출력했다. 제목 기생충, 개봉 2019-05-30, 131분, IMDb tt6751668, 장르 [35:코미디, 53:스릴러, 18:드라마], 감독 [봉준호], 출연 상위 3명, 국내 정액제 OTT [8:Netflix, 97:Watcha, 1796:Netflix Standard with Ads, 1883:TVING]. 같은 파싱은 단위 테스트 `TmdbParsingTest`(저장해 둔 실제 응답 샘플)로도 확인한다.

## 4.1 데이터베이스 및 테이블 설계

그림: `erd.png`. DB 이름 `movietier`, 문자셋 utf8mb4, 테이블 11개(스키마 `db/schema.sql`). 행 수는 2026-12-05 운영 DB 기준.

| 테이블명 | 주요 필드 | 저장 데이터 |
|---|---|---|
| users | id(PK), username(UNIQUE), password_hash(BCrypt), display_name, role(USER/ADMIN), is_demo | 회원과 관리자, 테스트 사용자 125명(128행) |
| movies | id(PK, TMDB id), title, original_title, original_language, release_date, release_year, overview, poster_path, runtime, popularity, vote_average, vote_count, imdb_id, source(COLLECT/SEARCH), detail_fetched_at, providers_fetched_at | TMDB에서 수집한 영화(6,699편, 한국어 1,002편) |
| genres | id(PK, TMDB), name | TMDB 장르 19개 |
| movie_genres | movie_id(PK,FK), genre_id(PK,FK) | 영화-장르 연결(17,421행) |
| people | id(PK, TMDB), name, profile_path | 감독·배우(16,015명) |
| movie_credits | movie_id(PK,FK), person_id(PK,FK), role(PK, DIRECTOR/CAST), cast_order | 영화-인물 연결(40,542행), 감독 있는 영화 99.9% |
| tiers | user_id(PK,FK), movie_id(PK,FK), score(1~5, CHECK), created_at, updated_at | 사용자가 매긴 티어(S=5 … D=1). 기본키 때문에 한 사람은 영화 하나에 티어 하나(15,583건) |
| watch_providers | id(PK, TMDB), name, logo_path | OTT 제공처 18곳 |
| movie_watch_providers | movie_id(PK,FK), provider_id(PK,FK), display_priority | 영화별 국내 정액제 OTT(7,829행, OTT 정보가 있는 영화 3,952편). 7일 캐시 |
| external_ratings | movie_id(PK,FK), status(OK/NOT_FOUND/ERROR), imdb_rating, imdb_votes, rt_critic, rt_audience, fetched_at | MDBList 외부 평점 캐시(성공 7일, 없음 30일, 오류 1시간) |
| collect_logs | id(PK), job_type(INITIAL_LIST/DETAIL/LATEST/WELL_KNOWN), status(RUNNING/SUCCESS/PARTIAL/FAILED), requested·inserted·updated·failed_count, message, triggered_by(FK), started_at, finished_at | 수집 실행 기록(41건) |

## 5. 주요 기능 구현

### 기능 1. 티어 매기기(온보딩)

기능 설명: 가입하면 온보딩 화면에 아직 안 매긴 영화 포스터 30편(전체 20편 + 한국 영화 10편)이 나온다. 포스터를 S~D 칸에 끌어 놓거나, 누르면 뜨는 선택창에서 티어를 고른다. 안 본 영화는 "안 봤어요"에 두면 저장하지 않는다. 진행도(n/10)가 10이 되면 "추천 보러 가기"가 열린다. 후보는 MovieTier 사용자들이 많이 매긴 영화부터 보여줘서, 새 사용자가 10편만 매겨도 다른 사용자와 같이 본 영화가 생겨 예상 티어를 계산할 수 있다.

처리 과정:
1. `OnboardingPage`(React)가 `GET /api/onboarding/movies`를 부른다.
2. `TierServlet.handleGet` → 로그인 확인(`requireUser`) → `TierService.onboarding` → `TierDAO.findOnboardingIds`.
3. SQL: `movies`에 영화별 티어 수 집계(`LEFT JOIN (SELECT movie_id, COUNT(*) FROM tiers GROUP BY movie_id)`)를 붙이고, 포스터가 있고 개봉했고 내가 아직 안 매긴(`NOT EXISTS`) 영화를 `ORDER BY 티어 수 DESC, vote_count DESC`로 20편, 같은 조건의 한국 영화(`original_language = 'ko'`) 10편을 고른다. `MovieDAO.findSummaries`가 제목·포스터·장르를 채워 JSON으로 돌려준다.
4. 포스터를 놓으면 `PUT /api/tiers/{movieId}` 본문 `{"tier":"A"}`. `ApiServlet`이 `Content-Type: application/json`과 로그인을 확인하고 `TierServlet.handlePut` → `TierService.setTier`.
5. `TierScale.scoreOf("A")` = 4 → `MovieService.ensureMovie`(DB에 없는 영화면 TMDB에서 받아 저장) → `TierDAO.upsert`: `INSERT INTO tiers … ON DUPLICATE KEY UPDATE score = VALUES(score)`.
6. 응답의 `myTierCount`(내 티어 수)와 `movieStats`(이 영화의 분포)로 화면의 진행도와 분포를 바로 바꾼다.

관련 Servlet / JSP / Java 클래스: `TierServlet`, `ApiServlet`, `TierService`, `MovieService`, `TierDAO`, `MovieDAO`, `TierScale`, React `OnboardingPage`·`TierDnd`(dnd-kit).

핵심 코드 및 설명(`code-onboarding.png`):
- `TierServlet.handlePut`(41~47줄): 로그인 사용자와 경로의 영화 id, JSON 본문을 읽어 Service에 넘긴다. Servlet에는 SQL이나 규칙이 없고 요청·응답 변환만 한다.
- `TierService.setTier`(30~42줄): 글자를 점수로 바꾸고(잘못된 글자면 400), 영화가 DB에 없으면 먼저 저장한 뒤 티어를 저장한다.
- `TierDAO.upsert`(73~83줄): 기본키(user_id, movie_id) 덕분에 같은 영화를 다시 매기면 줄이 늘지 않고 점수만 바뀐다.
- `TierDAO.onboardingQuery`(151~170줄): 많이 매긴 순 정렬과 "내가 안 매긴 영화" 조건, "안 봤어요"로 넘긴 영화 제외(`NOT IN`)를 한 SQL로 처리한다. 모든 값은 `?` 자리표시자로 넘긴다.

실행 화면: `screen-onboarding.png`(7편을 매긴 상태, 진행도 7/10), `screen-my-tiers.png`(보고서용 계정 "도훈"의 15편 티어표, 내 티어 화면의 티어표 탭).

### 기능 2. 나에게 맞는 예상 티어

기능 설명: 영화 상세 화면의 "나의 예상" 카드에, 나와 취향이 비슷한 사용자들이 그 영화에 준 평가로 계산한 예상 티어와 점수, 근거 인원을 보여준다. 로그인하고 10편 이상 매겼고, 그 영화를 평가한 이웃이 2명 이상일 때만 보여주고, 아니면 이유를 안내한다.

처리 과정:
1. `MovieDetailPage`가 `GET /api/movies/{id}` → `MovieServlet` → `MovieService.detail` → `PredictionService.predict`.
2. `TasteEngine.load()`가 `SELECT user_id, movie_id, score FROM tiers`로 전체 티어를 메모리에 올리고, 사용자별 평균 μ를 구한다.
3. 두 사람의 유사도: 같이 평가한 영화가 5편 이상일 때, 각자 평균을 뺀 점수(d = 점수 − 평균)의 코사인 유사도 sim. 사람마다 후하게·박하게 주는 기준 차이를 없앤다.
4. 같이 본 영화가 적으면 믿기 어려우므로 축소: sim′ = sim × min(같이 본 편수, 20) / 20.
5. 이 영화를 평가한 사람 중 sim′ > 0.1인 사람을 sim′ 순으로 최대 20명 고른다(이웃).
6. 예상 점수 p = μ(나) + (Σ sim′·d / Σ sim′) × n/(n+3), n = 이웃 수. 이웃이 적을수록 내 평균 쪽으로 당긴다. 1~5로 자르고, 4.5 이상 S, 3.5 이상 A, 2.5 이상 B, 1.5 이상 C, 그 밖 D로 바꾼다.

관련 Servlet / JSP / Java 클래스: `MovieServlet`, `MovieService`, `PredictionService`, `TasteEngine`, `TasteMath`, `TierScale`, `Prediction`(모델), React `MovieDetailPage`.

핵심 코드 및 설명(`code-prediction.png`):
- `TasteMath.similarity`(70~97줄): 평가 수가 적은 쪽을 돌면서 공통 영화만 골라 내적과 크기를 더한다. 공통 5편 미만이면 null(비교 불가), 한쪽 점수가 모두 자기 평균과 같으면 0을 돌려 0으로 나누기를 막는다.
- `TasteEngine.estimate`(87~99줄): 그 영화를 평가한 사람마다 sim′와 d를 담은 `Neighbor`를 만들고, `selectNeighbors`가 기준을 넘는 상위 20명을 고른다.
- `TasteMath.predict`(131~144줄): 이웃이 2명 미만이면 null, 아니면 가중 평균에 n/(n+3)을 곱해 내 평균에 더한다.

실행 화면: `screen-detail.png`(바스터즈: 거친 녀석들, 우리 평균 A 4.1·63명, 나의 예상 A 4.4·비슷한 20명 기준, IMDb 8.4, 로튼토마토 89%·88%).

### 기능 3. 취향 기반 추천(OTT 필터)

기능 설명: 추천 화면은 비슷한 사용자들이 평가했고 내가 안 매긴 영화를 예상 점수순으로 보여준다. 장르 하나와 OTT 여러 개를 고를 수 있고(OTT는 하나라도 있으면 포함), 카드마다 예상 티어·근거 인원·OTT 로고가 나온다. 비슷한 사용자가 없어 추천이 0편이면 "우리 평균 상위" 영화를 대신 보여준다.

처리 과정:
1. `RecommendPage`가 `GET /api/recommendations?genre=878&providers=8,337` → `RecommendServlet` → `RecommendService.recommend`.
2. 입력 확인: 장르·OTT id가 양의 정수가 아니면 400. 넷플릭스(8)는 광고형 요금제 id(1796)까지 넓힌다(`ProviderNames.expand`).
3. 내 티어가 10편 미만이면 `locked`와 남은 편수만 돌려준다.
4. 후보: 이웃(sim′ > 0.1)이 평가했고 내가 안 매긴 영화(`TasteEngine.candidateMovies`).
5. 조건 필터 SQL(`MovieDAO.filterIds`): `m.id IN (후보) AND EXISTS (movie_genres … genre_id = ?) AND EXISTS (movie_watch_providers … provider_id IN (?, ?))`.
6. 남은 영화마다 기능 2의 예상 점수를 계산하고, 예상 점수 → 이웃 수 → 우리 평균 순으로 내림차순 정렬한다.
7. A(3.5) 이상을 최대 30편, 10편이 안 되면 B(2.5) 이상까지 넓힌다. `ExternalInfoService.providersFor`가 OTT를 붙인다(7일 지난 정보는 TMDB에서 다시 받음).

관련 Servlet / JSP / Java 클래스: `RecommendServlet`, `RecommendService`, `TasteEngine`, `TasteMath`, `MovieDAO`, `ExternalInfoService`, `TmdbApiService`, `WatchProviderDAO`, `ProviderNames`, React `RecommendPage`·`MovieCard`.

핵심 코드 및 설명(`code-recommend.png`, 42~90줄): 입력 검사 → 잠금 확인 → 후보 → SQL 필터 → 예상 점수 → 정렬 → 개수 제한 순서가 한 메서드에 그대로 드러난다. 필터를 SQL(`filterIds`)로 먼저 걸러 계산할 영화 수를 줄인다. 정렬에 이웃 수와 우리 평균을 두 번째·세 번째 기준으로 넣어, 점수가 같으면 근거가 많은 영화가 앞에 온다.

실행 화면: `screen-recommend-ott.png`(넷플릭스 선택, 30편, 공동경비구역 JSA A 4.3·비슷한 7명 기준 등), `screen-main.png`(홈의 "나를 위한 추천").

### 기능 4. TMDB 데이터 수집(관리자 JSP)

기능 설명: 관리자 화면(`/admin/collect`)은 JSP로 서버에서 그린다. 영화·사용자·티어·캐시 통계와 최근 수집 기록 20건(종류, 시작 시각, 걸린 시간, 상태, 받은·신규·갱신·실패 편수)을 표로 보여준다. "최신 영화 수집"을 누르면 최근 60일 개봉작과 주간 트렌딩을 TMDB에서 받아 저장하고, 새 영화의 감독·출연·국내 OTT를 보강한다. 초기 대량 수집(인기·평점 상위·한국 영화·트렌딩 4,100편 요청)은 명령줄 도구 `CollectMain`으로 실행했다.

처리 과정:
1. GET: `AdminCollectServlet.doGet` → `checkAdmin`(비로그인은 로그인 화면으로, 관리자가 아니면 403 JSP) → `StatsDAO`(통계), `CollectLogDAO.findRecent(20)`, 세션에 CSRF 토큰 생성 → `request.setAttribute` 후 `collect.jsp`로 forward. JSP는 JSTL `c:forEach`로 기록 표를, `fmt:formatNumber`로 숫자를 그린다.
2. POST(`action=latest`, `csrfToken`): 토큰이 세션 값과 다르면 400. 이미 실행 중이면 안내만 하고, 아니면 단일 스레드 `ExecutorService`에 `CollectService.collectLatest`를 넘기고 303으로 GET 화면에 돌아간다(화면은 5초마다 새로 고침).
3. `CollectLogDAO.startIfIdle`: 한 트랜잭션에서 30분 넘은 RUNNING을 FAILED로 정리 → `SELECT … WHERE status = 'RUNNING' FOR UPDATE`로 실행 중인 기록이 있으면 -1 → 없으면 RUNNING 기록 INSERT. 버튼을 동시에 눌러도 수집은 하나만 돈다.
4. `collectSources`: `discover/movie`(최근 60일, 투표 10표 이상) 10페이지 + `trending/movie/week` 3페이지를 받아 `MovieDAO`가 `INSERT … ON DUPLICATE KEY UPDATE`로 저장(신규·갱신 구분).
5. `collectDetails`: 상세가 없는 영화를 4개 스레드로 `movieDetail`(credits, watch/providers) 호출해 감독·출연·OTT 저장. 각 단계의 수치를 `collect_logs`에 SUCCESS/PARTIAL/FAILED로 남긴다.

관련 Servlet / JSP / Java 클래스: `AdminCollectServlet`, `collect.jsp`, `error403.jsp`, `CollectService`, `TmdbApiService`, `CollectLogDAO`, `StatsDAO`, `MovieDAO`, `PersonDAO`, `WatchProviderDAO`, `CollectLog`·`AdminStats`(모델), `CollectMain`.

핵심 코드 및 설명(`code-collect.png`):
- `AdminCollectServlet.doPost`(69~105줄): 관리자 확인 → CSRF 토큰 비교 → 작업 종류 확인 → 백그라운드 실행 → 303 리다이렉트(새로 고침해도 수집이 다시 실행되지 않음).
- `CollectService.collectLatest`(90~107줄): 수집 기록을 먼저 잡고(실패하면 "이미 진행 중"), TMDB 조건을 Map으로 만들어 목록 수집 → 상세 보강 순서로 실행한다.
- `CollectLogDAO.startIfIdle`(25~46줄): `FOR UPDATE` 잠금과 트랜잭션으로 "실행 중 확인 + 기록 추가"를 한 번에 처리한다.

실행 화면: `screen-admin-collect.png`(영화 6,699편, 사용자 128명, 티어 15,583건, 상세·OTT 캐시 6,699편, 수집 기록 표에 유명 영화 보충 수집 #34·#42).

유명 영화 보충 수집(`CollectService.collectWellKnown`, `CollectMain wellknown`): TMDB `discover/movie`를 투표 수 순·투표 1,000표 이상 조건으로 끝까지(255페이지, 5,086편) 받아 DB에 없는 영화만 넣고 상세를 보강한다. 처음 실행에서 3,016편을 새로 넣고 상세 보강 3,016편 모두 성공했다(실패 0, 목록 88초·상세 231초). 다시 실행하면 신규 0편이다.

## 6.3 AI 생성 코드 이해 및 검증

### 1) 예상 티어 계산: `TasteMath`, `TasteEngine`

주요 구문과 동작 원리:
- `similarity()`: 두 사용자 Map에서 공통 영화만 골라 평균을 뺀 점수 da, db의 내적 Σda·db와 Σda², Σdb²를 더해 코사인 유사도 = 내적 / (√Σda² × √Σdb²)를 구한다. 작은 Map을 돌고 큰 Map에서 `get`으로 찾아 계산량을 줄인다. 공통 5편 미만이면 `null`로 "비교 불가"를 나타내고, 분모가 0이면 0을 돌려준다.
- `shrink()`: 같이 본 편수가 20편보다 적으면 그 비율만큼 유사도를 줄인다(5편이면 1/4).
- `selectNeighbors()`: Stream으로 sim′ > 0.1인 사람만 남기고 sim′ 내림차순(같으면 id 순)으로 최대 20명을 고른다.
- `predict()`: 이웃 2명 미만이면 `null`, 아니면 내 평균 + 가중 평균 × n/(n+3)을 1~5로 자른다.
- `TasteEngine`: 전체 티어를 사용자별·영화별 Map으로 한 번 읽고, 사용자별 유사도를 캐시해 한 요청 안에서 다시 계산하지 않는다.

정상 동작 확인 방법:
- JUnit `TasteMathTest` 13개: 사용자 4명·영화 8편의 작은 예제를 손으로 계산해 평균, 유사도·축소·일치도, 예상 점수(m7: 2.8054), 이웃 1명이면 예상 불가, 공통 5편 미만이면 비교 불가, 분모 0, 이웃 수 보정 계수, 1~5 자르기, 티어 변환을 소수 셋째 자리까지 비교했다. 전부 통과.
- API 테스트 `scripts/tc-api.sh`: 추천 목록에 내가 매긴 영화가 없고 예상 점수 내림차순인지(TC-51·52), 취향 그룹별 일치도가 같은 그룹 > 다른 그룹인지(TC-86: 예 action 90% 대 39%) 확인했다.
- 화면 테스트: 취향이 다른 새 계정 3개가 온보딩에서 10편만 매겼을 때 추천 30편이 나오고, 상위 5편이 각자 취향(액션·SF / 드라마 / 스릴러·범죄)과 맞는지 확인했다(UI-38~40).

직접 수정·개선한 내용(`docs/review-notes.md`):
- 사례 1(이웃 수 보정): 처음 식은 p = μ + Σsim′·d / Σsim′였다. 25편 매긴 테스트 회원의 추천 상위 10편이 모두 "S 5.0, 이웃 2명"이었고, 30편 중 S가 24편이었다. 이웃 두 명의 의견만으로 S가 붙는 문제라 × n/(n+3)을 추가했다. 고친 뒤 같은 회원·같은 데이터에서 30편이 모두 A(4.0~4.4)가 되었다. 순서는 그대로다.
- 사례 2(새 사용자 추천): 새 계정이 10편만 매기면 드라마 취향 계정은 이웃 0명·추천 0편이었다. 계산 규칙은 그대로 두고 온보딩 후보를 "많이 매긴 영화 순"으로 바꾸고, 시연 데이터의 테스트 사용자가 공통 인기 영화 60편 대부분을 보게 했다. 고친 뒤 새 계정 3개 모두 추천 30편(이웃 5명·9명·6명)이 나왔다.

### 2) TMDB 호출·재시도: `TmdbApiService`

주요 구문과 동작 원리:
- `HttpClient.newBuilder().connectTimeout(5초)`로 만든 클라이언트와 `HttpRequest.newBuilder(URI).timeout(5초).GET()`으로 요청하고, `BodyHandlers.ofString(UTF_8)`로 본문을 받는다.
- `for (attempt = 1; ; attempt++)` 반복에서 `last = attempt >= 2`로 최대 두 번 시도한다. 429는 `Retry-After` 헤더 값(1~10초로 제한)만큼, 5xx·`HttpTimeoutException`·`IOException`은 1초 기다려 재시도한다. 4xx(401 잘못된 키 등)는 바로 실패한다.
- `throttle()`은 `synchronized` 블록과 공유 변수 `nextRequestAt`으로 모든 스레드(상세 보강 4개 스레드)의 요청 간격을 50ms 이상으로 맞춘다.
- 실패는 상태 코드를 담은 `TmdbException`으로 올려, 화면 요청은 502 "영화 정보를 가져오지 못했어요"(키가 없으면 "TMDB 설정이 없어요"), 수집은 실패 수에 더하고 계속한다.

정상 동작 확인 방법:
- JUnit `TmdbRetryTest` 6개: JDK 내장 `HttpServer`로 가짜 TMDB 서버를 띄워 429+Retry-After 1초 → 1초 이상 기다린 뒤 한 번 더 요청해 성공, 429 두 번 → status 429로 실패, 503 → 재시도, 응답 지연 두 번 → "시간 초과", 401 → 요청 1번만, 키 없음 → 요청 0번을 확인했다.
- 설정 테스트 `scripts/tc-env.sh`: 키를 뺀 설정으로 서버를 다시 시작해 TMDB 검색 502 "TMDB 설정이 없어요", DB에 있는 영화 상세는 그대로 200, 관리자 화면 경고와 버튼 막힘을 확인했다(TC-42~45). 틀린 키는 502 안내 문구(TC-46·47).
- 실제 수집: 초기 수집 재실행 기록 #17(4,100편 요청, 실패 0, 48초), 최신 수집 205편(실패 0).

직접 수정·개선한 내용:
- 키가 없을 때도 "잠시 후 다시 시도해 주세요"가 나와 원인을 알 수 없었다. `TmdbException`에 "설정 없음"을 따로 두고 요청 전에 막아, API는 "TMDB 설정이 없어요", 관리자 화면은 경고와 수집 버튼 비활성으로 바꿨다(troubleshooting #12).
- 재시도 규칙을 실제 TMDB로는 재현할 수 없어, 주소·시간 제한·키를 받는 생성자를 추가해 가짜 서버로 테스트할 수 있게 했다.

## 7.1 최종 구현 결과 (실제 수치)

| 항목 | 값 |
|---|---|
| 영화 | 6,699편(한국어 1,002편, 검색으로 추가 3편, TMDB 투표 1,000표 이상 5,086편 전부), 감독 정보 있는 영화 99.9%, 국내 OTT 정보 있는 영화 3,952편 |
| 인물·연결 | 인물 16,015명, 영화-인물 40,542행, 영화-장르 17,421행 |
| 사용자·티어 | 사용자 128명(관리자 1, 테스트 사용자 125, 회원 2), 티어 15,583건(테스트 사용자 15,552 + 회원 31). 티어가 있는 영화 3,126편, 10명 이상 매긴 영화 224편 |
| 시연 데이터 | 1차: 취향 그룹 5개 × 4명, 각 82~194편. 2차: 취향 묶음 13개 105명, 각 31~318편(80편 이하 56명, 150편 이상 33명), 매긴 시각은 최근 90일에 흩어짐. 평균 일치도(125명, 묶음 이름 기준): 같은 묶음 78.7%, 다른 묶음 56.5%. TMDB 투표 3,000표 이상 1,986편은 모두 티어 3건 이상, 가장 유명한 20편은 63~83명이 매김 |
| 테스트 케이스 | 139개 모두 통과: API 71(curl), 설정 11, 화면 49(Playwright), JUnit 3묶음, 명령줄 도구 5 (`docs/test-results.md`) |
| 단위 테스트 | JUnit 11개 클래스, 테스트 44개, 실패 0 |
| 테스트 중 찾아 고친 문제 | 4건(추천 0편 대체 목록, 없는 API 주소 JSON 404, 관리자 화면 숫자 형식, TMDB 키 없음 안내) + 새 사용자 추천 보강 |
| 응답 시간(TC-95, 5회 중 최댓값) | 탐색 0.007~0.013초, 추천 0.026초, OTT 필터 추천 0.027초 (영화 6,700편·티어 16,167건 상태). 데이터를 늘리기 전과 후의 주요 API 5개는 모두 40ms 안(test-results.md 표) |
| 빌드 | `mvn package` 한 번으로 React 빌드 포함 WAR(약 11.3MB) |
| 배포 | https://movietier.kdhoon.me (Tomcat 11, systemd 사용자 서비스, Cloudflare 터널, https일 때 세션 쿠키 Secure) |
| 코드 규모 | Java 소스 69개(Servlet 9, Service 14, DAO 9, Model 26, Filter 2, Util 7, Tool 2), React 화면 파일 13개·컴포넌트 14개 |

## 그림 넣을 위치

| 파일 | 보고서 칸 |
|---|---|
| screen-main.png | 1.3 [서비스 메인 화면 캡처], 7.1 [최종 서비스 화면 캡처] |
| screen-mobile.png | 1.3 [주요 기능 화면 캡처] 또는 7.1 (휴대폰 390×844: 추천에서 넷플릭스를 고른 상태, 영화 상세, 내 티어의 "더 매기기"를 펼친 상태, 화면 아래 탭 바) |
| screen-recommend-ott.png, screen-detail.png, screen-explore.png, screen-user-tiers.png, screen-taste.png | 1.3 [주요 기능 화면 캡처] (탐색: SF·2010년대·우리 평균 티어순 294편, 다른 사람 티어표: 필름카메라 97% 일치·같이 본 영화 5편, 취향 분석: 15편·평균 3.4) |
| screen-users.png | 1.3 [주요 기능 화면 캡처] (사용자 목록, 보고서용 계정 로그인: 전체 126명, 일치도순, 닉네임·아이디 검색 칸, 처음 24명. 개발 서버에서 찍음) |
| system-architecture.png | 2.2 [시스템 구성도 삽입] |
| project-structure.png | 2.3 [프로젝트 디렉터리 구조 캡처] |
| api-request-code.png | 3.2 [API 요청 Java 코드 첨부] |
| json-response.png | 3.2 [JSON 응답 데이터 캡처] |
| parse-code.png | 3.3 [JSON 파싱 코드 첨부] |
| parse-result.png | 3.3 [파싱 결과 캡처] |
| erd.png | 4.1 [ERD 또는 테이블 구조 이미지 첨부] |
| code-onboarding.png / screen-onboarding.png, screen-my-tiers.png | 5. 기능 1 [관련 코드 캡처] / [실행 화면 캡처] |
| code-prediction.png / screen-detail.png | 5. 기능 2 |
| code-recommend.png / screen-recommend-ott.png | 5. 기능 3 |
| code-collect.png / screen-admin-collect.png | 5. 기능 4 |
| code-prediction.png, api-request-code.png | 6.3 [주요 코드 및 설명 작성] |

화면 캡처는 2026-12-05 운영 주소(https://movietier.kdhoon.me)에서 데스크톱 1280px 화면을 1.25배로 찍었다(가로 1600px). 메뉴와 내 티어 화면을 바꾼 뒤 같은 장면을 다시 찍었다. 영화·테스트 사용자를 늘린 뒤(영화 6,699편, 테스트 사용자 125명) 다시 찍었다. 관리자 화면은 새 수집 종류 이름("유명 영화 보충 수집")이 들어간 개발 서버(같은 DB)에서 찍었다. 휴대폰 그림(screen-mobile.png)은 390×844 화면 3장을 2배로 찍어 나란히 붙였다. 로그인 화면은 보고서용 계정 `report_demo`(표시 이름 "도훈", 온보딩으로 15편)로 찍었다. 온보딩 진행 중 화면은 같은 표시 이름의 임시 계정으로 7편을 매긴 상태를 찍고 그 계정은 지웠다. 관리자 화면은 admin 계정으로 찍었다.
