# MovieTier 설계

작성: 김도훈(20241476) · 2026-12-05. 요구사항 ID(FR, NFR, BR, EX-E)는 [requirements.md](requirements.md)를 따른다.

## 6. 설계

### 6.1 개발 환경
| 구분 | 사용 기술 |
|---|---|
| 개발 언어 | Java 17(컴파일 대상, 실행 JDK 21), TypeScript |
| 웹 기술 | Servlet(Jakarta Servlet 6.1), JSP 4.0, JSTL 3.0, React 19 + React Router |
| 웹 서버 | Apache Tomcat 11 |
| 프로젝트 관리 | Maven(war 패키징), npm(Vite) |
| 데이터베이스 | MySQL 8.4, JDBC(mysql-connector-j) |
| UI 프레임워크 | Bootstrap 5(Sass 변수로 만든 자체 테마) |
| JSON 라이브러리 | Gson |
| 기타 | jBCrypt(비밀번호 해시), dnd-kit(티어 드래그), html-to-image(티어표 PNG), JUnit 5(단위 테스트), Playwright(브라우저 확인) |
| 외부 API | TMDB API v3(영화·인물·OTT), MDBList API(IMDb·로튼토마토 점수) |

### 6.2 시스템 구성도
```mermaid
flowchart LR
    subgraph Browser[브라우저]
        R[React SPA<br/>Vite 빌드 결과]
        J[관리자 JSP 화면]
    end
    subgraph Tomcat[Tomcat 11 · movietier.war]
        F[Filter<br/>인코딩·SPA 경로 처리]
        C[Controller<br/>Servlet]
        S[Service<br/>업무 규칙·계산]
        X[외부 API Service<br/>TmdbApiService·MdbListApiService<br/>HttpClient + Gson]
        D[DAO<br/>JDBC PreparedStatement]
        M[Model / DTO]
        V[JSP + JSTL<br/>/WEB-INF/views]
    end
    DB[(MySQL 8.4<br/>movietier)]
    TMDB[TMDB API]
    MDB[MDBList API]
    IMG[TMDB 이미지 서버]

    R -- fetch JSON /api/* --> F --> C
    J -- GET/POST /admin/* --> F
    C --> S
    S --> D --> DB
    S --> X
    X -- HTTPS JSON --> TMDB
    X -- HTTPS JSON --> MDB
    C -- Gson JSON 응답 --> R
    C -- forward --> V -- HTML --> J
    R -- 포스터 img src --> IMG
    D -. Model 객체 .-> S
    X -. JSON → Model 변환 .-> S
```

데이터 흐름 예시
| 흐름 | 경로 |
|---|---|
| 영화 탐색 | React → GET /api/movies → MovieServlet → MovieService → MovieDAO(SQL 검색·필터·정렬) → MySQL → MovieSummary 목록 → Gson JSON |
| 수집 | 관리자 JSP 버튼 → POST /admin/collect → AdminCollectServlet → CollectService(백그라운드 스레드) → TmdbApiService(HTTP GET → JSON → Gson 모델) → MovieDAO upsert, CollectLogDAO 기록 |
| 영화 상세 외부 정보 | React → GET /api/movies/{id}/external → ExternalInfoService → 캐시 테이블 확인 → 만료면 TMDB watch/providers·MDBList 호출 → 캐시 저장 → JSON |
| 예상 티어·추천 | React → GET /api/recommendations → RecommendService → TierDAO(전체 티어 로드) → TasteMath(보정·유사도·예측) → MovieDAO(영화 정보) → JSON |

### 6.3 패키지·클래스 구조
기본 패키지는 `com.movietier`. 수업 예제(MyDiary의 controller/dao/model/util, 도서검색 API의 controller/service/model)를 따른다.

```
movietier/
├─ pom.xml
├─ .env.example                      값이 빈 설정 예시
├─ db/
│  ├─ schema.sql                     테이블 생성
│  └─ admin.sql                      관리자 지정 예시(UPDATE users SET role='ADMIN')
├─ src/main/java/com/movietier/
│  ├─ controller/                    Servlet
│  ├─ service/                       업무 규칙, 외부 API 호출
│  ├─ dao/                           JDBC
│  ├─ model/                         DTO (model/tmdb, model/mdblist: 외부 API 응답 모델)
│  ├─ filter/                        Filter
│  ├─ util/                          설정, DB 연결, JSON 응답
│  └─ tool/                          명령줄 실행 클래스(초기 수집, 시연 데이터)
├─ src/main/webapp/
│  ├─ WEB-INF/views/admin/collect.jsp, error403.jsp
│  ├─ WEB-INF/web.xml                오류 페이지, 세션 설정
│  └─ (React 빌드 결과가 package 때 복사됨: index.html, assets/)
├─ src/test/java/com/movietier/      JUnit 5
├─ frontend/                         React + TypeScript + Vite
│  ├─ src/api/  src/pages/  src/components/  src/styles/theme.scss
│  └─ vite.config.ts                 dev 서버 5174, /api·/admin 프록시 → 18480
└─ docs/
```

| 패키지 / 클래스 | 역할 |
|---|---|
| **controller** (Servlet) | 요청 파라미터 읽기·검증, 로그인 확인, Service 호출, JSON 또는 JSP 응답 |
| AuthServlet `/api/auth/*` | 가입, 로그인, 로그아웃, 내 정보 |
| MovieServlet `/api/movies/*` | 탐색 목록, 상세, 외부 정보, 언어·장르 목록 |
| TmdbSearchServlet `/api/search/tmdb` | DB에 없는 영화 TMDB 검색 |
| TierServlet `/api/tiers/*`, `/api/me/tiers` | 티어 저장·삭제, 내 티어표 |
| OnboardingServlet `/api/onboarding/movies` | 온보딩용 아직 안 매긴 영화(MovieTier에서 많이 매긴 순, 같으면 TMDB 투표 수 순) |
| RecommendServlet `/api/recommendations` | 추천 |
| TasteServlet `/api/me/taste` | 내 취향 분석 |
| UserServlet `/api/users/*` | 사용자 목록, 다른 사람 티어표·일치도 |
| AdminCollectServlet `/admin/collect` | 수집 관리·통계 JSP로 forward, 최신 수집 실행 |
| **model** | DTO. 계층 사이에 데이터를 옮긴다 |
| User, Movie, MovieSummary, MovieDetail, Genre, Person, Tier, WatchProvider, ExternalRating, CollectLog | DB 테이블과 화면 응답에 맞춘 객체 |
| Prediction, Neighbor, TasteReport, MatchResult | 계산 결과 객체 |
| model.tmdb: TmdbPage, TmdbMovie, TmdbMovieDetail, TmdbCredits, TmdbProviders … | TMDB JSON을 Gson으로 받는 객체(필드명은 @SerializedName으로 snake_case 대응) |
| model.mdblist: MdbListMovie, MdbListRating | MDBList JSON을 받는 객체 |
| **service** | 업무 규칙. 트랜잭션 단위를 정하고 DAO·외부 API를 조합한다 |
| AuthService | 입력 검증(3.10), BCrypt 해시·확인, 중복 확인 |
| MovieService | 탐색 조건 검증, 상세 조립(평균·분포·내 티어·예상 티어), DB에 없는 영화 저장(BR-48) |
| TierService | 티어 저장·삭제, 영화가 없으면 MovieService로 저장 후 티어 저장 |
| TasteMath | 순수 계산(BR-10~16, 25): 보정 점수, 유사도, 축소, 예상 점수, 일치도. DB를 모르는 정적 메서드라 JUnit으로 검증 |
| RecommendService | 전체 티어를 읽어 TasteMath로 이웃·예상 점수를 구하고 추천 목록 생성(BR-20~23) |
| TasteService | 내 취향 분석(BR-30~33), 사용자 일치도·다르게 평가한 영화(BR-25~27) |
| TmdbApiService | TMDB HTTP 호출(java.net.http.HttpClient), 요청 속도 조절, 429 재시도, Gson 파싱 |
| MdbListApiService | MDBList HTTP 호출, Gson 파싱 |
| ExternalInfoService | OTT·외부 평점 캐시 판단(BR-49, 50)과 갱신 |
| CollectService | 초기·최신 수집, 상세 보강, 수집 기록(BR-40~47). 단일 스레드 실행기로 동시 실행 방지 |
| StatsService | 관리자 통계 집계 |
| DemoDataService | 테스트 사용자 125명과 티어 생성(FR-50): 1차 20명은 없을 때만 만들고, 2차 105명은 DemoCrowd 결과로 다시 넣는다. 고정 난수 시드로 재현 가능 |
| DemoCrowd | 2차 테스트 사용자 105명의 취향·편수·본 영화·점수·매긴 시각을 계산(DB 없이 순수 계산, JUnit DemoCrowdTest) |
| **dao** | SQL 실행만 담당. 외부 API를 부르지 않는다 |
| UserDAO, MovieDAO, GenreDAO, PersonDAO, TierDAO, WatchProviderDAO, ExternalRatingDAO, CollectLogDAO, StatsDAO | 테이블별 CRUD와 검색·집계 SQL |
| **filter** | |
| EncodingFilter | 요청·응답 UTF-8 |
| SpaFallbackFilter | /api, /admin, /assets 가 아니고 파일이 없는 GET 경로를 /index.html로 forward(React Router 새로고침 대응) |
| **util** | |
| AppConfig | MOVIETIER_ENV 파일(KEY=VALUE) 또는 같은 이름 환경변수에서 TMDB_API_KEY, MDBLIST_API_KEY, DB_URL, DB_USER, DB_PASSWORD 읽기. 값은 로그에 남기지 않음 |
| DBUtil | DB 연결(수업 예제 DBUtil과 같은 역할, 설정은 AppConfig에서) |
| JsonUtil | Gson 인스턴스, JSON 응답 쓰기, 요청 본문 읽기, 오류 응답 형식(NFR-09) |
| ApiException | 상태 코드와 오류 코드를 담은 예외. Servlet 공통 처리에서 JSON 오류로 바꿈 |
| **tool** | |
| CollectMain, DemoSeedMain | `mvn exec:java`로 실행하는 초기 수집·시연 데이터 명령 |
| **JSP** | |
| /WEB-INF/views/admin/collect.jsp | 수집 기록 표, 수집 버튼, 통계(JSTL c:forEach, c:if, fmt:formatDate) |
| /WEB-INF/views/admin/error403.jsp | 권한 없음 |

Servlet 안의 공통 코드(로그인 확인, JSON 응답, 오류 처리)는 추상 클래스 `ApiServlet extends HttpServlet`에 두고 각 Servlet이 상속한다.

### 6.4 DB 테이블 설계

```mermaid
erDiagram
    users ||--o{ tiers : "매긴다"
    movies ||--o{ tiers : "받는다"
    movies ||--o{ movie_genres : ""
    genres ||--o{ movie_genres : ""
    movies ||--o{ movie_credits : ""
    people ||--o{ movie_credits : ""
    movies ||--o{ movie_watch_providers : ""
    watch_providers ||--o{ movie_watch_providers : ""
    movies ||--o| external_ratings : "캐시"
    users |o--o{ collect_logs : "실행"

    users {
        INT id PK
        VARCHAR username UK
        CHAR password_hash
        VARCHAR display_name
        ENUM role
        BOOLEAN is_demo
        DATETIME created_at
    }
    movies {
        INT id PK "TMDB id"
        VARCHAR title
        VARCHAR original_title
        CHAR original_language
        DATE release_date
        SMALLINT release_year
        TEXT overview
        VARCHAR poster_path
        SMALLINT runtime
        DECIMAL popularity
        DECIMAL vote_average
        INT vote_count
        VARCHAR imdb_id
        ENUM source
        DATETIME detail_fetched_at
        DATETIME providers_fetched_at
        DATETIME created_at
        DATETIME updated_at
    }
    genres {
        INT id PK "TMDB genre id"
        VARCHAR name
    }
    movie_genres {
        INT movie_id PK, FK
        INT genre_id PK, FK
    }
    people {
        INT id PK "TMDB person id"
        VARCHAR name
        VARCHAR profile_path
    }
    movie_credits {
        INT movie_id PK, FK
        INT person_id PK, FK
        ENUM role PK
        TINYINT cast_order
    }
    tiers {
        INT user_id PK, FK
        INT movie_id PK, FK
        TINYINT score "1~5"
        DATETIME created_at
        DATETIME updated_at
    }
    watch_providers {
        INT id PK "TMDB provider id"
        VARCHAR name
        VARCHAR logo_path
    }
    movie_watch_providers {
        INT movie_id PK, FK
        INT provider_id PK, FK
        SMALLINT display_priority
    }
    external_ratings {
        INT movie_id PK, FK
        ENUM status
        DECIMAL imdb_rating
        INT imdb_votes
        TINYINT rt_critic
        TINYINT rt_audience
        DATETIME fetched_at
    }
    collect_logs {
        BIGINT id PK
        VARCHAR job_type
        ENUM status
        INT requested_count
        INT inserted_count
        INT updated_count
        INT failed_count
        VARCHAR message
        INT triggered_by FK
        DATETIME started_at
        DATETIME finished_at
    }
```

| 테이블 | 주요 필드 | 저장 데이터 | 키·인덱스 |
|---|---|---|---|
| users | username, password_hash, display_name, role(USER/ADMIN), is_demo | 회원·테스트 사용자 | PK id, UNIQUE username |
| movies | title, original_title, original_language, release_date, release_year, poster_path, runtime, popularity, vote_average, vote_count, imdb_id, source(COLLECT/SEARCH), detail_fetched_at, providers_fetched_at | TMDB에서 수집한 영화 | PK id(TMDB id), INDEX(release_year), INDEX(original_language), INDEX(popularity), INDEX(release_date) |
| genres | name | TMDB 장르(한국어 이름) | PK id |
| movie_genres | movie_id, genre_id | 영화-장르 N:M | PK(movie_id, genre_id), INDEX(genre_id, movie_id) |
| people | name, profile_path | 감독·주요 출연(한국어 이름, 없으면 원어) | PK id, INDEX(name) |
| movie_credits | movie_id, person_id, role(DIRECTOR/CAST), cast_order | 영화-인물 N:M | PK(movie_id, person_id, role), INDEX(person_id) |
| tiers | user_id, movie_id, score(1~5), created_at, updated_at | 사용자 티어 | PK(user_id, movie_id)로 BR-01 보장, INDEX(movie_id, score), CHECK(score BETWEEN 1 AND 5) |
| watch_providers | name, logo_path | OTT 회사(넷플릭스 등) | PK id |
| movie_watch_providers | movie_id, provider_id, display_priority | 영화별 국내 정액제 OTT 캐시 | PK(movie_id, provider_id) |
| external_ratings | status(OK/NOT_FOUND/ERROR), imdb_rating, imdb_votes, rt_critic, rt_audience, fetched_at | MDBList 외부 평점 캐시 | PK movie_id |
| collect_logs | job_type(INITIAL_LIST/DETAIL/LATEST/WELL_KNOWN), status(RUNNING/SUCCESS/PARTIAL/FAILED), 수치 4개, message, triggered_by, started_at, finished_at | 수집 기록 | PK id, INDEX(started_at) |

설계 판단
- 영화·장르·인물·OTT 회사의 기본키로 TMDB id를 그대로 쓴다. 같은 영화를 다시 수집해도 `INSERT … ON DUPLICATE KEY UPDATE` 하나로 upsert된다(BR-43).
- 티어는 점수(1~5)만 저장한다. 평균·분포를 SQL `AVG(score)`, `GROUP BY score`로 바로 구할 수 있다.
- 우리 평균 티어는 따로 저장하지 않고 조회 때 `tiers`를 `movie_id`로 묶어 계산한다. 티어 1만 건 규모에서는 INDEX(movie_id, score)로 충분히 빠르다. 느리면 집계 테이블을 추가한다.
- 제목 검색은 `title LIKE ? OR original_title LIKE ?`(앞뒤 %)로 한다. 수천 편이라 전체 검색 비용이 작고, 한국어 부분 일치가 정확하다.
- 모든 테이블은 InnoDB, utf8mb4.

### 6.5 REST API 목록
공통: 응답은 `application/json; charset=UTF-8`. 오류는 `{"error":{"code":"LOGIN_REQUIRED","message":"로그인이 필요해요"}}`. 목록은 `{"items":[…],"page":1,"size":24,"total":1234}`. 상태를 바꾸는 요청은 JSON 본문 + `Content-Type: application/json`. 티어는 응답에서 `{"tier":"A","score":4}` 형태.

| # | 메서드 | 경로 | 요청 | 응답 예시 | 로그인 |
|---|---|---|---|---|---|
| A1 | POST | /api/auth/signup | `{"username":"dohun","password":"pass1234","displayName":"도훈"}` | 201 `{"id":21,"username":"dohun","displayName":"도훈","role":"USER","tierCount":0}` | 아니오 |
| A2 | POST | /api/auth/login | `{"username":"dohun","password":"pass1234"}` | 200 사용자 객체(A1과 같음) | 아니오 |
| A3 | POST | /api/auth/logout | 없음 | 204 | 예 |
| A4 | GET | /api/auth/me | 없음 | 200 사용자 객체 또는 `null` | 아니오 |
| M1 | GET | /api/movies | `q`(제목), `person`(인물), `genre`(장르 id), `decade`(1960 이전=`old`, 1960…2020), `lang`(ko, en …), `sort`(`avgTier`,`tierCount`,`release`,`releaseAsc`,`popularity`), `page` | 200 `{"items":[{"id":496243,"title":"기생충","year":2019,"posterPath":"/abc.jpg","genres":["코미디","스릴러","드라마"],"avgScore":4.4,"avgTier":"A","tierCount":17,"myTier":null}],"page":1,"size":24,"total":3}` | 아니오(myTier는 로그인 시) |
| M2 | GET | /api/movies/{id} | 없음. DB에 없으면 TMDB 상세를 받아 저장 후 응답 | 200 `{"id":496243,"title":"기생충","originalTitle":"기생충","releaseDate":"2019-05-30","runtime":132,"overview":"…","posterPath":"/abc.jpg","genres":[{"id":35,"name":"코미디"}],"directors":[{"id":21684,"name":"봉준호"}],"cast":[…],"stats":{"avgScore":4.4,"avgTier":"A","tierCount":17,"distribution":{"S":8,"A":6,"B":2,"C":1,"D":0}},"myTier":"S","prediction":{"available":true,"score":4.3,"tier":"A","neighborCount":6,"reason":null}}` | 아니오(myTier·prediction은 로그인 시, 아니면 `prediction.reason`="LOGIN_REQUIRED") |
| M3 | GET | /api/movies/{id}/external | 없음. 캐시 확인 후 필요하면 TMDB·MDBList 호출 | 200 `{"providers":{"status":"OK","items":[{"id":8,"name":"넷플릭스","logoPath":"/n.jpg"}],"fetchedAt":"2026-12-05T10:00:00"},"ratings":{"status":"OK","imdb":8.5,"imdbVotes":980000,"rtCritic":99,"rtAudience":90,"fetchedAt":"…"}}` | 아니오 |
| M4 | GET | /api/genres | 없음 | 200 `[{"id":28,"name":"액션"}, …]` | 아니오 |
| M5 | GET | /api/languages | 없음(DB에 있는 언어와 편수) | 200 `[{"code":"ko","name":"한국어","count":812}, …]` | 아니오 |
| M7 | GET | /api/providers | 없음(DB에 저장된 국내 정액제 OTT와 제공 영화 수) | 200 `[{"id":8,"name":"넷플릭스","logoPath":"/n.jpg","movieCount":640}, …]` | 아니오 |
| M6 | GET | /api/search/tmdb | `q`, `type`(`movie`,`person`) | 200 `{"items":[{"id":1234,"title":"…","year":2001,"posterPath":"…","inDb":false}]}` (inDb=true인 영화는 제외) | 아니오 |
| T1 | PUT | /api/tiers/{movieId} | `{"tier":"A"}` | 200 `{"movieId":496243,"tier":"A","score":4,"myTierCount":12,"movieStats":{…}}` | 예 |
| T2 | DELETE | /api/tiers/{movieId} | 없음 | 200 `{"movieId":496243,"myTierCount":11,"movieStats":{…}}` (화면이 분포를 바로 갱신하도록 통계를 함께 돌려준다) | 예 |
| T3 | GET | /api/me/tiers | `genre`, `yearFrom`, `yearTo` | 200 `{"user":{…},"tiers":{"S":[영화…],"A":[…],"B":[],"C":[],"D":[]},"count":42}` | 예 |
| T4 | GET | /api/onboarding/movies | `exclude`(이번 화면에서 "안 봤어요"로 넘긴 id 목록, 쉼표 구분) | 200 `{"items":[영화 30편],"myTierCount":4,"goal":10}` | 예 |
| R1 | GET | /api/recommendations | `genre`, `providers`(OTT 제공처 id 쉼표 구분, FR-47) | 200 `{"locked":false,"widened":false,"items":[{"movie":{…},"prediction":{"score":4.6,"tier":"S","neighborCount":5},"avgTier":"A","providers":{"status":"OK","items":[…]}}]}`. 10편 미만이면 `{"locked":true,"myTierCount":4,"goal":10}` | 예 |
| R2 | GET | /api/me/taste | 없음 | 200 `{"locked":false,"tierCount":42,"mean":3.2,"distribution":{…},"genres":{"generous":[{"name":"애니메이션","delta":0.9,"count":6}],"harsh":[…]},"directors":{…},"decades":{…}}` | 예 |
| U1 | GET | /api/users | `sort`(`match`,`tierCount`) | 200 `{"items":[{"username":"demo_action","displayName":"액션러버","isDemo":true,"tierCount":152,"match":{"percent":78,"common":34}}]}` (match는 로그인 시) | 아니오 |
| U2 | GET | /api/users/{username}/tiers | `genre`, `yearFrom`, `yearTo` | 200 `{"user":{…},"tiers":{"S":[…],…},"count":152,"match":{"percent":78,"common":34,"available":true},"differences":[{"movie":{…},"theirTier":"S","myTier":"C"}]}` | 아니오(match·differences는 로그인 시) |
| AD1 | GET | /admin/collect | 없음 | HTML(JSP): 수집 기록 20건, 통계, 수집 버튼 | 관리자 |
| AD2 | POST | /admin/collect | 폼 `action=latest` | 303 → /admin/collect (실행 중이면 메시지 표시) | 관리자 |

관리자 화면만 폼 POST(서버 렌더링)를 쓴다. AD2는 세션의 CSRF 토큰을 숨은 필드로 받아 확인한다.

### 6.6 React 화면 목록과 라우트
| 라우트 | 화면 | 주요 구성 | 사용 API | 로그인 |
|---|---|---|---|---|
| `/` | 홈 | 서비스 소개, 로그인 시 추천 상위 6편, 인기 영화, 우리 평균 상위 | A4, M1, R1 | 아니오 |
| `/signup` | 회원가입 | 입력 폼, 항목별 오류 | A1 | 아니오 |
| `/login` | 로그인 | 폼, 로그인 후 `?next=` 경로로 이동 | A2 | 아니오 |
| `/onboarding` | 온보딩 티어 보드 | 포스터 풀, S~D 칸, "안 봤어요" 칸, 진행도 n/10, 더 보기 | T4, T1, T2 | 예 |
| `/explore` | 영화 탐색 | 검색창(제목/인물 전환), 장르·연대·언어 선택, 정렬, 포스터 그리드, 페이지, "TMDB에서 더 찾기" | M1, M4, M5, M6 | 아니오 |
| `/movies/:id` | 영화 상세 | 포스터·정보, 세 점수 카드(우리 평균 / 나의 예상 / 외부 평점), 분포 막대, 내 티어 버튼, 국내 OTT. 휴대폰은 내 티어를 정보 바로 아래에 두고 세 점수를 한 줄 3칸으로 줄이며 줄거리는 4줄 + 더 보기 | M2, M3, T1, T2 | 아니오 |
| `/recommend` | 추천 | 장르 필터, OTT 필터(FR-47), 추천 카드(예상 티어, 근거 이웃 수, OTT 로고) | R1, M4, M7 | 예 |
| `/me` | 내 티어(티어표 탭) | S~D 행 드래그 편집, 장르·연도 필터, 링크 복사, 이미지로 저장(FR-46), 접었다 펴는 "더 매기기"(온보딩과 같은 아직 안 매긴 영화 목록·"안 봤어요"·다른 영화 더 보기) | T3, T4, T1, T2 | 예 |
| `/me?tab=taste` | 내 티어(취향 분석 탭) | 요약(매긴 영화·평균 나란히), 티어 분포, 후한/박한 장르·감독·연대 막대 | R2 | 예 |
| `/me/tiers`, `/me/taste` | 옛 주소 | 각각 `/me`, `/me?tab=taste`로 바꿔 연다 | | |
| `/users` | 사용자 목록 | 일치도·평가 수, 테스트 데이터 배지, 닉네임·아이디 검색, 24명씩 더 보기 | U1 | 아니오 |
| `/u/:username` | 다른 사람 티어표(공유 링크 대상) | S~D 행, 장르·연도 필터, 일치도, 나와 다르게 평가한 영화, 이미지로 저장(FR-46) | U2 | 아니오 |
| `*` | 404 | | | |

화면 공통: 상단 내비게이션(탐색, 추천, 내 티어, 사용자, 로그인 상태. 768px 미만에서는 로고와 로그인 상태만 두고 화면 아래 고정 탭 바로 탐색·추천·내 티어·사용자를 보여준다. 로그인 전에는 내 티어 대신 로그인), 하단 출처 표기(NFR-11). 로그인 필요 라우트는 `RequireAuth` 컴포넌트가 A4 결과를 보고 `/login?next=…`로 보낸다. 서버도 401을 주므로 화면 검사는 편의용이다.

### 6.7 핵심 처리 흐름

예상 티어 계산(FR-40)
```mermaid
sequenceDiagram
    participant R as React
    participant C as RecommendServlet
    participant S as RecommendService
    participant T as TierDAO
    participant M as TasteMath
    participant V as MovieDAO
    R->>C: GET /api/recommendations
    C->>C: 세션 확인(없으면 401)
    C->>S: recommend(userId, genre)
    S->>T: findAllScores()  전체 (user, movie, score)
    S->>M: 사용자별 평균 μ, 보정 점수 d
    S->>M: 나와 각 사용자 유사도(공통 5편 이상), 축소 sim′
    S->>M: 내가 안 매긴 영화마다 이웃(sim′>0.1, 최대 20) 예측 p = μ + 가중평균 × n/(n+3)
    S->>S: 이웃 2명 이상만, p 내림차순, A 이상 30편(BR-20~22)
    S->>V: 영화 정보·평균 티어 조회
    S->>S: 상위 12편 OTT 캐시 확인·갱신(ExternalInfoService)
    S-->>C: 추천 목록
    C-->>R: JSON
```

초기 수집(FR-30, 31)
```mermaid
sequenceDiagram
    participant A as CollectMain / 관리자 화면
    participant S as CollectService
    participant X as TmdbApiService
    participant D as MovieDAO 등
    participant L as CollectLogDAO
    A->>S: runInitial()
    S->>L: RUNNING 기록 생성(BR-46)
    S->>X: genre/movie/list
    X-->>S: TmdbGenreList(Gson)
    S->>D: genres upsert
    loop 수집 대상 목록 × 페이지
        S->>X: discover / top_rated / trending (language=ko-KR)
        X-->>S: TmdbPage<TmdbMovie>
        S->>D: movies·movie_genres upsert, 신규/갱신 수 누적
    end
    loop detail_fetched_at IS NULL 영화
        S->>X: movie/{id}?append_to_response=credits,watch/providers
        X-->>S: TmdbMovieDetail
        S->>D: runtime·imdb_id, 감독·출연, KR flatrate OTT 저장
    end
    S->>L: SUCCESS / PARTIAL / FAILED, 수치 기록
```

### 6.8 외부 API 정리(보고서 3.1용)
| 항목 | TMDB | MDBList |
|---|---|---|
| API 명칭 | The Movie Database API v3 | MDBList API |
| 제공 기관 | TMDB(themoviedb.org) | MDBList(mdblist.com) |
| 공식 사이트 | https://www.themoviedb.org | https://mdblist.com |
| API 문서 | https://developer.themoviedb.org/reference | https://api.mdblist.com/docs |
| 사용 기능 | genre/movie/list, discover/movie, movie/top_rated, trending/movie/week, movie/{id}(credits, watch/providers), search/movie, search/person, person/{id}(movie_credits) | `GET https://api.mdblist.com/tmdb/movie/{tmdbId}?apikey=키` → `ratings` 배열의 source `imdb`(10점, votes), `tomatoes`(로튼토마토 평론가 %), `popcorn`(로튼토마토 관객 %). 없는 영화는 404 `{"error":"Item not found"}`, 잘못된 키는 401 |
| 데이터 형식 | JSON | JSON |
| 인증 | v3 API Key(쿼리 `api_key`) | API Key(쿼리 `apikey`) |
| 사용량 제한 | 초당 약 50건 수준(공식 안내 기준, 서버는 20건 이하로 조절) | 하루 1,000건(응답 헤더 `x-ratelimit-limit: 1000`, 캐시로 절약) |

### 6.9 설정과 실행 환경
| 항목 | 값 |
|---|---|
| 설정 읽기 | 환경변수 MOVIETIER_ENV가 가리키는 파일(KEY=VALUE) → 없으면 같은 이름의 환경변수. 저장소에는 값이 빈 `.env.example`만 둔다 |
| 개발 실행 | Tomcat: CATALINA_HOME=~/.local/opt/tomcat11, CATALINA_BASE=`.run/tomcat`(HTTP 18480, shutdown 18405). Vite dev: 5174, `/api`·`/admin` 프록시 |
| 배포 경로 | WAR를 ROOT로 배포해 컨텍스트 경로 `/` 사용(React Router·공유 링크 주소를 단순하게 유지, movietier.kdhoon.me 루트와 일치) |
| 빌드 | `mvn package`가 exec-maven-plugin으로 `frontend/`에서 `npm ci`·`npm run build`를 실행하고, maven-war-plugin이 `frontend/dist`를 WAR 루트에 넣는다 |
| git 제외 | `.run/`, `target/`, `frontend/node_modules/`, `frontend/dist/`, `.env`, `*.env` |

### 6.10 화면 디자인 규칙
포스터가 주인공인 어두운 극장 화면. 장식은 줄이고 포스터·티어 색이 눈에 띄게 한다. Bootstrap 5를 Sass로 가져와 아래 변수로 자체 테마(`frontend/src/styles/theme.scss`)를 만들고, 관리자 JSP도 같은 CSS를 쓴다.

| 항목 | 규칙 |
|---|---|
| 배경·면 | 배경 `#0c0c11`, 카드 면 `#16161e`, 한 단계 위 면 `#1f1f2a`, 테두리 `#2b2b38` |
| 글자 | 본문 `#ece8e1`, 보조 `#9b98a6`. 제목은 굵게(700), 본문 16px, 보조 14px |
| 포인트 색 | 극장 조명 호박색 `#f3a83b` 하나. 주요 버튼·선택 상태·링크 강조에만 쓴다. 버튼 글자는 검정 |
| 티어 색 | S `#ff5468`(빨강) · A `#ff9a3d`(주황) · B `#ffd65a`(노랑) · C `#62cf8b`(초록) · D `#58a6ff`(파랑). 티어 행 왼쪽 띠, 티어 배지, 분포 막대에 같은 색을 쓴다 |
| 글꼴 | Pretendard Variable(npm 패키지로 프로젝트에 포함, CDN 없음) |
| 모서리 | 카드 14px, 버튼·입력 10px, 포스터 8px, 배지 6px |
| 간격 | 4px 단위(Bootstrap spacer 1rem=16px). 화면 좌우 여백 휴대폰 16px, 데스크톱 24px. 포스터 그리드 간격 12px |
| 그림자 | 카드·떠 있는 메뉴만 `0 10px 30px rgba(0,0,0,.45)` |
| 포스터 그리드 | 휴대폰(412px) 3열, 태블릿 4~5열, 데스크톱 6열. 포스터 비율 2:3, 없으면 제목을 쓴 빈 포스터 |
| 컴포넌트 | 상단 내비(로고 + 메뉴), 휴대폰 하단 탭 바, 하단 출처 표기, 포스터 카드(포스터·제목·연도·티어 배지), 티어 배지, 티어 행(색 띠 + 포스터 줄), 점수 카드, 분포 막대, 칩 필터(장르·OTT), 토스트 |
| 상태 화면 | 모든 화면에 불러오는 중(포스터 모양 뼈대), 오류(문구 + 다시 시도), 빈 화면(문구 + 다음 행동 버튼). 잠긴 기능은 "티어 n편 더 매기면 열려요"처럼 푸는 방법을 쓴다 |
| 티어 매기기 | 데스크톱은 끌어다 놓기, 휴대폰은 길게 눌러 끌기(터치 센서) 또는 포스터를 눌러 S~D를 고르는 선택창 |
| 누르기 영역 | 휴대폰(768px 미만)에서 버튼·입력칸·칩·페이지 번호·하단 탭은 높이 44px 이상. 글 속 링크는 글 흐름을 지키려고 예외 |
| 테스트 사용자 | 이름 옆에 "테스트 사용자" 배지(테두리만 있는 회색 배지) |

## 7. 구현 단계 계획(STEP 3)

원칙: 단위마다 서버를 실제로 띄우거나 테스트를 돌려 완료 조건을 확인하고 커밋한다. 백엔드를 먼저 끝까지 만들고(3-① ~ 3-⑩), 그 다음 화면(3-⑪ ~ 3-⑮), 마지막에 통합(3-⑯).

| 단위 | 내용 | 완료 조건 | 확인 방법 |
|---|---|---|---|
| 3-① 프로젝트 뼈대 | pom.xml(Servlet, JSP, JSTL, mysql-connector-j, Gson, jBCrypt, JUnit 5), 패키지 구조, AppConfig, DBUtil, JsonUtil, ApiServlet, EncodingFilter, `/api/health`(DB 연결 확인), .gitignore, .env.example, `.run/` Tomcat 실행 스크립트 | `mvn package` 성공, Tomcat 18480에서 `/api/health`가 `{"db":"ok"}` | `curl -s localhost:18480/api/health` |
| 3-② 스키마와 TMDB 연동 | db/schema.sql, TmdbApiService(HttpClient, 속도 조절, 429 재시도), TMDB Gson 모델, GenreDAO | 스키마 적용, 장르 19개 저장, 인기 영화 1페이지를 Gson으로 파싱한 결과 출력 | `mysql … SHOW TABLES`, JUnit 파싱 테스트(저장된 TMDB 응답 샘플 JSON 사용), 장르 수 SQL |
| 3-③ 초기 수집 | CollectService 목록 수집·upsert, CollectLogDAO, CollectMain | movies 3,000편 이상, ko 500편 이상, 재실행 시 증가 없음, 수집 기록 SUCCESS/PARTIAL | `SELECT COUNT(*) …` 두 번 실행 비교, collect_logs 조회 |
| 3-④ 상세 보강 | movie/{id}?append_to_response=credits,watch/providers 파싱, 감독·출연·OTT·imdb_id 저장 | 감독 있는 영화 95% 이상, 기생충 감독 = 봉준호 | SQL 비율 조회, 특정 영화 조회 |
| 3-⑤ 회원 | UserDAO, AuthService, AuthServlet(A1~A4), 세션 ID 재발급 | AC-01-1~3, AC-02-1~3, AC-03-1 | curl(쿠키 저장)으로 가입·로그인·me·로그아웃, DB에서 해시 확인 |
| 3-⑥ 탐색·상세 | MovieDAO 검색·필터·정렬·페이지 SQL, MovieService, MovieServlet(M1, M2, M4, M5), TmdbSearchServlet(M6) | AC-20-1·2, AC-21-1, AC-22-1~3, AC-23-1, 탐색 1초 이내 | curl 결과와 같은 조건 SQL 대조, `curl -w '%{time_total}'` |
| 3-⑦ 티어 | TierDAO, TierService(DB에 없는 영화 저장 포함), TierServlet(T1~T4) | AC-10-1~4, AC-11-1, AC-23-2 | curl + DB 조회 |
| 3-⑧ 계산 엔진 | TasteMath(보정, 유사도, 축소, 예측, 일치도) | AC-40-1·2, AC-43-1 | JUnit: 손계산 예제(사용자 4명·영화 8편) 결과를 테스트에 적고 비교 |
| 3-⑨ 시연 데이터 | DemoDataService, DemoSeedMain: 취향 그룹 5개 × 4명, 그룹별 장르·연대 선호와 점수 기준 차이·잡음, 인기 상위 400편 안에서 80~200편 평가, 고정 시드. 그중 공통 영화 60편(투표 수 상위 45 + 한국 15)은 영화마다 0.8 + 좋아하는 장르 수 × 0.06(최대 0.97) 확률로 보고, 나머지 편수를 그룹 취향 가중 추출로 채운다. 새 사용자의 온보딩 첫 묶음(많이 매긴 순)이 이 공통 영화가 되어 10편만 매겨도 같이 본 영화가 충분하다. 2차(DemoCrowd): 취향 묶음 13개(액션·SF, 드라마·로맨스, 공포·스릴러, 애니·가족, 고전·작품성, 로맨스, 공포, SF·판타지, 애니메이션, 코미디, 한국 영화, 예술 영화, 이것저것) 105명. 사람마다 후한 정도(정규분포, ±0.9), 작품성 가중치, 좋아하는 연대(묶음 중심 ± 8년)와 그 강도, 한국 영화 선호, 덤으로 좋아하는 장르 하나가 다르다. 편수는 60% 30~80편, 12% 80~150편, 28% 150~300편. 투표 수 상위 60편은 순위에 따라 0.52~0.28 확률로 보고, 나머지는 유명할수록(투표 3,000표 이상은 완만하게, 그 아래는 가파르게 줄어드는 가중치) 많이 뽑는다. 끝으로 투표 3,000표 이상인데 3명 미만이 매긴 영화는 많이 매기는 사람·그 장르를 좋아하는 사람부터 더 매기게 채운다. 매긴 시각은 2026-12-05 21:00 이전 90일 안에서 가입 직후에 몰리게 흩는다 | AC-50-1~3 | SQL로 사용자·티어 수, 같은 그룹/다른 그룹 일치도 평균 비교(JUnit 또는 SQL+계산 출력) |
| 3-⑩ 추천·취향·사용자·외부 정보 | RecommendService(R1), TasteService(R2, U1, U2), MdbListApiService, ExternalInfoService(M3), 상세의 prediction | AC-40-3, AC-41-1·2·4, AC-42-1·2, AC-45-1·2, AC-16-2, AC-17-1~3, 추천 2초 이내 | curl, 캐시 두 번째 조회 시 외부 호출 없음(서버 로그), SQL 대조 |
| 3-⑪ 관리자 JSP | AdminCollectServlet, collect.jsp(JSTL), StatsService, 최신 수집(백그라운드, 동시 실행 방지), 관리자 지정 SQL | AC-34-1·2, AC-32-1·2 | curl로 권한별 상태 코드, Playwright로 관리자 화면 캡처와 수집 실행 |
| 3-⑫ 화면 기반 | Vite + React + TS + React Router, Bootstrap Sass 자체 테마, API 클라이언트(타입 정의), 레이아웃·내비·출처 표기, 로그인·가입 화면, RequireAuth | `npm run build`·`tsc` 오류 없음, 가입→로그인→로그아웃이 브라우저에서 동작 | Playwright로 가입·로그인 흐름, 캡처 |
| 3-⑬ 온보딩 | dnd-kit 티어 보드, 진행도, 안 봤어요, 더 보기 | AC-12-1~4 | Playwright 드래그 후 새로고침해 유지 확인, 캡처 |
| 3-⑭ 탐색·상세 화면 | 탐색 필터·정렬·페이지, TMDB 더 찾기, 상세의 세 점수·분포·OTT·내 티어 | AC-15-1~4, AC-16-1, 탐색 화면 조건 조합 동작 | Playwright, 캡처 |
| 3-⑮ 추천·티어표·취향·사용자 화면 | 추천(OTT 필터 FR-47, 서버 R1 providers 파라미터·M7 포함), 내 티어표(드래그·필터·링크 복사·PNG 저장 FR-46), 취향 분석, 사용자 목록, /u/:username | AC-13-1·2, AC-14-1·2, AC-41-3, AC-44-1, AC-45-2, AC-46-1, AC-47-1~3 | Playwright(비로그인 창에서 공유 링크 열기 포함), 캡처 |
| 3-⑯ 통합 빌드 | exec-maven-plugin으로 프론트 빌드 포함, SpaFallbackFilter, WAR 하나로 실행 | AC-N01, AC-N07 | 깨끗한 상태에서 `mvn package` → Tomcat 배포 → `/`, `/movies/496243` 새로고침, `/admin/collect` 확인, 응답 시간 측정 |
