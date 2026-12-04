#!/usr/bin/env bash
# 20241476-김도훈-(2026-12-05)
# 설정·외부 서비스 상태가 바뀌었을 때의 테스트 케이스(캐시, 키 없음, 잘못된 키, DB 연결 실패)를 실행한다.
# 개발 Tomcat(scripts/dev-tomcat.sh)을 설정 파일만 바꿔 다시 시작하며 확인하고, 끝나면 원래 설정으로 되돌린다.
# 바꾼 설정 파일은 .run/env-test/ 에 잠깐 만들고(권한 600) 끝나면 지운다. 키 값은 출력하지 않는다.
# 사용법: scripts/tc-env.sh
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
B=http://127.0.0.1:18480
SQL="${TC_SQL:-$ROOT/.run/mysql.sh}"
ORIG_ENV="${MOVIETIER_ENV:-$HOME/credentials/movietier/movietier.env}"
ENVDIR="$ROOT/.run/env-test"
LOG="$ROOT/.run/tomcat/logs/catalina.out"
WORK="$(mktemp -d)"
PASS=0
FAIL=0

sql() { "$SQL" -N -B -e "$1"; }
req() {
  local method="$1" path="$2" body="${3:-}" jar="${4:-$WORK/none}"
  local args=(-s -o "$WORK/body" -w '%{http_code}' -X "$method" -b "$jar" -c "$jar")
  [ -n "$body" ] && args+=(-H 'Content-Type: application/json' --data "$body")
  STATUS="$(curl "${args[@]}" "$B$path")"
}
j() { jq -r "$1" "$WORK/body" 2>/dev/null; }
check() {
  if [ "$3" = 1 ]; then PASS=$((PASS + 1)); printf 'PASS | %s | %s | %s\n' "$1" "$2" "$4"
  else FAIL=$((FAIL + 1)); printf 'FAIL | %s | %s | %s\n' "$1" "$2" "$4"; fi
}
log_lines() { grep -c -- "$1" "$LOG" 2>/dev/null || true; }

# 원래 설정 파일에서 한 줄을 빼거나 바꾼 사본을 만든다(값은 화면에 나오지 않는다)
make_env() { # 이름 awk프로그램
  mkdir -p "$ENVDIR"; chmod 700 "$ENVDIR"
  ( umask 077; awk -F= "$2" "$ORIG_ENV" > "$ENVDIR/$1.env" )
}
use_env() { # 설정 파일 경로
  MOVIETIER_ENV="$1" "$ROOT/scripts/dev-tomcat.sh" setup >/dev/null
  "$ROOT/scripts/dev-tomcat.sh" stop >/dev/null
  "$ROOT/scripts/dev-tomcat.sh" start >/dev/null
}
restore() {
  use_env "$ORIG_ENV"
  rm -rf "$ENVDIR" "$WORK"
  sql "DELETE FROM users WHERE username LIKE 'tc\\_%'" >/dev/null 2>&1 || true
}
trap restore EXIT

echo "# 설정·외부 서비스 테스트 $(date '+%F %T')"

# ---------- 캐시(정상 설정) ----------
use_env "$ORIG_ENV"
M1="$(sql "SELECT m.id FROM movies m WHERE m.imdb_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM external_ratings r WHERE r.movie_id=m.id) ORDER BY m.popularity DESC LIMIT 1")"
sql "UPDATE movies SET providers_fetched_at=NULL WHERE id=$M1"
O0="$(log_lines "TMDB OTT 갱신: movie $M1\$")"; R0="$(log_lines "MDBList 호출: tmdb movie $M1\$")"
req GET "/api/movies/$M1/external"
O1="$(log_lines "TMDB OTT 갱신: movie $M1\$")"; R1="$(log_lines "MDBList 호출: tmdb movie $M1\$")"
FETCHED="$(sql "SELECT providers_fetched_at IS NOT NULL FROM movies WHERE id=$M1")"
FIRST="$(j .ratings.status)"
req GET "/api/movies/$M1/external"
O2="$(log_lines "TMDB OTT 갱신: movie $M1\$")"; R2="$(log_lines "MDBList 호출: tmdb movie $M1\$")"
check TC-38 "OTT 캐시: 처음엔 TMDB 호출 후 시각 저장, 두 번째는 호출 안 함" "$( [ $((O1 - O0)) = 1 ] && [ "$FETCHED" = 1 ] && [ $((O2 - O1)) = 0 ] && echo 1 || echo 0)" "영화 $M1, 서버 로그 'TMDB OTT 갱신' 1회차 +$((O1 - O0)) 2회차 +$((O2 - O1)), providers_fetched_at 채워짐=$FETCHED"
check TC-39 "외부 평점 캐시: 두 번째 조회는 MDBList 호출 안 함" "$( [ $((R1 - R0)) = 1 ] && [ $((R2 - R1)) = 0 ] && [ "$(sql "SELECT COUNT(*) FROM external_ratings WHERE movie_id=$M1")" = 1 ] && echo 1 || echo 0)" "서버 로그 'MDBList 호출' 1회차 +$((R1 - R0)) 2회차 +$((R2 - R1)), 첫 결과 status $FIRST, 캐시 행 저장됨"

# ---------- MDBList 키 없음 ----------
make_env no-mdblist '$1!="MDBLIST_API_KEY"'
use_env "$ENVDIR/no-mdblist.env"
M2="$(sql "SELECT m.id FROM movies m WHERE m.imdb_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM external_ratings r WHERE r.movie_id=m.id) ORDER BY m.popularity DESC LIMIT 1")"
req GET "/api/movies/$M2/external"
RS="$(j .ratings.status)"; PS="$(j .providers.status)"; PN="$(j '.providers.items|length')"
req GET "/api/movies/$M2"
check TC-40 "MDBList 키 없음: 외부 평점만 ERROR, 상세·OTT는 정상" "$( [ "$RS" = ERROR ] && [ "$PS" = OK ] && [ "$STATUS" = 200 ] && echo 1 || echo 0)" "영화 $M2, ratings.status=$RS, OTT status=$PS(${PN}곳), 상세 HTTP $STATUS"
ROW1="$(sql "SELECT CONCAT(status, ' ', fetched_at) FROM external_ratings WHERE movie_id=$M2")"
sleep 1; req GET "/api/movies/$M2/external"
ROW2="$(sql "SELECT CONCAT(status, ' ', fetched_at) FROM external_ratings WHERE movie_id=$M2")"
check TC-41 "외부 평점 오류는 캐시에 남겨 곧바로 다시 요청하지 않음(BR-50, 1시간)" "$( [[ "$ROW1" == ERROR* ]] && [ "$ROW1" = "$ROW2" ] && [ "$(j .ratings.status)" = ERROR ] && echo 1 || echo 0)" "첫 조회 후 캐시 \"$ROW1\", 다시 조회 후 \"$ROW2\"(바뀌지 않음, 1시간 기간은 MdbListParsingTest.상태별_캐시_기간)"
sql "DELETE FROM external_ratings WHERE movie_id=$M2"   # 시험용 오류 캐시는 지운다

# ---------- TMDB 키 없음 ----------
make_env no-tmdb '$1!="TMDB_API_KEY"'
use_env "$ENVDIR/no-tmdb.env"
req GET "/api/search/tmdb?q=Barbie&type=movie"
check TC-42 "TMDB 키 없음: TMDB 검색 502와 'TMDB 설정이 없어요'" "$( [ "$STATUS" = 502 ] && [ "$(j .error.code)" = TMDB_UNAVAILABLE ] && [ "$(j .error.message)" = 'TMDB 설정이 없어요' ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code) \"$(j .error.message)\""
req GET /api/movies/496243
check TC-43 "TMDB 키 없음: DB에 있는 영화 상세는 그대로" "$( [ "$STATUS" = 200 ] && [ "$(j .title)" = 기생충 ] && echo 1 || echo 0)" "HTTP $STATUS $(j .title)"
A="$WORK/a.jar"
req POST /api/auth/signup '{"username":"tc_envadmin","password":"pass1234","displayName":"TC"}' "$A"
NEWID=1084242
while [ "$(sql "SELECT COUNT(*) FROM movies WHERE id=$NEWID")" != 0 ]; do NEWID=$((NEWID + 1)); done
req PUT "/api/tiers/$NEWID" '{"tier":"A"}' "$A"
SAVED="$(sql "SELECT COUNT(*) FROM tiers t JOIN users u ON u.id=t.user_id WHERE u.username='tc_envadmin'")"
check TC-44 "DB에 없는 영화에 티어 + TMDB 실패 → 502, 티어 저장 안 함(EX-E07)" "$( [ "$STATUS" = 502 ] && [ "$SAVED" = 0 ] && echo 1 || echo 0)" "영화 $NEWID, HTTP $STATUS \"$(j .error.message)\", 저장된 티어 $SAVED줄"
sql "UPDATE users SET role='ADMIN' WHERE username='tc_envadmin'"
req POST /api/auth/login '{"username":"tc_envadmin","password":"pass1234"}' "$A"
curl -s -b "$A" -o "$WORK/admin.html" "$B/admin/collect"
WARN="$(grep -c 'TMDB 설정이 없어요' "$WORK/admin.html")"; DIS="$(grep -A1 'name="csrfToken"' "$WORK/admin.html" | grep -c 'disabled')"
check TC-45 "TMDB 키 없음: 관리자 화면 경고와 수집 버튼 막힘" "$( [ "$WARN" -ge 1 ] && [ "$DIS" = 1 ] && echo 1 || echo 0)" "경고 문구 ${WARN}곳, 버튼 disabled=$DIS"

# ---------- TMDB 키 틀림 ----------
make_env bad-tmdb '$1=="TMDB_API_KEY"{print "TMDB_API_KEY=0000000000wrong"; next} {print}'
use_env "$ENVDIR/bad-tmdb.env"
req GET "/api/search/tmdb?q=Barbie&type=movie"
check TC-46 "TMDB 오류(잘못된 키 401): 502와 안내 문구" "$( [ "$STATUS" = 502 ] && [ "$(j .error.code)" = TMDB_UNAVAILABLE ] && echo 1 || echo 0)" "HTTP $STATUS $(j .error.code) \"$(j .error.message)\""
req GET /api/movies/496243
check TC-47 "TMDB 오류여도 DB 정보는 그대로" "$( [ "$STATUS" = 200 ] && [ "$(j .title)" = 기생충 ] && echo 1 || echo 0)" "HTTP $STATUS $(j .title)"

# ---------- DB 연결 실패 ----------
make_env db-down '$1=="DB_URL"{sub(/:3317\//, ":3399/")} {print}'
use_env "$ENVDIR/db-down.env"
# Servlet의 log()는 localhost.날짜.log에, 나머지는 catalina.out에 남는다. 두 파일의 새로 생긴 줄을 본다
APPLOG="$ROOT/.run/tomcat/logs/localhost.$(date +%F).log"
touch "$APPLOG"
L0="$(wc -l < "$LOG")"; A0="$(wc -l < "$APPLOG")"
req GET /api/movies; S1="$STATUS"; C1="$(j .error.code)"; M1MSG="$(j .error.message)"
req GET /api/health; S2="$STATUS"; HB="$(cat "$WORK/body")"
PW="$(awk -F= '$1=="DB_PASSWORD"{print substr($0, index($0,"=")+1)}' "$ORIG_ENV")"
NEWLOG="$( { tail -n +"$((L0 + 1))" "$LOG"; tail -n +"$((A0 + 1))" "$APPLOG"; } )"
LEAK="$(printf '%s' "$NEWLOG" | grep -cF -- "$PW")"
LOGGED="$(printf '%s' "$NEWLOG" | grep -c 'API 처리 중 오류')"
CAUSE="$(printf '%s' "$NEWLOG" | grep -o 'CommunicationsException: [^.]*' | head -1)"
check TC-48 "DB 연결 실패: 500 SERVER_ERROR, 로그에 원인 기록·비밀번호 없음" "$( [ "$S1" = 500 ] && [ "$C1" = SERVER_ERROR ] && [ "$LOGGED" -ge 1 ] && [ "$LEAK" = 0 ] && echo 1 || echo 0)" "/api/movies $S1 $C1 \"$M1MSG\", /api/health $S2 $HB, 서버 로그 오류 기록 ${LOGGED}건(원인 $CAUSE), 로그에 비밀번호 ${LEAK}건"

echo "# 합계: PASS $PASS, FAIL $FAIL"
[ "$FAIL" = 0 ]
