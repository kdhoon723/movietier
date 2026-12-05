<!-- 20241476-김도훈-(2026-12-05) -->

# MovieTier 테스트 케이스

요구사항(docs/requirements.md)의 기능(FR), 비기능(NFR), 업무 규칙(BR), 예외(EX), 수용 기준(AC)을 테스트 케이스로 옮긴 표다. 실행 결과는 [test-results.md](test-results.md)에 있다.

## 실행 방법

| 구분 | 방법 | 실행 |
|---|---|---|
| API | curl로 요청하고 응답·DB를 확인 | `scripts/tc-api.sh` (개발 Tomcat 실행, 시연 데이터 적재 상태) |
| 설정 | 설정 파일에서 키를 빼거나 바꾼 사본으로 개발 Tomcat을 다시 시작해 확인, 끝나면 원래 설정으로 되돌림 | `scripts/tc-env.sh` |
| 화면 | Playwright로 실제 브라우저(데스크톱 1280px, 휴대폰 412px·360px)에서 조작 | Playwright MCP로 실행, 결과는 test-results.md |
| JUnit | 계산·파싱·재시도 규칙 단위 테스트 | `mvn test` |
| 도구 | 명령줄 수집·시드 도구를 다시 돌리고 SQL로 확인 | README의 수집·시드 명령 |

테스트용 계정은 `tc_`로 시작하는 아이디로 만들고 끝나면 지운다(티어는 계정과 함께 지워진다).


## 회원

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-01 | FR-01, AC-01-1, NFR-05 | 없는 아이디 | POST /api/auth/signup | tc_user / pass1234 / TC사용자 | 201, 사용자 정보, DB password_hash가 `$2a$`로 시작 | API |
| TC-02 | AC-01-2, EX-E01 | TC-01 가입됨 | 같은 아이디로 다시 가입 | tc_user | 409 DUPLICATE_USERNAME "이미 사용 중인 아이디예요" | API |
| TC-03 | AC-01-3, EX-E02 | - | 가입 | 비밀번호 abc | 400 INVALID_INPUT, 비밀번호 규칙 안내 | API |
| TC-04 | EX-E02 | - | 가입 | 아이디 "tc bad!" | 400, 아이디 규칙 안내 | API |
| TC-04b | EX-E02 | - | 가입 | 닉네임 빈 값 | 400, 닉네임 규칙 안내 | API |
| TC-05 | FR-02, AC-02-1, AC-02-3 | 이미 세션이 있는 상태 | 같은 쿠키로 다시 로그인 → /api/auth/me | tc_user / pass1234 | 200, me가 tc_user, JSESSIONID가 바뀜(세션 고정 방지) | API |
| TC-06 | AC-02-2, EX-E03 | - | 틀린 비밀번호, 없는 아이디로 각각 로그인 | tc_user/wrongpass, tc_nobody | 둘 다 401이고 메시지가 같음 | API |
| TC-07 | FR-03, AC-03-1 | 로그인 상태 | 로그아웃 → me → PUT /api/tiers/496243 | - | 204, me = null, 티어 저장 401 | API |
| UI-01 | AC-01-3 | - | 가입 화면에서 비밀번호 abc로 가입 | abc / abc | 비밀번호 입력 아래에 이유가 보임 | 화면 |
| UI-02 | AC-01-4, FR-04 | - | 올바른 값으로 가입 | tc_ui / pass1234 | /onboarding으로 이동, 메뉴에 "닉네임 · 티어 0편" | 화면 |
| UI-09 | EX-E04, EX-E03 | 비로그인 | /me/tiers(옛 주소) 열기 → 틀린 비밀번호 → 맞는 비밀번호 | - | /login?next=/me, 오류 문구, 로그인 후 /me(내 티어 > 티어표)로 복귀 | 화면 |

## 티어 저장·삭제

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-10 | FR-10, AC-10-1 | 로그인 | PUT /api/tiers/{id} | {"tier":"A"} | 200, DB에 한 줄 score 4 | API |
| TC-11 | AC-10-2 | TC-10 | 같은 영화 다시 PUT | {"tier":"S"} | 줄 수 1 그대로, score 5 | API |
| TC-12 | AC-10-3, EX-E02 | 로그인 | PUT | {"tier":"F"} | 400 INVALID_INPUT | API |
| TC-13 | AC-10-4, NFR-06 | 비로그인 | PUT | {"tier":"A"} | 401 LOGIN_REQUIRED | API |
| TC-14 | FR-11, AC-11-1 | TC-11 | DELETE /api/tiers/{id} | - | 줄 없음, 응답의 영화 티어 수 1 감소 | API |
| TC-15 | NFR-09 | 로그인 | PUT, 본문이 JSON 아님(Content-Type은 json) | tier=A | 400 INVALID_INPUT | API |
| TC-16 | NFR-05 | 로그인 | PUT, 폼 형식 본문 | application/x-www-form-urlencoded | 415 UNSUPPORTED_MEDIA_TYPE | API |
| TC-28 | FR-23, AC-23-2, BR-48, EX-E07 | 로그인, TMDB 검색 결과 중 DB에 없는 영화 | PUT /api/tiers/{TMDB id} | {"tier":"B"} | 200, movies.source = SEARCH로 저장되고 티어 저장 | API |
| TC-29 | EX-E06 | 로그인 | PUT /api/tiers/999999999 | {"tier":"A"} | 404 MOVIE_NOT_FOUND, 저장 안 됨 | API |
| TC-44 | EX-E07 | TMDB 키 없음, 로그인 | DB에 없는 영화에 PUT | {"tier":"A"} | 502, 티어 저장 안 됨 | 설정 |

## 탐색·검색·필터·정렬

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-20 | FR-20, AC-20-1, NFR-12 | - | GET /api/movies | q=기생충 | 결과에 기생충 | API |
| TC-21 | AC-20-2 | - | GET /api/movies | person=봉준호 | 봉준호 참여 영화가 나오고 편수가 SQL과 같음 | API |
| TC-22 | FR-21, AC-21-1 | - | GET /api/movies | genre=애니메이션, decade=2010, lang=ja | total이 같은 조건 SQL 결과와 같음 | API |
| TC-23 | FR-22, AC-22-1, BR-07 | - | GET /api/movies 1~3쪽, 경계 쪽 | sort=avgTier | 반올림 전 평균 기준 SQL 순서와 같음, 3표 이상이 앞·3표 미만이 뒤 | API |
| TC-24 | AC-22-2 | - | GET /api/movies | sort=release page=2, sort=tierCount | 개봉일 내림차순, 티어 수 내림차순 | API |
| TC-25 | AC-22-3, EX-E02 | - | GET /api/movies | sort=foo, genre=abc, decade=1234 | 모두 400 | API |
| TC-26 | 3.입력 규칙(페이지) | - | GET /api/movies | page=9999 | 200, 빈 목록 | API |
| TC-27 | FR-23, AC-23-1 | - | GET /api/search/tmdb | q=기생충, type=movie | DB에 있는 영화는 목록에 없음(inDbCount로만 알림) | API |
| TC-93 | NFR-05 | - | GET /api/movies | q=' OR 1=1 --  | 200, 0편(글자 그대로 검색) | API |
| UI-13 | FR-20, FR-22 | - | /explore?q=기생충 → 새로고침 | 기생충 | 결과가 보이고 새로고침 후에도 검색어 유지 | 화면 |
| UI-14 | FR-20 | - | 없는 제목 검색 | zzqqxxnotamovie | 결과 없음 안내 | 화면 |

## 영화 상세(세 점수, OTT, 외부 평점)

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-30 | FR-15, AC-15-1 | - | GET /api/movies/496243 | - | 제목·개봉일·장르·감독(봉준호)·출연·포스터 | API |
| TC-31 | AC-15-2 | - | GET /api/movies/496243와 SQL 집계 | - | 분포·티어 수·평균이 SQL과 같음 | API |
| TC-32 | AC-15-3, BR-17 | 비로그인 / 1편 매긴 사용자 | GET /api/movies/496243 | - | reason = LOGIN_REQUIRED / NOT_ENOUGH_TIERS | API |
| TC-33 | EX-E06 | - | GET /api/movies/999999999 | - | 404 MOVIE_NOT_FOUND | API |
| TC-34 | FR-16, AC-16-1 | - | GET /api/movies/496243/external | - | OTT에 넷플릭스 | API |
| TC-35 | FR-17, AC-17-1 | - | GET /api/movies/496243/external | - | IMDb 평점, 로튼토마토 점수 | API |
| TC-36 | EX-E11 | 국내 OTT가 없는 영화 | GET external | - | OTT 빈 목록(정상 200) | API |
| TC-37 | EX-E10 | IMDb ID 없는 영화 | GET external | - | ratings.status = NOT_FOUND | API |
| TC-38 | AC-16-2, BR-49 | providers_fetched_at을 비운 영화 | external 두 번 조회, 서버 로그 확인 | - | 1회차만 "TMDB OTT 갱신" 로그, 시각 저장 | 설정 |
| TC-39 | AC-17-2, BR-50 | 외부 평점 캐시 없는 영화 | external 두 번 조회, 서버 로그 확인 | - | 1회차만 "MDBList 호출" 로그 | 설정 |
| TC-40 | AC-17-3, EX-E09 | MDBLIST_API_KEY 없는 설정 | external, 상세 조회 | - | ratings.status = ERROR, OTT·상세는 정상 | 설정 |
| TC-41 | BR-50 | TC-40 | external 다시 조회 | - | 오류 캐시가 그대로(다시 요청 안 함) | 설정 |
| UI-10 | AC-15-1 | - | /movies/496243 | - | 제목·개봉일·장르·감독·출연·포스터 | 화면 |
| UI-11 | FR-15~17, AC-16-1, AC-17-1 | 비로그인 | /movies/496243 | - | 우리 평균 카드가 API와 같음, 예상 카드에 로그인 안내, 외부 평점 IMDb·로튼토마토, OTT 로고 | 화면 |
| UI-16 | AC-15-3 | tester01(10편 이상) | /movies/315635 | - | 예상 티어와 "n명 기준"이 API와 같음 | 화면 |
| UI-17 | AC-15-4 | tester01 | /movies/496243에서 내 티어 S→D→S | - | 분포가 새로고침 없이 바뀌고 되돌아옴 | 화면 |

## 온보딩

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| UI-03 | FR-12, AC-12-1 | 새 사용자 | /onboarding | - | 포스터 30편, 진행도 0/10 | 화면 |
| UI-04 | AC-12-2 | UI-03 | 포스터를 마우스로 A칸에 끌어 놓기 → 새로고침 | - | A칸에 그대로 있음 | 화면 |
| UI-05 | AC-12-4 | UI-04 | 포스터를 "안 봤어요"에 놓기 → 다른 영화 더 보기 | - | 저장 안 됨, 새 묶음에 다시 안 나옴, 이전 묶음과 겹침 0 | 화면 |
| UI-06 | AC-12-3 | UI-05 | 포스터를 눌러 선택창으로 9편 더 매기기 | - | 9/10에서 버튼 막힘, 10/10에서 "추천 보러 가기" 활성 | 화면 |
| UI-07 | FR-10 | UI-06 | /api/me/tiers | - | 10편 저장 | 화면 |
| TC-101 | FR-12, AC-12-1 | 새 계정 | GET /api/onboarding/movies | - | 30편, 앞 20편과 뒤 한국 영화 10편이 각각 MovieTier 티어 수 내림차순 | API |

## 예상 티어·추천·OTT 필터

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-50 | AC-40-3, EX-E13, BR-32 | 9편 매긴 사용자 | 추천·취향·상세 조회 | - | 추천 locked, 진행 9/10, 취향 locked(분포는 표시), 상세 NOT_ENOUGH_TIERS | API |
| TC-51 | FR-41, AC-41-1 | 이웃이 있는 사용자(tc_rich: demo_action1 티어 복사) | GET /api/recommendations | - | 내가 매긴 영화 없음 | API |
| TC-52 | AC-41-2, BR-21 | TC-51 | 같은 응답 | - | 예상 점수 내림차순 | API |
| TC-53 | AC-41-3, BR-23 | TC-51 | 같은 응답 | - | 모든 항목에 OTT 목록(없으면 빈 목록) | API |
| TC-54 | AC-41-4 | TC-51 | GET /api/recommendations | genre=SF | 모두 SF | API |
| TC-55 | FR-47, AC-47-1 | TC-51 | GET /api/recommendations | providers=8(넷플릭스) | 모두 넷플릭스 제공 | API |
| TC-56 | AC-47-2, BR-24 | TC-51 | GET /api/recommendations | providers=8,337 | 모두 둘 중 하나, 디즈니+만 있는 영화 포함 | API |
| TC-57 | AC-47-3 | TC-51 | 0편이 되는 장르+OTT 조합으로 조회(OTT는 영화가 적은 곳부터 찾음) | genre=…, providers=… | 빈 목록, 대신 보여주는 목록도 없음 | API |
| TC-58 | EX-E12 | 10편 모두 아무도 안 매긴 영화로 매긴 사용자 | GET /api/recommendations | - | 추천 0편, fallback에 내가 안 매긴 우리 평균 상위 영화 | API |
| TC-J1 | FR-40, AC-40-1, AC-40-2, AC-43-1, BR-10~16, BR-25 | 손계산 예제(사용자 4명·영화 8편) | TasteMathTest 13개 | - | 평균·유사도·축소·예상 점수·일치도가 손계산과 소수 셋째 자리까지 같음 | JUnit |
| UI-08 | EX-E12 | 10편 매긴 새 사용자, 비슷한 사용자 없음 | /recommend | - | "아직 추천할 영화가 없어요. 티어를 더 매겨 보세요"와 "대신 우리 평균 상위 영화" | 화면 |
| UI-18 | AC-41-3 | tester01 | /recommend | - | 카드마다 OTT 로고 또는 "국내 정액제 OTT 정보 없음" | 화면 |
| UI-19 | AC-41-4 | tester01 | 장르 칩 SF | - | 모두 SF | 화면 |
| UI-20 | AC-47-1 | tester01 | OTT 칩 넷플릭스 | - | 모두 넷플릭스 로고 | 화면 |
| UI-21 | AC-47-2 | UI-20 | OTT 칩 디즈니+ 추가 | - | 모두 둘 중 하나, 디즈니+만 있는 영화 포함 | 화면 |
| UI-22 | AC-47-3 | UI-21 | 결과가 0편이 되는 장르 칩 | - | "이 OTT에서 볼 수 있는 추천 영화가 없어요" | 화면 |

## 취향 분석

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-60 | FR-42, AC-42-1, BR-30 | TC-51 | GET /api/me/taste와 SQL | - | 후하게 주는 장르 1위의 보정 점수 평균·편수가 SQL과 같음 | API |
| TC-61 | AC-42-2, BR-31 | TC-51 | 같은 응답 | - | 장르·연대 3편, 감독 2편 미만 항목 없음 | API |
| UI-30 | FR-42 | 10편 이상 매긴 계정 | /me?tab=taste(내 티어 > 취향 분석) | - | 평가 수와 후한 장르 1위가 API와 같음 | 화면 |

## 다른 사람 티어표·일치도·공유·PNG

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-70 | FR-44, FR-43, NFR-13 | 로그인 | GET /api/users | - | 일치도 내림차순, 테스트 사용자 전원(DB의 is_demo 수와 같음) 표시 | API |
| TC-71 | FR-44 | 비로그인 | GET /api/users | sort=tierCount | 평가 수 내림차순, 일치도 없음 | API |
| TC-72 | FR-45, AC-45-1 | - | GET /api/users/demo_action3/tiers | genre=액션, 2010~2019 | 모두 조건에 맞음 | API |
| TC-73 | AC-45-2, AC-44-1, BR-27 | 로그인(TC-51) | GET /api/users/demo_action3/tiers | - | 일치도 %, 다르게 평가한 영화 5편, demo=true | API |
| TC-74 | EX-E14, BR-26 | 같이 평가 5편 미만 사용자 | 같은 요청 | - | percent = null, common < 5 | API |
| TC-75 | EX-E15 | - | GET /api/users/nobody_here/tiers | - | 404 USER_NOT_FOUND | API |
| TC-76 | AC-14-2 | 비로그인 | GET /api/users/{아이디}/tiers | - | 200, 티어표, match = null | API |
| TC-77 | FR-13, AC-13-1 | TC-51 | GET /api/me/tiers | genre=드라마 | 모두 드라마 | API |
| UI-23 | AC-13-1 | 10편 이상 매긴 계정 | /me 티어표 탭, 장르 드라마 | - | 화면 편수 = API 편수, 모두 드라마 | 화면 |
| UI-24 | AC-13-2 | tester01 | B행 포스터를 D행으로 끌기 → 선택창으로 B 복구 | - | D로 저장된 뒤 B로 되돌아옴 | 화면 |
| UI-25 | FR-14, AC-14-1 | tester01 | 링크 복사 | - | 클립보드 {사이트}/u/tester01, 토스트 | 화면 |
| UI-26 | FR-46, AC-46-1 | 10편 이상 매긴 계정 | /me 티어표 탭, 이미지로 저장 | - | movietier-아이디-날짜.png, 열면 S~D 행·포스터·아이디·날짜 | 화면 |
| UI-27 | AC-45-2, AC-44-1 | tester01 | /u/demo_action3 | - | 일치도, 다르게 평가한 영화 5편, 테스트 사용자 배지 | 화면 |
| UI-28 | AC-45-1 | UI-27 | 장르 액션, 2010~2019 | - | 화면 편수 = API 편수, 모두 조건 맞음 | 화면 |
| UI-29 | FR-44, NFR-13 | tester01 | /users | - | 일치도와 테스트 사용자 배지 20개 | 화면 |
| UI-31 | AC-14-2 | 비로그인 창 | /u/tester01 | - | 티어표와 "로그인하면 일치도" 안내 | 화면 |
| UI-32 | AC-46-1 | UI-31 | 이미지로 저장 | - | PNG 내려받기, 열어서 내용 확인 | 화면 |

## 관리자 수집

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-80 | AC-34-1, EX-E05, NFR-06 | 비로그인 / 일반 회원 | GET·POST /admin/collect | - | 비로그인 302 → /login?next=/admin/collect, 일반 회원 GET 403 JSP, POST 403 | API |
| TC-81 | FR-34, AC-34-2, NFR-03 | 관리자 | GET /admin/collect | - | 서버에서 그린 수집 기록 표와 통계(영화 수 3,681 형식) | API |
| TC-82 | FR-34(보안) | 관리자 | POST /admin/collect | csrfToken=wrong | 400 | API |
| TC-83 | FR-32, AC-32-1, FR-33 | 관리자 | 최신 영화 수집 POST → 끝날 때까지 기다림 | action=latest, 올바른 토큰 | 303, LATEST 기록이 RUNNING → SUCCESS/PARTIAL, 요청·신규·갱신·실패·시간 | API |
| TC-84 | AC-32-2, EX-E16, BR-46 | TC-83 진행 중 | 1초 뒤 다시 POST | - | "이미 수집이 진행 중이에요", LATEST 기록은 1건만 | API |
| TC-85 | FR-30, AC-30-1 | 초기 수집 완료 | SQL | - | 영화 3,000편 이상, 한국어 500편 이상 | API |
| TC-87 | FR-31, AC-31-1 | 상세 보강 완료 | SQL | - | 감독 있는 영화 95% 이상 | API |
| TC-88 | FR-33, AC-30-3 | - | SQL | - | 끝난 수집 기록 모두 요청·신규·갱신·실패 수와 종료 시각 | API |
| TC-96 | AC-30-2, BR-43 | 영화 3,681편 | mvn exec:java -Dexec.args=initial 다시 실행 | - | movies 수 그대로, 기록 신규 0 | 도구 |
| TC-103 | AC-30-2, BR-43 | 투표 1,000표 이상 영화 수집 완료 | mvn exec:java -Dexec.args=wellknown 다시 실행 | - | movies 수 그대로, WELL_KNOWN 기록 신규 0·실패 0, 이어지는 상세 보강 0편 | 도구 |
| TC-42 | EX-E19 | TMDB_API_KEY 없는 설정 | GET /api/search/tmdb | q=Barbie | 502 TMDB_UNAVAILABLE "TMDB 설정이 없어요" | 설정 |
| TC-45 | EX-E19 | TMDB 키 없음, 관리자 | GET /admin/collect | - | 경고 문구, 수집 버튼 disabled | 설정 |
| UI-36 | FR-34, NFR-04 | 관리자 계정 | 비로그인으로 /admin/collect → 로그인 | - | 로그인 후 JSP 화면, React와 같은 테마 CSS(/assets/app-해시.css) | 화면 |

## 새 사용자 추천(10편만 매긴 경우)

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| UI-38 | AC-12-5, FR-41, FR-40 | 시연 데이터, 새 계정 | 화면에서 가입 → 온보딩 첫 묶음에서 액션·SF·모험은 S/A, 드라마·로맨스·음악은 C/D로 정확히 10편 → 추천 보러 가기 → 추천 1위 영화 상세 | 액션·SF 좋아함 | 대체 화면이 아니라 예상 티어 추천, 이웃 2명 이상, 상위 5편이 액션·SF·모험 위주, 상세에 예상 티어와 이웃 수 | 화면 |
| UI-39 | AC-12-5, FR-41, FR-40 | 같음 | 같은 절차, 드라마·로맨스·음악은 S/A, 액션·공포·SF는 C/D | 드라마·로맨스 좋아함 | 같음(상위 5편이 드라마 위주) | 화면 |
| UI-40 | AC-12-5, FR-41, FR-40 | 같음 | 같은 절차, 공포·스릴러·미스터리·범죄는 S/A, 가족·애니메이션·로맨스는 C/D | 공포·스릴러 좋아함 | 같음(상위 5편이 스릴러·범죄·미스터리 위주) | 화면 |

## 화면 구성 정리·휴대폰 화면

내 티어표와 취향 분석을 /me 한 화면의 두 탭으로 합치고, 티어표 탭 아래에 온보딩과 같은 "아직 안 매긴 영화" 목록을 붙이고, 휴대폰(768px 미만)은 하단 탭 바를 쓰게 바꾼 뒤의 TC.

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| UI-41 | FR-13, FR-42 | 로그인 | /me/tiers, /me/taste(옛 주소) 열기, 탭 누르기 | - | /me, /me?tab=taste로 바뀌고 해당 탭이 선택됨. 상단 메뉴는 "내 티어" 하나 | 화면 |
| UI-42 | FR-12, FR-13 | 10편 이상 매긴 계정, 1280px | /me "더 매기기" 펼치기 → 후보를 B 줄로 끌기 → 그 영화를 "안 봤어요" 줄로 끌기 → 다시 후보 줄로 끌기 → 후보를 눌러 S → 후보를 눌러 "안 봤어요" → "다른 영화 더 보기" | - | B 저장(편수 +1) → 티어 지움(편수 -1, 메뉴 편수도 바뀜) → 후보 줄로 돌아옴. 선택창으로 S 저장, "안 봤어요" 줄로 이동, 더 보기 후에도 "안 봤어요" 줄 유지 | 화면 |
| UI-43 | FR-12, NFR-04 | 새 계정, 390px 터치 | 온보딩에서 포스터를 눌러 선택창으로 12편 매기고 1편 "안 봤어요" | - | 위에서부터 후보 줄, S~D, "안 봤어요" 줄 순서. 진행도 10/10, DB 12편, "안 봤어요" 1편 | 화면 |
| UI-44 | NFR-04 | 390px, 768px, 1280px | 로그인 전·후 화면 열기 | - | 768px 미만: 하단 탭 바(탐색·추천·내 티어·사용자, 로그인 전에는 내 티어 대신 로그인), 높이 44px 이상, 현재 화면 표시. 768px 이상: 탭 바 없고 상단 메뉴가 한 줄 | 화면 |
| UI-45 | FR-15, FR-16, NFR-04 | 390px | /movies/496243 로그인 전·후 | - | 내 티어가 제목·장르 정보 바로 아래, 세 점수는 한 줄 3칸, 줄거리 4줄 + "더 보기"로 펼침 | 화면 |
| UI-46 | NFR-04 | 390×844, 1280×800 | 13개 화면(홈, 로그인, 가입, 탐색, 상세, 온보딩, 추천, 내 티어 두 탭, 사용자, 다른 사람 티어표, 404, 관리자 JSP) 로그인 전·후 | - | 가로 넘침 0. 휴대폰에서 버튼·입력칸·칩·페이지 번호 높이 44px 이상(글 속 링크 제외). 빈 상태·잠김·오류 화면 문구 있음 | 화면 |
| UI-47 | NFR-04, FR-13 | 390px 터치 | 후보 줄을 빠르게 옆으로 밀기, 화면을 빠르게 위로 밀기, 후보 포스터를 길게 눌러 D 줄로 끌기 | - | 옆으로 밀면 후보 줄만 스크롤(끌기·선택창 없음), 위로 밀면 페이지 스크롤, 길게 눌러 끌면 D로 저장 | 화면 |
| UI-48 | FR-47, NFR-04 | 로그인, 390px·360px·1280px | /recommend에서 OTT 두 개와 장르 하나 고르기, /movies/496243 장르 줄 | - | 고르기 전후 칩 높이가 같고("OTT 선택 지우기"가 생겨도 칩이 늘어나지 않음), 지우기 버튼은 한 줄, 가로 넘침 없음 | 화면 |
| UI-49 | FR-44 | 테스트 사용자 125명, 로그인 전·후, 1280px | /users 열기, "더 보기", 검색칸에 아이디 일부(thriller)·닉네임 일부(민트)·없는 이름 입력, "검색 지우기" | - | 처음 24명, 더 보기마다 24명씩 늘어남, 아이디·닉네임 일부로 찾음, 없으면 "찾는 사용자가 없어요"와 지우기 버튼 | 화면 |

## 시연 데이터

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-89 | FR-50, AC-50-1 | 시드 완료 | SQL | - | 테스트 사용자 125명. 1차 20명 각 80~200편, 2차 105명 각 30~320편, 2차 중 80편 이하가 150편 이상보다 많음 | API |
| TC-86 | AC-50-3 | 시드 완료 | 그룹별 첫 사용자의 티어를 복사한 계정으로 /api/users | - | 5개 그룹 모두 같은 그룹 평균 일치도 > 다른 그룹 | API |
| TC-97 | AC-50-2 | 시드 완료 | DemoSeedMain 다시 실행 | - | 사용자·티어 수 그대로 | 도구 |
| TC-100 | AC-50-4, AC-50-5 | 시드 완료 | SQL: 1차 20명끼리 많이 매긴 상위 60편 중 사용자별 평가 편수, 테스트 사용자 전체가 많이 매긴 상위 30편의 평가 인원, 투표 3,000표 이상 영화의 티어 수 | - | 1차 20명 모두 42편(70%) 이상, 상위 30편은 편마다 50명 이상, 투표 3,000표 이상 영화는 모두 3건 이상 | API |

## 예외(로그인 필요, 잘못된 입력, 외부 API 오류, 없는 영화·사용자)

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-90 | EX-E18, NFR-09 | - | GET /api/nothing, DELETE /api/movies | - | 404 NOT_FOUND, 405 METHOD_NOT_ALLOWED (둘 다 JSON) | API |
| TC-91 | NFR-09 | - | POST /api/auth/login | {"username": | 400 INVALID_INPUT | API |
| TC-43 | EX-E08, EX-E19 | TMDB 키 없음 | GET /api/movies/496243 | - | DB 정보는 그대로 200 | 설정 |
| TC-46 | EX-E08 | TMDB 키가 틀림(401) | GET /api/search/tmdb | q=Barbie | 502 TMDB_UNAVAILABLE 안내 문구 | 설정 |
| TC-47 | EX-E08 | TMDB 키가 틀림 | GET /api/movies/496243 | - | DB 정보는 그대로 200 | 설정 |
| TC-48 | EX-E17, NFR-05 | DB_URL 포트를 틀린 설정 | GET /api/movies, /api/health, 서버 로그 | - | 500 SERVER_ERROR "서버에 문제가 생겼어요", 로그에 원인 기록, 비밀번호 없음 | 설정 |
| TC-J2 | EX-E08 | 가짜 TMDB 서버(JDK HttpServer) | TmdbRetryTest 6개 | 429, 503, 지연, 401, 키 없음 | 429는 Retry-After 기다려 1회 재시도, 5xx 1회 재시도, 시간 초과 2번이면 실패, 401은 재시도 안 함, 키 없으면 요청 안 함 | JUnit |
| UI-12 | EX-E06, EX-E15 | - | /movies/999999999, /u/nobody_here, /what/is/this | - | 각각 안내 화면 | 화면 |

## 반응형·화면 공통

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| UI-33 | NFR-04, FR-13 | 휴대폰 터치 기기, 티어를 매긴 계정 | /me 티어표 탭에서 길게 눌러 D→C 끌기, 포스터 탭 | - | C로 저장, 탭하면 선택창 | 화면 |
| UI-34 | NFR-04 | 360px | 주요 화면 10개 | - | 가로 스크롤 없음 | 화면 |
| UI-35 | NFR-04 | 412px | 주요 화면 10개 | - | 가로 스크롤 없음 | 화면 |
| UI-15 | NFR-11 | - | 화면 아래 | - | TMDB 로고·문구, JustWatch, MDBList 표기 | 화면 |

## 구성·보안·성능

| TC ID | 관련 요구사항 | 사전 조건 | 절차 | 입력 | 기대 결과 | 방법 |
|---|---|---|---|---|---|---|
| TC-92 | NFR-05, 배포 | - | 로그인 응답 헤더 | X-Forwarded-Proto: https 있음/없음 | 있으면 Secure; HttpOnly; SameSite=Lax, 없으면 Secure 없음 | API |
| TC-94 | NFR-01 | - | GET /api/health | - | status ok, db ok | API |
| TC-102 | NFR-04, 배포 | 개발 Tomcat | GET /, /recommend, /movies/603, /assets/index-*.js, /assets/app-*.css, /api/health 응답 헤더 | - | 앞의 세 개는 Cache-Control: no-cache, 해시가 붙은 /assets JS·CSS는 public, max-age=31536000, immutable, API는 no-store | API |
| TC-95 | NFR-07, AC-N07 | 시연 데이터 | 탐색 3종·추천 2종 각 5회 curl -w | - | 탐색 1초, 추천 2초 안 | API |
| TC-98 | NFR-01, AC-N01 | target, node_modules, dist 없음 | mvn package | - | 성공, WAR에 index.html·assets/app-해시.css·context.xml 포함 | 도구 |
| UI-37 | AC-N01 | WAR 배포 | /movies/603 새로고침 | - | React 화면이 열림 | 화면 |
| TC-J3 | NFR-10 외 | - | AuthServiceTest, MdbListParsingTest, TmdbParsingTest, CollectServiceTest, AppConfigTest, SpaFallbackFilterTest, MovieDAOTest, DemoCrowdTest | - | 아이디·비밀번호 규칙, 외부 응답 파싱·캐시 기간, 수집 상태 규칙(BR-47), 설정 파일 읽기, React 경로 판별, 언어 코드의 한국어 이름(cn → 광둥어, 모르는 코드 → "기타(코드)"), 2차 시연 데이터(같은 씨앗이면 같은 결과, 아이디·닉네임 중복 없음, 점수 1~5·매긴 시각 90일 안, 투표 3,000표 이상 영화 3명 이상, 적게 매긴 사람이 더 많음) | JUnit |
| TC-99 | 배포 | .run 아래 임시 경로 | scripts/prod-setup.sh를 임시 경로·개발 포트로 실행하고 catalina.sh run | - | server.xml 주소·포트 치환, ROOT.war 배포, SIGTERM 정상 종료 | 도구 |
