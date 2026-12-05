# MovieTier

평점 사이트의 평균 점수는 모든 사람의 표를 섞은 값이라 내 취향과 어긋날 때가 많습니다. MovieTier에서는 본 영화를 S/A/B/C/D 다섯 칸에 빠르게 매깁니다. 사람마다 후하게·박하게 주는 기준 차이를 보정한 뒤 나와 취향이 비슷한 사용자를 찾고, 그 사람들의 평가로 아직 안 본 영화의 "나에게 맞는 예상 티어"와 추천을 보여줍니다. 영화 정보는 TMDB Open API에서 수집해 MySQL에 저장하고, 외부 평점(IMDb·로튼토마토)은 MDBList API에서 받아 캐시합니다.

- 서비스 주소: https://movietier.kdhoon.me
- 2026-2학기 웹프로그래밍 기말 과제 · 김도훈(20241476)

## 대표 화면

| 메인 | 영화 상세(나의 예상 티어) | 추천(OTT 필터) |
|---|---|---|
| ![메인](docs/report/screen-main.png) | ![상세](docs/report/screen-detail.png) | ![추천](docs/report/screen-recommend-ott.png) |

다른 화면(온보딩, 내 티어표, 취향 일치도, 취향 분석, 탐색, 관리자 수집)은 [docs/report/](docs/report/), 휴대폰 화면은 [docs/screenshots/](docs/screenshots/)의 `mobile-*.png`에 있습니다.

## 주요 기능

| 기능 | 설명 |
|---|---|
| 티어 매기기 | 포스터를 S~D 칸에 끌어 놓거나 눌러서 고릅니다. 가입하면 온보딩에서 많이 매긴 영화 30편이 나오고, 10편을 매기면 예상 티어와 추천이 열립니다. 그 뒤에도 내 티어 화면의 "더 매기기"에서 같은 목록으로 계속 매깁니다. |
| 나에게 맞는 예상 티어 | 사용자마다 평균을 뺀 점수로 유사도를 구해 비슷한 사용자(최대 20명)를 고르고, 그들의 평가를 가중 평균해 예상 티어와 근거 인원을 보여줍니다. |
| 추천과 OTT 필터 | 비슷한 사용자들이 좋게 본 영화를 예상 점수순으로 최대 30편 추천합니다. 장르와 국내 정액제 OTT(넷플릭스, 티빙 등)로 거를 수 있습니다. |
| 영화 탐색·상세 | 제목·인물 검색, 장르·연대·언어 필터, 정렬. 상세에는 우리 평균·나의 예상·외부 평점 세 점수와 국내 OTT가 나옵니다. DB에 없는 영화는 TMDB에서 찾아 추가합니다. |
| 취향 비교·공유 | 다른 사용자와의 취향 일치도(%)와 티어표, 내 티어 화면의 취향 분석 탭(장르·감독·연대별 후한 정도), 티어표 링크·PNG 공유. |
| 관리자 수집(JSP) | `/admin/collect`에서 수집 통계와 기록을 보고, 최신 영화 수집을 실행합니다. |

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| 백엔드 | Java 17(컴파일 대상, 실행 JDK 21), Jakarta Servlet 6.1 · JSP 4.0 · JSTL 3.0, Apache Tomcat 11 |
| 빌드 | Maven 3.9(war, `mvn package` 때 React 빌드를 WAR에 포함) |
| DB | MySQL 8.4, JDBC(mysql-connector-j 9.3, PreparedStatement) |
| 외부 API·JSON | TMDB API v3, MDBList API, `java.net.http.HttpClient`, Gson 2.11 |
| 프론트엔드 | React 19 + TypeScript, React Router, Vite, Bootstrap 5(Sass 자체 테마, JSP와 공유), dnd-kit, html-to-image, Pretendard |
| 기타 | jBCrypt(비밀번호 해시), JUnit 5, Playwright(화면 테스트) |

## 실행 방법

### 1. 준비
- JDK 17 이상, Maven 3.9, Tomcat 11, MySQL 8.x, Node 22
- 설정 파일: [.env.example](.env.example)을 저장소 밖에 복사해 값을 채우고, 그 경로를 환경변수 `MOVIETIER_ENV`로 지정합니다(같은 이름의 환경변수로 줘도 됩니다).
  - `TMDB_API_KEY`: TMDB v3 API 키
  - `MDBLIST_API_KEY`: MDBList API 키
  - `DB_URL`, `DB_USER`, `DB_PASSWORD`: MySQL 접속 정보

### 2. DB 준비

**방법 A. 제출용 SQL 한 번으로 준비(권장).** [db/movietier_dump.sql](db/movietier_dump.sql)에는 DB 생성(`CREATE DATABASE IF NOT EXISTS movietier`), 테이블 11개, 영화 6,699편과 감독·출연·장르·국내 OTT, 테스트 사용자 125명과 티어 15,552건, 보고서용 계정 `report_demo`, 관리자 `admin`이 들어 있습니다. 비밀번호는 BCrypt 해시만 들어 있습니다.
```bash
mysql -u <사용자> -p < db/movietier_dump.sql     # 같은 이름의 테이블이 있으면 지우고 다시 만든다
```
- 시연 계정 `report_demo`(표시 이름 "도훈")의 비밀번호는 구현보고서에 적어 두었습니다. 저장소에는 넣지 않습니다.
- 덤프를 다시 만들 때: `MOVIETIER_ENV=/path/to/movietier.env scripts/db-dump.sh`(테스트 사용자·report_demo·admin만 넣는다)

**방법 B. 빈 DB에 직접 수집.**
```bash
mysql -u <사용자> -p movietier < db/schema.sql

export MOVIETIER_ENV=/path/to/movietier.env
mvn -q -DskipFrontend=true compile exec:java -Dexec.args=initial   # 목록 수집(인기·평점 상위·한국 영화·트렌딩)
mvn -q -DskipFrontend=true compile exec:java -Dexec.args=detail    # 상세 보강(감독·출연·국내 OTT·IMDb ID)
mvn -q -DskipFrontend=true compile exec:java -Dexec.args=wellknown # TMDB 투표 1,000표 이상 영화 중 없는 것 추가 + 상세 보강
mvn -q -DskipFrontend=true compile exec:java -Dexec.mainClass=com.movietier.tool.DemoSeedMain   # 시연용 테스트 사용자 125명과 티어
```
방법 B에서 관리자 지정: 화면에서 가입한 뒤 `db/admin.sql`의 아이디를 바꿔 실행합니다.

### 3. 로컬 개발
```bash
mvn package                       # npm ci·npm run build까지 실행해 target/movietier.war 생성
scripts/dev-tomcat.sh restart     # .run/tomcat을 CATALINA_BASE로 만들고 ROOT로 배포, http://127.0.0.1:18480/
curl http://127.0.0.1:18480/api/health

cd frontend && npm ci && npm run dev   # (선택) 화면 개발 서버 http://127.0.0.1:5174/ , /api·/admin은 18480으로 넘김
```
- 화면: http://127.0.0.1:18480/ , 관리자 수집 화면: http://127.0.0.1:18480/admin/collect

### 4. WAR 배포(운영)
운영 Tomcat은 내부 주소 `172.17.0.1:8795`에만 열고, Cloudflare 터널이 https://movietier.kdhoon.me 요청을 이 주소로 넘깁니다.

```bash
mvn package                                   # 1. React 빌드를 포함한 WAR
scripts/prod-setup.sh                         # 2. CATALINA_BASE(~/.local/share/movietier/tomcat) 만들기 + ROOT.war 배포 + systemd 사용자 유닛 설치
systemctl --user enable --now movietier       # 3. 서비스 시작
curl http://172.17.0.1:8795/api/health        # 4. 확인
```
- 다시 배포: `mvn package && scripts/prod-setup.sh deploy && systemctl --user restart movietier`
- 설정 파일 경로는 `MOVIETIER_ENV`로 지정합니다.
- https: 터널이 보내는 `X-Forwarded-Proto: https`를 `META-INF/context.xml`의 RemoteIpValve가 반영해 세션 쿠키에 `Secure`가 붙습니다. 이 헤더는 내부 주소에서 온 요청일 때만 믿습니다.

### 5. 테스트
```bash
mvn test                 # JUnit 44개(점수 계산, TMDB 재시도, 파싱, 수집 규칙 등)
scripts/tc-api.sh        # API 테스트 케이스 71개(curl). 개발 Tomcat 실행·시연 데이터 적재 상태에서
scripts/tc-env.sh        # 키 없음·잘못된 키·DB 연결 실패·캐시 테스트(설정을 바꿔 개발 Tomcat을 다시 시작한 뒤 되돌림)
```

## 폴더 구조

```
movietier/
├── pom.xml                      Maven(war, npm 빌드 포함)
├── db/                          movietier_dump.sql(제출용 DB), schema.sql(테이블 11개), admin.sql
├── deploy/movietier.service     systemd 사용자 서비스
├── scripts/                     dev-tomcat · prod-setup · tc-api · tc-env · db-dump
├── src/main/java/com/movietier/
│   ├── controller/              Servlet 9개 (/api/*, /admin/collect)
│   ├── service/                 업무 규칙·계산·외부 API 14개
│   ├── dao/                     JDBC DAO 9개
│   ├── model/                   모델 17개, tmdb/(TMDB JSON 매핑), mdblist/
│   ├── filter/                  EncodingFilter, SpaFallbackFilter
│   ├── util/                    DBUtil, AppConfig, AppAssets, JsonUtil, TierScale …
│   └── tool/                    CollectMain, DemoSeedMain(명령줄 도구)
├── src/main/webapp/             META-INF/context.xml, WEB-INF/web.xml, WEB-INF/views/admin/*.jsp
├── src/test/java/               JUnit
├── frontend/                    React + TypeScript (pages 13개, components 14개, hooks, api, styles)
└── docs/                        문서, 보고서 자료(report/), 화면 기록(screenshots/)
```

## 문서

| 문서 | 내용 |
|---|---|
| [requirements.md](docs/requirements.md) | 요구사항 명세: 기능·비기능 요구사항, 업무 규칙, 예외, 인수 기준 |
| [design.md](docs/design.md) | 설계: 구조, 클래스, DB, API, 화면, 계산식, 외부 API 정리 |
| [test-cases.md](docs/test-cases.md) | 테스트 케이스 139개 |
| [test-results.md](docs/test-results.md) | 테스트 실행 결과 |
| [troubleshooting.md](docs/troubleshooting.md) | 개발 중 겪은 오류와 해결 |
| [review-notes.md](docs/review-notes.md) | AI가 만든 설계·코드를 확인하고 고친 사례 |
| [prompt-log.md](docs/prompt-log.md) | AI 프롬프트 기록 |
| [report/material.md](docs/report/material.md) | 구현보고서 항목별 자료와 그림 |

## 데이터 출처

| 출처 | 사용 데이터 |
|---|---|
| [TMDB](https://www.themoviedb.org) | 영화 정보, 포스터, 감독·출연, 장르 |
| [JustWatch](https://www.justwatch.com) (TMDB watch/providers 경유) | 국내 OTT 제공처 |
| [MDBList](https://mdblist.com) | IMDb 평점, 로튼토마토 점수 |

This product uses the TMDB API but is not endorsed or certified by TMDB.
