#!/usr/bin/env bash
# 20241476-김도훈-(2026-12-05)
# 제출용 DB SQL(db/movietier_dump.sql)을 만든다. 빈 MySQL에서 이 파일 하나로 DB·테이블·데이터가 생긴다.
# 사용자는 테스트 사용자(is_demo=1), report_demo, admin만 넣고, 그 밖의 가입 계정과 그 티어는 뺀다.
#   scripts/db-dump.sh [출력 파일]
# 설정: MOVIETIER_ENV 파일의 DB_USER, DB_PASSWORD. MySQL은 컨테이너 movietier-mysql(MYSQL_CONTAINER로 변경)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="${1:-$ROOT/db/movietier_dump.sql}"
ENVF="${MOVIETIER_ENV:?MOVIETIER_ENV 설정 파일 경로가 필요합니다}"
CONTAINER="${MYSQL_CONTAINER:-movietier-mysql}"
DB=movietier
KEEP_USERS="is_demo = 1 OR username IN ('report_demo', 'admin')"

while IFS='=' read -r k v; do
  case "$k" in DB_USER) U="$v";; DB_PASSWORD) P="$v";; esac
done < "$ENVF"

dump() {
  docker exec -e MYSQL_PWD="$P" "$CONTAINER" mysqldump -u"$U" \
    --single-transaction --no-tablespaces --skip-dump-date --set-gtid-purged=OFF \
    --default-character-set=utf8mb4 --hex-blob "$@"
}

{
  echo "-- 20241476-김도훈-(2026-12-05)"
  echo "-- MovieTier 제출용 DB (MySQL 8.4, utf8mb4). scripts/db-dump.sh로 만든다."
  echo "-- 실행: mysql -u <사용자> -p < db/movietier_dump.sql"
  echo "-- 사용자: 테스트 사용자(is_demo=1), report_demo, admin. 비밀번호는 BCrypt 해시만 들어 있다."
  echo
  echo "CREATE DATABASE IF NOT EXISTS $DB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
  echo "USE $DB;"
  echo
  dump "$DB" --ignore-table="$DB.users" --ignore-table="$DB.tiers"
  dump "$DB" users --where="$KEEP_USERS"
  dump "$DB" tiers --where="user_id IN (SELECT id FROM users WHERE $KEEP_USERS)"
} > "$OUT"

echo "만듦: $OUT ($(wc -c < "$OUT") 바이트)"
