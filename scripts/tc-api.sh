#!/usr/bin/env bash
# 20241476-김도훈-(2026-12-05)
# API 테스트 케이스(docs/test-cases.md의 API TC)를 curl로 실행하고 TC마다 PASS/FAIL과 실제 값을 출력한다.
# 사용법: scripts/tc-api.sh [서버 주소, 기본 http://127.0.0.1:18480]
# 준비: 개발 Tomcat 실행, 시연 데이터(테스트 사용자 20명) 적재, TC_SQL(기본 .run/mysql.sh)로 DB를 조회할 수 있어야 한다.
# 테스트 중 tc_ 로 시작하는 계정을 만들고 끝나면 지운다(티어는 계정과 함께 지워진다).
set -uo pipefail

B="${1:-http://127.0.0.1:18480}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SQL="${TC_SQL:-$ROOT/.run/mysql.sh}"
WORK="$(mktemp -d)"
PASS=0
FAIL=0
trap 'cleanup; rm -rf "$WORK"' EXIT

sql() { "$SQL" -N -B -e "$1"; }

cleanup() {
  sql "DELETE FROM users WHERE username LIKE 'tc\\_%'" >/dev/null 2>&1 || true
  # TC-28이 TMDB에서 받아 저장한 영화도 지운다(다른 사람 티어가 없을 때만)
  if [ -s "$WORK/added_movie" ]; then
    sql "DELETE FROM movies WHERE id=$(cat "$WORK/added_movie") AND source='SEARCH' AND NOT EXISTS (SELECT 1 FROM tiers t WHERE t.movie_id=movies.id)" >/dev/null 2>&1 || true
  fi
}

# req 메서드 경로 [JSON 본문] [쿠키 파일] → STATUS, BODY 파일($WORK/body)
req() {
  local method="$1" path="$2" body="${3:-}" jar="${4:-$WORK/none}"
  local args=(-s -o "$WORK/body" -w '%{http_code}' -X "$method" -b "$jar" -c "$jar")
  if [ -n "$body" ]; then
    args+=(-H 'Content-Type: application/json' --data "$body")
  fi
  STATUS="$(curl "${args[@]}" "$B$path")"
}
j() { jq -r "$1" "$WORK/body"; }

check() {
  local id="$1" desc="$2" ok="$3" actual="$4"
  if [ "$ok" = "1" ]; then
    PASS=$((PASS + 1)); printf 'PASS | %s | %s | %s\n' "$id" "$desc" "$actual"
  else
    FAIL=$((FAIL + 1)); printf 'FAIL | %s | %s | %s\n' "$id" "$desc" "$actual"
  fi
}
is() { [ "$1" = "$2" ] && echo 1 || echo 0; }

signup() { # 아이디 비밀번호 닉네임 쿠키
  req POST /api/auth/signup "{\"username\":\"$1\",\"password\":\"$2\",\"displayName\":\"$3\"}" "$4"
}
login() {
  req POST /api/auth/login "{\"username\":\"$1\",\"password\":\"$2\"}" "$3"
}
# 인기순 영화 중 이 사용자가 아직 매기지 않은 영화 id를 n개 고른다(조건 SQL 추가 가능)
pick_movies() { # 개수 [추가 조건]
  sql "SELECT m.id FROM movies m WHERE m.poster_path IS NOT NULL ${2:-} ORDER BY m.popularity DESC LIMIT $1"
}

cleanup
echo "# API 테스트 $(date '+%F %T') 대상 $B"

# ---------- 회원 ----------
U="$WORK/u.jar"
signup tc_user pass1234 'TC사용자' "$U"
HASH="$(sql "SELECT LEFT(password_hash,4) FROM users WHERE username='tc_user'")"
check TC-01 "가입 성공·BCrypt 저장" "$( [ "$STATUS" = 201 ] && [ "$(j .username)" = tc_user ] && [ "$HASH" = '$2a$' ] && echo 1 || echo 0)" "HTTP $STATUS, username=$(j .username), hash 앞 4글자=$HASH"
signup tc_user pass1234 'TC사용자' "$WORK/x.jar"
check TC-02 "같은 아이디 재가입 409" "$( [ "$STATUS" = 409 ] && [ "$(j .error.code)" = DUPLICATE_USERNAME ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code) \"$(j .error.message)\""
signup tc_short abc 'TC' "$WORK/x.jar"
check TC-03 "비밀번호 abc 400과 이유" "$( [ "$STATUS" = 400 ] && [ "$(j .error.code)" = INVALID_INPUT ] && echo 1 || echo 0)" "HTTP $STATUS \"$(j .error.message)\""
signup 'tc bad!' pass1234 'TC' "$WORK/x.jar"
check TC-04 "아이디 형식 오류 400" "$( [ "$STATUS" = 400 ] && echo 1 || echo 0)" "HTTP $STATUS \"$(j .error.message)\""
signup tc_nick pass1234 '' "$WORK/x.jar"
check TC-04b "닉네임 빈 값 400" "$( [ "$STATUS" = 400 ] && echo 1 || echo 0)" "HTTP $STATUS \"$(j .error.message)\""

L="$WORK/l.jar"
login tc_user pass1234 "$L"   # 로그인 전에 이미 세션이 있는 상황(세션 고정 공격)을 만든다
BEFORE="$(awk '$6=="JSESSIONID"{print $7}' "$L")"
login tc_user pass1234 "$L"
LS="$STATUS"
AFTER="$(awk '$6=="JSESSIONID"{print $7}' "$L")"
req GET /api/auth/me "" "$L"
check TC-05 "로그인 성공·내 정보·세션 ID 교체" "$( [ "$LS" = 200 ] && [ "$(j .username)" = tc_user ] && [ -n "$BEFORE" ] && [ "$BEFORE" != "$AFTER" ] && echo 1 || echo 0)" "로그인 HTTP $LS, me.username=$(j .username), 세션 ID 바뀜=$( [ "$BEFORE" != "$AFTER" ] && echo 예 || echo 아니오)"
login tc_user wrongpass "$WORK/x.jar"; M1="$(j .error.message)"; S1="$STATUS"
login tc_nobody pass1234 "$WORK/x.jar"; M2="$(j .error.message)"; S2="$STATUS"
check TC-06 "로그인 실패 401·메시지 구분 없음" "$( [ "$S1" = 401 ] && [ "$S2" = 401 ] && [ "$M1" = "$M2" ] && echo 1 || echo 0)" "비밀번호 틀림 $S1 \"$M1\" / 없는 아이디 $S2 \"$M2\""
O="$WORK/o.jar"; login tc_user pass1234 "$O"
req POST /api/auth/logout "" "$O"; LO="$STATUS"
req GET /api/auth/me "" "$O"; ME="$(cat "$WORK/body")"
req PUT /api/tiers/496243 '{"tier":"A"}' "$O"
check TC-07 "로그아웃 후 me null·티어 저장 401" "$( [ "$LO" = 204 ] && [ "$ME" = null ] && [ "$STATUS" = 401 ] && echo 1 || echo 0)" "로그아웃 $LO, me=$ME, PUT $STATUS $(j .error.code)"

# ---------- 티어 ----------
MID="$(pick_movies 1 "AND m.id NOT IN (SELECT movie_id FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.username='tc_user')")"
BASECNT="$(sql "SELECT COUNT(*) FROM tiers WHERE movie_id=$MID")"
req PUT "/api/tiers/$MID" '{"tier":"A"}' "$U"
ROW="$(sql "SELECT COUNT(*), MAX(score) FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.username='tc_user' AND movie_id=$MID")"
check TC-10 "티어 A 저장 → score 4 한 줄" "$( [ "$STATUS" = 200 ] && [ "$ROW" = "1	4" ] && echo 1 || echo 0)" "영화 $MID, HTTP $STATUS, DB(줄 수, score)=$ROW"
req PUT "/api/tiers/$MID" '{"tier":"S"}' "$U"
ROW="$(sql "SELECT COUNT(*), MAX(score) FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.username='tc_user' AND movie_id=$MID")"
check TC-11 "같은 영화 S로 변경 → 한 줄 score 5" "$( [ "$STATUS" = 200 ] && [ "$ROW" = "1	5" ] && echo 1 || echo 0)" "HTTP $STATUS, DB=$ROW"
req PUT "/api/tiers/$MID" '{"tier":"F"}' "$U"
check TC-12 "티어 F는 400" "$( [ "$STATUS" = 400 ] && [ "$(j .error.code)" = INVALID_INPUT ] && echo 1 || echo 0)" "HTTP $STATUS \"$(j .error.message)\""
req PUT "/api/tiers/$MID" '{"tier":"A"}' "$WORK/anon.jar"
check TC-13 "비로그인 티어 저장 401" "$( [ "$STATUS" = 401 ] && [ "$(j .error.code)" = LOGIN_REQUIRED ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code)"
req DELETE "/api/tiers/$MID" "" "$U"
ROW="$(sql "SELECT COUNT(*) FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.username='tc_user' AND movie_id=$MID")"
check TC-14 "티어 삭제 → 줄 없음, 티어 수 1 감소" "$( [ "$STATUS" = 200 ] && [ "$ROW" = 0 ] && [ "$(j .movieStats.tierCount)" = "$BASECNT" ] && echo 1 || echo 0)" "HTTP $STATUS, 남은 줄=$ROW, 영화 티어 수 $((BASECNT + 1))→$(j .movieStats.tierCount)"
req PUT "/api/tiers/$MID" 'tier=A' "$U"
check TC-15 "JSON이 아닌 본문 400" "$( [ "$STATUS" = 400 ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code)"
STATUS="$(curl -s -o "$WORK/body" -w '%{http_code}' -b "$U" -X PUT -H 'Content-Type: application/x-www-form-urlencoded' --data 'tier=A' "$B/api/tiers/$MID")"
check TC-16 "폼 전송(다른 사이트 요청 형식) 415" "$( [ "$STATUS" = 415 ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code)"

# ---------- 탐색 ----------
req GET "/api/movies?q=%EA%B8%B0%EC%83%9D%EC%B6%A9"
check TC-20 "제목 '기생충' 검색" "$( [ "$STATUS" = 200 ] && j '.items[].title' | grep -qx '기생충' && echo 1 || echo 0)" "HTTP $STATUS, 결과 $(j .total)편: $(j '[.items[].title]|join(",")')"
req GET "/api/movies?person=%EB%B4%89%EC%A4%80%ED%98%B8&size=50"
DB_BONG="$(sql "SELECT COUNT(DISTINCT c.movie_id) FROM movie_credits c JOIN people p ON p.id=c.person_id WHERE p.name='봉준호'")"
check TC-21 "인물 '봉준호' 검색" "$( [ "$STATUS" = 200 ] && [ "$(j .total)" = "$DB_BONG" ] && j '.items[].title' | grep -qx '기생충' && echo 1 || echo 0)" "API $(j .total)편, SQL $DB_BONG편: $(j '[.items[].title]|join(",")')"
GID="$(sql "SELECT id FROM genres WHERE name='애니메이션'")"
req GET "/api/movies?genre=$GID&decade=2010&lang=ja&sort=release"
DB_ANI="$(sql "SELECT COUNT(*) FROM movies m JOIN movie_genres g ON g.movie_id=m.id AND g.genre_id=$GID WHERE m.release_year BETWEEN 2010 AND 2019 AND m.original_language='ja'")"
check TC-22 "애니메이션+2010년대+ja = SQL" "$( [ "$(j .total)" = "$DB_ANI" ] && echo 1 || echo 0)" "API $(j .total)편, SQL $DB_ANI편"
K="$(sql "SELECT COUNT(*) FROM (SELECT movie_id FROM tiers GROUP BY movie_id HAVING COUNT(*)>=3) x")"
# 화면의 평균은 소수 첫째 자리로 반올림되므로, 반올림 전 평균으로 BR-07 순서를 SQL로 따로 계산해 id 순서를 비교한다
EXPECT="$(sql "SELECT m.id FROM movies m LEFT JOIN (SELECT movie_id, COUNT(*) c, AVG(score) a FROM tiers GROUP BY movie_id) s ON s.movie_id=m.id
  ORDER BY (COALESCE(s.c,0)>=3) DESC, CASE WHEN s.c>=3 THEN s.a END DESC, COALESCE(s.c,0) DESC, m.popularity DESC, m.id LIMIT 72" | tr '\n' ' ')"
GOT=""
for p in 1 2 3; do
  req GET "/api/movies?sort=avgTier&page=$p"; GOT="$GOT$(j '.items[].id' | tr '\n' ' ')"
done
OK="$(is "$GOT" "$EXPECT")"
P=$(( K / 24 + 1 )); IDX=$(( K % 24 ))
req GET "/api/movies?sort=avgTier&page=$P"
LASTIN="$( [ "$IDX" -gt 0 ] && j ".items[$((IDX - 1))].tierCount" || echo 3)"
FIRSTOUT="$(j ".items[$IDX].tierCount")"
check TC-23 "평균 티어순(BR-07): 3표 이상 평균 내림차순, 3표 미만은 뒤" "$( [ "$OK" = 1 ] && [ "$LASTIN" -ge 3 ] && [ "$FIRSTOUT" -lt 3 ] && echo 1 || echo 0)" "1~3쪽 72편이 반올림 전 평균 기준 SQL 순서와 같음=$OK, 3표 이상 $K편 → ${P}쪽 경계: 앞 $LASTIN표, 뒤 $FIRSTOUT표"
req GET "/api/movies?sort=release&page=2"
REL="$(j '[.items[].releaseDate]')"
SORTED="$(echo "$REL" | jq 'sort|reverse')"
req GET "/api/movies?sort=tierCount"
TC_OK="$(j '[.items[].tierCount] as $a | ($a == ($a|sort|reverse))')"
check TC-24 "개봉일순(2쪽)·티어 수순 정렬과 페이지" "$( [ "$REL" = "$SORTED" ] && [ "$TC_OK" = true ] && echo 1 || echo 0)" "개봉일 2쪽 첫/끝 $(echo "$REL" | jq -r '.[0] + " / " + .[-1]'), 티어 수순 내림차순=$TC_OK"
req GET "/api/movies?sort=foo"; S1="$STATUS"; M1="$(j .error.message)"
req GET "/api/movies?genre=abc"; S2="$STATUS"
req GET "/api/movies?decade=1234"; S3="$STATUS"
check TC-25 "잘못된 정렬·필터 값 400" "$( [ "$S1" = 400 ] && [ "$S2" = 400 ] && [ "$S3" = 400 ] && echo 1 || echo 0)" "sort=foo $S1 \"$M1\", genre=abc $S2, decade=1234 $S3"
req GET "/api/movies?page=9999"
check TC-26 "범위를 넘는 페이지는 빈 목록" "$( [ "$STATUS" = 200 ] && [ "$(j '.items|length')" = 0 ] && echo 1 || echo 0)" "HTTP $STATUS, items $(j '.items|length')편, total $(j .total)"
req GET "/api/search/tmdb?q=%EA%B8%B0%EC%83%9D%EC%B6%A9&type=movie"
INDB_IN_ITEMS="$(j '[.items[]|select(.inDb)]|length')"
check TC-27 "TMDB에서 더 찾기: DB 영화는 중복으로 나오지 않음" "$( [ "$STATUS" = 200 ] && [ "$INDB_IN_ITEMS" = 0 ] && echo 1 || echo 0)" "HTTP $STATUS, DB에 이미 있는 영화 $(j .inDbCount)편은 목록에서 제외, 목록 $(j '.items|length')편 중 inDb=true $INDB_IN_ITEMS편"
NEWID="$(j '.items[0].id')"
if [ -z "$NEWID" ] || [ "$NEWID" = null ]; then
  req GET "/api/search/tmdb?q=Barbie&type=movie"; NEWID="$(j '.items[0].id')"
fi
WASIN="$(sql "SELECT COUNT(*) FROM movies WHERE id=$NEWID")"
req PUT "/api/tiers/$NEWID" '{"tier":"B"}' "$U"
[ "$WASIN" = 0 ] && echo "$NEWID" > "$WORK/added_movie"
SRC="$(sql "SELECT source FROM movies WHERE id=$NEWID")"
ROW="$(sql "SELECT COUNT(*) FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.username='tc_user' AND movie_id=$NEWID")"
check TC-28 "DB에 없는 영화에 티어 → source SEARCH로 저장 후 티어 저장" "$( [ "$STATUS" = 200 ] && [ "$SRC" = SEARCH ] && [ "$ROW" = 1 ] && echo 1 || echo 0)" "TMDB id $NEWID, HTTP $STATUS, movies.source=$SRC, 티어 줄 $ROW"
req PUT /api/tiers/999999999 '{"tier":"A"}' "$U"
check TC-29 "DB에도 TMDB에도 없는 영화에 티어 → 404, 저장 안 됨" "$( [ "$STATUS" = 404 ] && [ "$(j .error.code)" = MOVIE_NOT_FOUND ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code) \"$(j .error.message)\""

# ---------- 상세 ----------
req GET /api/movies/496243
check TC-30 "상세 기본 정보" "$( [ "$STATUS" = 200 ] && [ "$(j .title)" = 기생충 ] && [ -n "$(j .releaseDate)" ] && [ "$(j '.genres|length')" -gt 0 ] && [ "$(j '.directors[0].name')" = 봉준호 ] && [ "$(j '.cast|length')" -gt 0 ] && [ "$(j .posterPath)" != null ] && echo 1 || echo 0)" "$(j .title), $(j .releaseDate), 장르 $(j '[.genres[].name]|join("/")'), 감독 $(j '.directors[0].name'), 출연 $(j '.cast|length')명"
DIST_SQL="$(sql "SELECT CONCAT_WS('/', SUM(score=5), SUM(score=4), SUM(score=3), SUM(score=2), SUM(score=1)), COUNT(*), ROUND(AVG(score),1) FROM tiers WHERE movie_id=496243")"
DIST_API="$(j '[.stats.distribution.S,.stats.distribution.A,.stats.distribution.B,.stats.distribution.C,.stats.distribution.D]|map(tostring)|join("/")')	$(j .stats.tierCount)	$(j '.stats.avgScore*10|round/10')"
check TC-31 "평균·티어 수·분포 = SQL" "$( [ "$DIST_SQL" = "$DIST_API" ] && echo 1 || echo 0)" "API $DIST_API / SQL $DIST_SQL"
req GET /api/movies/496243; R1="$(j .prediction.reason)"
req GET /api/movies/496243 "" "$U"; R2="$(j .prediction.reason)"
check TC-32 "예상 티어: 비로그인·10편 미만 안내" "$( [ "$R1" = LOGIN_REQUIRED ] && [ "$R2" = NOT_ENOUGH_TIERS ] && echo 1 || echo 0)" "비로그인 reason=$R1, 1편 매긴 사용자 reason=$R2"
req GET /api/movies/999999999
check TC-33 "없는 영화 404" "$( [ "$STATUS" = 404 ] && [ "$(j .error.code)" = MOVIE_NOT_FOUND ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code) \"$(j .error.message)\""
req GET /api/movies/496243/external
check TC-34 "국내 OTT에 넷플릭스" "$( [ "$(j .providers.status)" = OK ] && j '.providers.items[].name' | grep -qx '넷플릭스' && echo 1 || echo 0)" "OTT $(j '[.providers.items[].name]|join(",")')"
check TC-35 "외부 평점 IMDb·로튼토마토" "$( [ "$(j .ratings.status)" = OK ] && [ "$(j .ratings.imdb)" != null ] && [ "$(j .ratings.rtCritic)" != null ] && echo 1 || echo 0)" "status $(j .ratings.status), IMDb $(j .ratings.imdb), RT 평론가 $(j .ratings.rtCritic) 관객 $(j .ratings.rtAudience)"
NOOTT="$(sql "SELECT m.id FROM movies m WHERE m.providers_fetched_at > NOW() - INTERVAL 6 DAY AND NOT EXISTS (SELECT 1 FROM movie_watch_providers w WHERE w.movie_id=m.id) ORDER BY m.popularity DESC LIMIT 1")"
req GET "/api/movies/$NOOTT/external"
check TC-36 "국내 OTT 없는 영화는 빈 목록" "$( [ "$STATUS" = 200 ] && [ "$(j .providers.status)" = OK ] && [ "$(j '.providers.items|length')" = 0 ] && echo 1 || echo 0)" "영화 $NOOTT, HTTP $STATUS, items $(j '.providers.items|length')"
NOIMDB="$(sql "SELECT id FROM movies WHERE imdb_id IS NULL AND detail_fetched_at IS NOT NULL ORDER BY popularity DESC LIMIT 1")"
req GET "/api/movies/$NOIMDB/external"
check TC-37 "IMDb ID 없는 영화는 외부 평점 NOT_FOUND" "$( [ "$(j .ratings.status)" = NOT_FOUND ] && echo 1 || echo 0)" "영화 $NOIMDB, ratings.status $(j .ratings.status)"

# ---------- 추천·취향 ----------
LK="$WORK/lk.jar"; signup tc_lock pass1234 '잠김' "$LK"
for id in $(pick_movies 9); do req PUT "/api/tiers/$id" '{"tier":"B"}' "$LK"; done
req GET /api/recommendations "" "$LK"; RL="$(j .locked) $(j .myTierCount)/$(j .goal)"
req GET /api/me/taste "" "$LK"; TL="$(j .locked)"; TD="$(j '.distribution.B')"
req GET /api/movies/496243 "" "$LK"; PL="$(j .prediction.reason)"
check TC-50 "9편 사용자: 예상·추천·취향 잠김" "$( [ "$RL" = "true 9/10" ] && [ "$TL" = true ] && [ "$PL" = NOT_ENOUGH_TIERS ] && [ "$TD" = 9 ] && echo 1 || echo 0)" "추천 locked·진행 $RL, 취향 locked=$TL(분포 B $TD편은 표시), 상세 reason=$PL"

# 추천·취향 확인용 계정: 테스트 사용자 demo_action1의 티어를 그대로 복사해 이웃이 있는 사용자를 만든다
T="$WORK/t.jar"; signup tc_rich pass1234 '복사본' "$T"
sql "INSERT INTO tiers (user_id, movie_id, score) SELECT (SELECT id FROM users WHERE username='tc_rich'), movie_id, score FROM tiers WHERE user_id=(SELECT id FROM users WHERE username='demo_action1')"
req GET /api/recommendations "" "$T"
cp "$WORK/body" "$WORK/rec.json"
MINE="$(sql "SELECT movie_id FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.username='tc_rich'" | sort)"
OVER="$(comm -12 <(echo "$MINE") <(j '.items[].movie.id' | sort) | wc -l)"
check TC-51 "추천에 내가 매긴 영화 없음" "$( [ "$(j .locked)" = false ] && [ "$(j '.items|length')" -gt 0 ] && [ "$OVER" = 0 ] && echo 1 || echo 0)" "추천 $(j '.items|length')편, 내가 매긴 영화와 겹침 $OVER편"
# 서버는 반올림 전 점수로 정렬하고 응답에는 소수 첫째 자리로 반올림한 점수를 준다.
# 그래서 같은 4.4라도 4.44(이웃 2명)가 4.36(이웃 4명)보다 앞설 수 있어, 이웃 수 순서는 응답만으로 판정하지 않는다
ORD="$(j '[.items[].prediction.score] as $a | ($a == ($a|sort|reverse))')"
check TC-52 "예상 점수 내림차순" "$( [ "$ORD" = true ] && echo 1 || echo 0)" "점수 $(j '[.items[].prediction.score]|first|tostring') … $(j '[.items[].prediction.score]|last|tostring'), 순서 맞음=$ORD"
check TC-53 "추천 카드마다 OTT 목록(없으면 빈 목록)" "$( [ "$(j '[.items[]|has("providers")]|all')" = true ] && echo 1 || echo 0)" "OTT 있음 $(j '[.items[]|select(.providers|length>0)]|length')편, 없음 $(j '[.items[]|select(.providers|length==0)]|length')편"
SF="$(sql "SELECT id FROM genres WHERE name='SF'")"
req GET "/api/recommendations?genre=$SF" "" "$T"
check TC-54 "추천 장르 필터 SF" "$( [ "$(j '.items|length')" -gt 0 ] && [ "$(j '[.items[]|.movie.genres|index("SF")!=null]|all')" = true ] && echo 1 || echo 0)" "$(j '.items|length')편 모두 SF=$(j '[.items[]|.movie.genres|index("SF")!=null]|all')"
req GET "/api/recommendations?providers=8" "" "$T"
check TC-55 "OTT 필터 넷플릭스" "$( [ "$(j '.items|length')" -gt 0 ] && [ "$(j '[.items[]|[.providers[].id]|index(8)!=null]|all')" = true ] && echo 1 || echo 0)" "$(j '.items|length')편 모두 넷플릭스=$(j '[.items[]|[.providers[].id]|index(8)!=null]|all')"
req GET "/api/recommendations?providers=8,337" "" "$T"
check TC-56 "OTT 필터 넷플릭스+디즈니+ (OR)" "$( [ "$(j '.items|length')" -gt 0 ] && [ "$(j '[.items[]|[.providers[].id] as $p|($p|index(8)!=null) or ($p|index(337)!=null)]|all')" = true ] && echo 1 || echo 0)" "$(j '.items|length')편, 디즈니+만 있는 영화 $(j '[.items[]|[.providers[].id] as $p|($p|index(337)!=null) and ($p|index(8)==null)]|length')편"
# 데이터에 따라 달라지므로 0편이 되는 장르+OTT 조합을 찾아 쓴다(OTT는 영화가 적은 곳부터)
EMPTY_G=""; EMPTY_P=""
for p in $(sql "SELECT provider_id FROM movie_watch_providers GROUP BY provider_id ORDER BY COUNT(*), provider_id"); do
  for g in $(sql "SELECT id FROM genres ORDER BY id"); do
    req GET "/api/recommendations?genre=$g&providers=$p" "" "$T"
    if [ "$(j '.items|length')" = 0 ]; then EMPTY_G="$g"; EMPTY_P="$p"; break 2; fi
  done
done
check TC-57 "조건에 맞는 추천이 없으면 빈 목록(대신 보여주는 목록도 없음)" "$( [ -n "$EMPTY_G" ] && [ "$STATUS" = 200 ] && [ "$(j '.items|length')" = 0 ] && [ "$(j '.fallback')" = null ] && echo 1 || echo 0)" "장르 $(sql "SELECT name FROM genres WHERE id=${EMPTY_G:-0}")+OTT $(sql "SELECT name FROM watch_providers WHERE id=${EMPTY_P:-0}"): HTTP $STATUS, items $(j '.items|length'), fallback $(j .fallback)"

NL="$WORK/nl.jar"; signup tc_lonely pass1234 '외톨이' "$NL"
for id in $(sql "SELECT m.id FROM movies m WHERE NOT EXISTS (SELECT 1 FROM tiers t WHERE t.movie_id=m.id) ORDER BY m.popularity DESC LIMIT 10"); do
  req PUT "/api/tiers/$id" '{"tier":"A"}' "$NL"
done
req GET /api/recommendations "" "$NL"
FB_MINE="$(j '[.fallback[]?|select(.myTier!=null)]|length')"
check TC-58 "이웃이 없으면 추천 0편 대신 우리 평균 상위(안 매긴 영화)" "$( [ "$(j .locked)" = false ] && [ "$(j '.items|length')" = 0 ] && [ "$(j '.fallback|length')" -gt 0 ] && [ "$FB_MINE" = 0 ] && echo 1 || echo 0)" "locked $(j .locked), 추천 $(j '.items|length')편, 대신 보여줄 우리 평균 상위 $(j '.fallback|length')편($(j '[.fallback[:3][]|.title+" "+.avgTier]|join(", ")') …), 그중 내가 매긴 영화 $FB_MINE편"

req GET /api/me/taste "" "$T"
TOP="$(j '.genres.generous[0].name')"; TOPD="$(j '.genres.generous[0].delta*100|round/100')"; TOPN="$(j '.genres.generous[0].count')"
SQLD="$(sql "SELECT ROUND(AVG(t.score - mu.m),2), COUNT(*) FROM tiers t JOIN users u ON u.id=t.user_id AND u.username='tc_rich'
  JOIN (SELECT user_id, AVG(score) m FROM tiers GROUP BY user_id) mu ON mu.user_id=t.user_id
  JOIN movie_genres mg ON mg.movie_id=t.movie_id JOIN genres g ON g.id=mg.genre_id AND g.name='$TOP'")"
check TC-60 "후하게 주는 장르 1위 보정 평균 = SQL" "$( [ "$TOPD	$TOPN" = "$SQLD" ] && echo 1 || echo 0)" "API $TOP $TOPD($TOPN편) / SQL $SQLD"
MINS="$(j '[(.genres.generous+.genres.harsh)[].count]|min'), $(j '[(.decades.generous+.decades.harsh)[].count]|min'), $(j '[(.directors.generous+.directors.harsh)[].count]|min')"
check TC-61 "표본 기준 미만 항목 없음(장르·연대 3, 감독 2)" "$(j '([(.genres.generous+.genres.harsh)[].count]|min>=3) and ([(.decades.generous+.decades.harsh)[].count]|min>=3) and ([(.directors.generous+.directors.harsh)[].count]|min>=2)' | grep -qx true && echo 1 || echo 0)" "최소 표본 장르·연대·감독 = $MINS"

# ---------- 사용자·일치도 ----------
req GET /api/users "" "$T"
check TC-70 "사용자 목록: 일치도순·테스트 사용자 표시" "$( [ "$(j '[.items[]|select(.match!=null and .match.percent!=null)|.match.percent] as $a|($a==($a|sort|reverse))')" = true ] && [ "$(j '[.items[]|select(.isDemo)]|length')" = "$(sql "SELECT COUNT(*) FROM users WHERE is_demo")" ] && echo 1 || echo 0)" "$(j '.items|length')명, 테스트 사용자 $(j '[.items[]|select(.isDemo)]|length')명, 1위 $(j '.items[0].username') $(j '.items[0].match.percent')%"
req GET "/api/users?sort=tierCount"
check TC-71 "사용자 목록 평가 수순(비로그인)" "$( [ "$STATUS" = 200 ] && [ "$(j '[.items[].tierCount] as $a|($a==($a|sort|reverse))')" = true ] && echo 1 || echo 0)" "1위 $(j '.items[0].username') $(j '.items[0].tierCount')편, 일치도 표시=$(j '[.items[]|select(.match!=null)]|length')명"
ACT="$(sql "SELECT id FROM genres WHERE name='액션'")"
req GET "/api/users/demo_action3/tiers?genre=$ACT&yearFrom=2010&yearTo=2019"
check TC-72 "다른 사람 티어표 장르·연도 범위 필터" "$( [ "$(j .count)" -gt 0 ] && [ "$(j '[.tiers[][]|(.genres|index("액션")!=null) and .year>=2010 and .year<=2019]|all')" = true ] && echo 1 || echo 0)" "$(j .count)편 모두 액션·2010~2019"
req GET /api/users/demo_action3/tiers "" "$T"
check TC-73 "로그인 시 일치도와 다르게 평가한 영화 5편" "$( [ "$(j '.match.percent')" != null ] && [ "$(j '.differences|length')" = 5 ] && [ "$(j .user.demo)" = true ] && echo 1 || echo 0)" "일치도 $(j .match.percent)%, 같이 본 영화 $(j .match.common)편, 다르게 평가 $(j '.differences|length')편, 테스트 사용자=$(j .user.demo)"
req GET /api/users/demo_action3/tiers "" "$LK"
check TC-74 "같이 평가 5편 미만이면 % 없이 편수만" "$( [ "$(j '.match.percent')" = null ] && [ "$(j '.match.common')" -lt 5 ] && echo 1 || echo 0)" "percent=$(j .match.percent), common=$(j .match.common)"
req GET /api/users/nobody_here/tiers
check TC-75 "없는 사용자 404" "$( [ "$STATUS" = 404 ] && [ "$(j .error.code)" = USER_NOT_FOUND ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code) \"$(j .error.message)\""
req GET /api/users/tc_rich/tiers
check TC-76 "공유 주소는 비로그인도 열림" "$( [ "$STATUS" = 200 ] && [ "$(j .count)" -gt 0 ] && [ "$(j .match)" = null ] && echo 1 || echo 0)" "HTTP $STATUS, $(j .count)편, match=$(j .match)"
req GET "/api/me/tiers?genre=$(sql "SELECT id FROM genres WHERE name='드라마'")" "" "$T"
check TC-77 "내 티어표 드라마 필터" "$( [ "$(j .count)" -gt 0 ] && [ "$(j '[.tiers[][]|.genres|index("드라마")!=null]|all')" = true ] && echo 1 || echo 0)" "$(j .count)편 모두 드라마"

# ---------- 관리자 ----------
A="$WORK/a.jar"; signup tc_admin pass1234 'TC관리자' "$A"
STATUS="$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' "$B/admin/collect")"
S1="$STATUS"
STATUS="$(curl -s -o "$WORK/body" -w '%{http_code}' -b "$A" "$B/admin/collect")"
S2="$STATUS"; HAS403="$(grep -c '관리자만 볼 수 있는' "$WORK/body")"
STATUS="$(curl -s -o /dev/null -w '%{http_code}' -b "$A" -X POST --data 'action=latest' "$B/admin/collect")"
check TC-80 "비로그인은 로그인으로, 일반 회원은 403(화면·POST)" "$( [[ "$S1" == "302 "*"/login?next=%2Fadmin%2Fcollect" ]] && [ "$S2" = 403 ] && [ "$HAS403" -ge 1 ] && [ "$STATUS" = 403 ] && echo 1 || echo 0)" "비로그인 $S1, 일반 회원 GET $S2(403 JSP), POST $STATUS"
sql "UPDATE users SET role='ADMIN' WHERE username='tc_admin'"
login tc_admin pass1234 "$A"
STATUS="$(curl -s -o "$WORK/admin.html" -w '%{http_code}' -b "$A" -c "$A" "$B/admin/collect")"
ROWS="$(grep -c '<tr' "$WORK/admin.html")"
MOV="$(sql "SELECT FORMAT(COUNT(*),0) FROM movies")"
check TC-81 "관리자에게 JSP 수집 기록 표·통계(서버에서 그린 HTML)" "$( [ "$STATUS" = 200 ] && [ "$ROWS" -ge 2 ] && grep -q "${MOV}편" "$WORK/admin.html" && echo 1 || echo 0)" "HTTP $STATUS, 표 행 $ROWS개, 영화 수 ${MOV}편 표시"
STATUS="$(curl -s -o /dev/null -w '%{http_code}' -b "$A" -X POST --data 'action=latest&csrfToken=wrong' "$B/admin/collect")"
check TC-82 "보안 토큰 없는 수집 요청 400" "$(is "$STATUS" 400)" "HTTP $STATUS"
TOKEN="$(grep -o 'name="csrfToken" value="[0-9a-f]*"' "$WORK/admin.html" | grep -o '[0-9a-f]\{32\}')"
BEFORE_ID="$(sql "SELECT COALESCE(MAX(id),0) FROM collect_logs")"
STATUS="$(curl -s -o /dev/null -w '%{http_code}' -b "$A" -X POST --data "action=latest&csrfToken=$TOKEN" "$B/admin/collect")"
S1="$STATUS"; sleep 1
RUN="$(sql "SELECT status FROM collect_logs WHERE id>$BEFORE_ID AND job_type='LATEST' ORDER BY id LIMIT 1")"
curl -s -o /dev/null -b "$A" -X POST --data "action=latest&csrfToken=$TOKEN" "$B/admin/collect"
curl -s -o "$WORK/admin2.html" -b "$A" "$B/admin/collect"
FLASH="$(grep -o '이미 수집이 진행 중이에요' "$WORK/admin2.html" | head -1)"
check TC-84 "진행 중에 다시 요청하면 '이미 수집이 진행 중'" "$( [ "$RUN" = RUNNING ] && [ -n "$FLASH" ] && echo 1 || echo 0)" "두 번째 요청 때 기록 상태 $RUN, 안내 \"$FLASH\""
for _ in $(seq 1 120); do
  ST="$(sql "SELECT COUNT(*) FROM collect_logs WHERE id>$BEFORE_ID AND status='RUNNING'")"
  [ "$ST" = 0 ] && break; sleep 2
done
LOGROW="$(sql "SELECT job_type, status, requested_count, inserted_count, updated_count, failed_count, TIMESTAMPDIFF(SECOND, started_at, finished_at) FROM collect_logs WHERE id>$BEFORE_ID AND job_type='LATEST' ORDER BY id")"
NLOG="$(echo "$LOGROW" | grep -c .)"
DETROW="$(sql "SELECT CONCAT(job_type, ' ', status, ' 보강 ', requested_count, '편') FROM collect_logs WHERE id>$BEFORE_ID AND job_type='DETAIL'")"
check TC-83 "최신 영화 수집: RUNNING → SUCCESS/PARTIAL과 수치(두 번 눌러도 한 번만 실행)" "$( [ "$S1" = 303 ] && [ "$NLOG" = 1 ] && echo "$LOGROW" | grep -qE '^LATEST	(SUCCESS|PARTIAL)	[0-9]+	' && echo 1 || echo 0)" "POST $S1, LATEST 기록 ${NLOG}건(종류 상태 요청 신규 갱신 실패 초): $(echo "$LOGROW" | tr '\t' ' '), 이어서 $DETROW"
check TC-85 "초기 수집 기준(3,000편 이상, 한국어 500편 이상)" "$(sql "SELECT (COUNT(*)>=3000 AND SUM(original_language='ko')>=500) FROM movies")" "$(sql "SELECT CONCAT('영화 ', COUNT(*), '편, 한국어 ', SUM(original_language='ko'), '편') FROM movies")"
check TC-87 "상세 보강 후 감독 있는 영화 95% 이상" "$(sql "SELECT (SUM(EXISTS(SELECT 1 FROM movie_credits c WHERE c.movie_id=m.id AND c.role='DIRECTOR'))/COUNT(*) >= 0.95) FROM movies m WHERE m.detail_fetched_at IS NOT NULL")" "$(sql "SELECT CONCAT(ROUND(100*SUM(EXISTS(SELECT 1 FROM movie_credits c WHERE c.movie_id=m.id AND c.role='DIRECTOR'))/COUNT(*),2), '%') FROM movies m WHERE m.detail_fetched_at IS NOT NULL")"
check TC-88 "수집 기록에 요청·신규·갱신·실패 수" "$(sql "SELECT COUNT(*)=SUM(requested_count IS NOT NULL AND inserted_count IS NOT NULL AND updated_count IS NOT NULL AND failed_count IS NOT NULL AND finished_at IS NOT NULL) FROM collect_logs WHERE status<>'RUNNING'")" "$(sql "SELECT CONCAT(COUNT(*), '건, 종류 ', GROUP_CONCAT(DISTINCT job_type)) FROM collect_logs")"
DEMO_C="SELECT u.id, u.username REGEXP '^demo_(action|drama|thriller|family|classic)[1-4]\$' first, COUNT(t.movie_id) c FROM users u LEFT JOIN tiers t ON t.user_id=u.id WHERE u.is_demo GROUP BY u.id"
check TC-89 "시연 데이터: 테스트 사용자 125명(1차 20명 80~200편, 2차 105명 30~320편, 적게 매긴 사람이 더 많음)" "$(sql "SELECT COUNT(*)=125 AND SUM(first)=20 AND MIN(IF(first,c,999))>=80 AND MAX(IF(first,c,0))<=200 AND MIN(IF(first,999,c))>=30 AND MAX(IF(first,0,c))<=320 AND SUM(NOT first AND c<=80)>SUM(NOT first AND c>=150) FROM ($DEMO_C) x")" "$(sql "SELECT CONCAT(COUNT(*), '명, 1차 ', SUM(first), '명 ', MIN(IF(first,c,999)), '~', MAX(IF(first,c,0)), '편, 2차 ', MIN(IF(first,999,c)), '~', MAX(IF(first,0,c)), '편(80편 이하 ', SUM(NOT first AND c<=80), '명, 150편 이상 ', SUM(NOT first AND c>=150), '명)') FROM ($DEMO_C) x")"

TOP60="SELECT movie_id FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.is_demo GROUP BY movie_id ORDER BY COUNT(*) DESC, movie_id LIMIT 60"
TOP30="SELECT movie_id, COUNT(*) c FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.is_demo GROUP BY movie_id ORDER BY COUNT(*) DESC, movie_id LIMIT 30"
# 1차 20명끼리 많이 매긴 상위 60편 기준(2차 105명이 들어오기 전 규칙)
IS_FIRST="u.username REGEXP '^demo_(action|drama|thriller|family|classic)[1-4]\$'"
TOP60F="SELECT movie_id FROM tiers t JOIN users u ON u.id=t.user_id WHERE $IS_FIRST GROUP BY movie_id ORDER BY COUNT(*) DESC, movie_id LIMIT 60"
FIRST20="SELECT t.user_id, COUNT(*) c FROM tiers t JOIN ($TOP60F) top USING(movie_id) JOIN users u ON u.id=t.user_id WHERE $IS_FIRST GROUP BY t.user_id"
FAMOUS="SELECT m.id, (SELECT COUNT(*) FROM tiers t WHERE t.movie_id=m.id) c FROM movies m WHERE m.vote_count>=3000"
check TC-100 "시연 데이터: 1차 20명은 자기들끼리 많이 매긴 상위 60편 중 42편 이상, 전체 상위 30편은 편마다 50명 이상, 투표 3,000표 이상 영화는 티어 3건 이상" "$(sql "SELECT (SELECT MIN(c)>=42 FROM ($FIRST20) a) AND (SELECT MIN(c)>=50 FROM ($TOP30) b) AND (SELECT SUM(c<3)=0 FROM ($FAMOUS) f)")" "$(sql "SELECT CONCAT('1차 ', (SELECT CONCAT(MIN(c),'~',MAX(c)) FROM ($FIRST20) a), '편, 상위 30편 ', (SELECT CONCAT(MIN(c),'~',MAX(c)) FROM ($TOP30) b), '명, 3,000표 이상 ', (SELECT COUNT(*) FROM ($FAMOUS) f), '편 중 3건 미만 ', (SELECT SUM(c<3) FROM ($FAMOUS) f), '편')")"

# 온보딩 첫 묶음: 전체 20편, 한국 영화 10편이 각각 MovieTier 티어 수 내림차순
signup tc_onb pass1234 '온보딩' "$WORK/onb.jar"
req GET /api/onboarding/movies "" "$WORK/onb.jar"
ONB_OK="$(jq '[.items[:20][].tierCount] as $a | [.items[20:][].tierCount] as $b | (.items|length)==30 and $a==($a|sort|reverse) and $b==($b|sort|reverse) and ([.items[20:][].originalLanguage]|all(.=="ko"))' "$WORK/body")"
check TC-101 "온보딩 첫 묶음이 많이 매긴 순(전체 20 + 한국 10)" "$(is "$ONB_OK" true)" "$(jq -r '"전체 티어 수 " + ([.items[:20][].tierCount]|map(tostring)|join(",")) + " / 한국 " + ([.items[20:][].tierCount]|map(tostring)|join(","))' "$WORK/body")"

# 취향 그룹별 일치도: 각 그룹 첫 사용자의 티어를 그대로 복사한 시험 계정으로 로그인해 사용자 목록의 일치도를 본다
# (복사본과 다른 사람의 일치도 = 원래 사용자와 다른 사람의 일치도)
RESULT=""; OKALL=1
for g in action classic drama family thriller; do
  CJ="$WORK/c_$g.jar"; signup "tc_c_$g" pass1234 "복사$g" "$CJ"
  sql "INSERT INTO tiers (user_id, movie_id, score) SELECT (SELECT id FROM users WHERE username='tc_c_$g'), movie_id, score FROM tiers WHERE user_id=(SELECT id FROM users WHERE username='demo_${g}1')"
  req GET /api/users "" "$CJ"
  SAME="$(j "[.items[]|select(.username|startswith(\"demo_$g\")) | select(.username!=\"demo_${g}1\") | .match.percent | select(.!=null)] | if length>0 then (add/length|round) else null end")"
  OTHER="$(j "[.items[]|select(.isDemo and (.username|startswith(\"demo_$g\")|not)) | .match.percent | select(.!=null)] | if length>0 then (add/length|round) else null end")"
  [ "$SAME" != null ] && [ "$OTHER" != null ] && [ "$SAME" -gt "$OTHER" ] || OKALL=0
  RESULT="$RESULT $g 같은 그룹 ${SAME}% / 다른 그룹 ${OTHER}%,"
done
check TC-86 "시연 데이터: 같은 취향 그룹 일치도가 다른 그룹보다 높음" "$OKALL" "${RESULT%,}"

# ---------- 예외·보안 ----------
req GET /api/nothing; S1="$STATUS"; C1="$(j .error.code 2>/dev/null || echo JSON아님)"
req DELETE /api/movies; S2="$STATUS"; C2="$(j .error.code)"
check TC-90 "없는 API 404, 허용 안 된 메서드 405(JSON 오류 형식)" "$( [ "$S1" = 404 ] && [ "$C1" = NOT_FOUND ] && [ "$S2" = 405 ] && [ "$C2" = METHOD_NOT_ALLOWED ] && echo 1 || echo 0)" "/api/nothing $S1 $C1, DELETE /api/movies $S2 $C2"
req POST /api/auth/login '{"username":' "$WORK/x.jar"
check TC-91 "깨진 JSON 400" "$( [ "$STATUS" = 400 ] && [ "$(j .error.code)" = INVALID_INPUT ] && echo 1 || echo 0)" "HTTP $STATUS \"$(j .error.message)\""
H="$(curl -s -D - -o /dev/null -H 'X-Forwarded-Proto: https' -H 'Content-Type: application/json' --data '{"username":"tc_user","password":"pass1234"}' "$B/api/auth/login" | grep -i '^set-cookie' | tr -d '\r')"
H2="$(curl -s -D - -o /dev/null -H 'Content-Type: application/json' --data '{"username":"tc_user","password":"pass1234"}' "$B/api/auth/login" | grep -i '^set-cookie' | tr -d '\r')"
check TC-92 "https 프록시 뒤에서 세션 쿠키 Secure·HttpOnly·SameSite" "$( echo "$H" | grep -q 'Secure' && echo "$H" | grep -q 'HttpOnly' && echo "$H" | grep -q 'SameSite=Lax' && ! echo "$H2" | grep -q 'Secure' && echo 1 || echo 0)" "X-Forwarded-Proto: https → $(echo "$H" | sed -E 's/JSESSIONID=[^;]+/JSESSIONID=…/;s/^Set-Cookie: //I') / 헤더 없음 → Secure 없음"
req GET "/api/movies?q=%27%20OR%201%3D1%20--%20"
check TC-93 "SQL 특수문자 검색어는 글자 그대로 검색" "$( [ "$STATUS" = 200 ] && [ "$(j .total)" = 0 ] && echo 1 || echo 0)" "q=\"' OR 1=1 -- \" → HTTP $STATUS, $(j .total)편"
req GET /api/health
check TC-94 "상태 확인" "$( [ "$(j .status)" = ok ] && [ "$(j .db)" = ok ] && echo 1 || echo 0)" "$(cat "$WORK/body")"

# 캐시 헤더: 첫 화면·React 경로는 매번 확인(no-cache), 해시 붙은 /assets/*(JS·CSS)는 1년, API는 no-store 그대로
cc() { curl -s -D - -o /dev/null "$B$1" | tr -d '\r' | grep -i '^cache-control:' | sed 's/^[^:]*: //I'; }
JS="$(curl -s "$B/" | grep -o '/assets/index-[^"]*\.js' | head -1)"; CSS="$(curl -s "$B/" | grep -o '/assets/app-[^"]*\.css' | head -1)"
C1="$(cc /)"; C2="$(cc /recommend)"; C3="$(cc /movies/603)"; C4="$(cc "$JS")"; C5="$(cc /api/health)"; C6="$( [ -n "$CSS" ] && cc "$CSS")"
check TC-102 "캐시 헤더: index.html·React 경로 no-cache, 해시 붙은 JS·CSS 1년, API no-store" "$( [ "$C1" = no-cache ] && [ "$C2" = no-cache ] && [ "$C3" = no-cache ] && [ "$C4" = 'public, max-age=31536000, immutable' ] && [ "$C6" = 'public, max-age=31536000, immutable' ] && [ "$C5" = no-store ] && echo 1 || echo 0)" "/ → $C1, /recommend → $C2, /movies/603 → $C3, $JS → $C4, $CSS → $C6, /api/health → $C5"

# 응답 시간(AC-N07): 탐색 1초, 추천 2초 안. 각각 5번 재서 가장 느린 값으로 판정
tmax() { local m=0 v; for _ in 1 2 3 4 5; do v="$(curl -s -o /dev/null -w '%{time_total}' -b "${2:-$WORK/none}" "$B$1")"; m="$(awk -v a="$m" -v b="$v" 'BEGIN{print (b>a)?b:a}')"; done; echo "$m"; }
E1="$(tmax '/api/movies?sort=avgTier')"; E2="$(tmax "/api/movies?genre=$GID&decade=2010&lang=ja&sort=release")"; E3="$(tmax '/api/movies?q=%EA%B8%B0%EC%83%9D%EC%B6%A9')"
R1="$(tmax /api/recommendations "$T")"; R2="$(tmax '/api/recommendations?providers=8,337' "$T")"
check TC-95 "응답 시간: 탐색 1초·추천 2초 안(5회 중 최댓값)" "$(awk -v a="$E1" -v b="$E2" -v c="$E3" -v d="$R1" -v e="$R2" 'BEGIN{print (a<1 && b<1 && c<1 && d<2 && e<2)?1:0}')" "탐색 평균순 ${E1}s, 필터 ${E2}s, 제목 ${E3}s / 추천 ${R1}s, OTT 필터 추천 ${R2}s (영화 $(sql "SELECT COUNT(*) FROM movies")편, 티어 $(sql "SELECT COUNT(*) FROM tiers")건)"

echo "# 합계: PASS $PASS, FAIL $FAIL"
[ "$FAIL" = 0 ]
