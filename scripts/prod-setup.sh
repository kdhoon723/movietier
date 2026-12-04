#!/usr/bin/env bash
# 20241476-김도훈-(2026-12-05)
# 운영 서버 설치 스크립트. 저장소 밖(~/.local/share/movietier, ~/.config/systemd/user)에 파일을 만든다.
#   scripts/prod-setup.sh          CATALINA_BASE 만들기 + WAR 배포 + systemd 유닛 설치
#   scripts/prod-setup.sh deploy   새로 빌드한 WAR만 교체(서비스 재시작은 직접)
# 먼저 mvn package 로 target/movietier.war 를 만들어 둔다.
# 아래 값은 환경변수로 바꿀 수 있다(설치 확인용). 기본값이 운영 설정이다.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CATALINA_HOME="${CATALINA_HOME:-$HOME/.local/opt/tomcat11}"
BASE="${MOVIETIER_BASE:-$HOME/.local/share/movietier/tomcat}"
HTTP_ADDRESS="${HTTP_ADDRESS:-172.17.0.1}"
HTTP_PORT="${HTTP_PORT:-8795}"
SHUTDOWN_PORT="${SHUTDOWN_PORT:-8796}"
ENV_FILE="${MOVIETIER_ENV:-/home/kdhoon/credentials/movietier/movietier.env}"
UNIT_DIR="${UNIT_DIR:-$HOME/.config/systemd/user}"
WAR="$ROOT/target/movietier.war"

check() {
  [ -x "$CATALINA_HOME/bin/catalina.sh" ] || { echo "Tomcat이 없습니다: $CATALINA_HOME" >&2; exit 1; }
  [ -f "$WAR" ] || { echo "WAR가 없습니다. 먼저 mvn package 를 실행하세요: $WAR" >&2; exit 1; }
  [ -r "$ENV_FILE" ] || { echo "설정 파일을 읽을 수 없습니다: $ENV_FILE" >&2; exit 1; }
}

make_base() {
  mkdir -p "$BASE"/{conf,logs,temp,webapps,work,bin}
  cp "$CATALINA_HOME"/conf/{web.xml,context.xml,logging.properties,catalina.properties} "$BASE/conf/"
  # 접속 주소·포트만 바꾼 server.xml. AJP는 Tomcat 11 기본 설정에서 꺼져 있다
  sed -e "s/port=\"8005\"/port=\"$SHUTDOWN_PORT\"/" \
      -e "s/<Connector port=\"8080\"/<Connector address=\"$HTTP_ADDRESS\" port=\"8080\"/" \
      -e "s/port=\"8080\"/port=\"$HTTP_PORT\"/" \
      "$CATALINA_HOME/conf/server.xml" > "$BASE/conf/server.xml"
  # 기본 예제 앱(ROOT, docs, manager 등)은 쓰지 않는다
  rm -rf "$BASE/webapps"/*
  cat > "$BASE/bin/setenv.sh" <<SETENV
export MOVIETIER_ENV="$ENV_FILE"
export JAVA_OPTS="\${JAVA_OPTS:-} -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Seoul"
SETENV
  echo "CATALINA_BASE: $BASE (HTTP $HTTP_ADDRESS:$HTTP_PORT, shutdown $SHUTDOWN_PORT)"
}

deploy_war() {
  rm -rf "$BASE/webapps/ROOT" "$BASE/webapps/ROOT.war"
  cp "$WAR" "$BASE/webapps/ROOT.war"
  echo "배포: $BASE/webapps/ROOT.war"
}

install_unit() {
  mkdir -p "$UNIT_DIR"
  cp "$ROOT/deploy/movietier.service" "$UNIT_DIR/movietier.service"
  if [ "$UNIT_DIR" = "$HOME/.config/systemd/user" ]; then
    systemctl --user daemon-reload
  fi
  echo "systemd 유닛: $UNIT_DIR/movietier.service"
}

check
case "${1:-all}" in
  all) make_base; deploy_war; install_unit
       echo "다음: systemctl --user enable --now movietier" ;;
  deploy) deploy_war ;;
  *) echo "사용법: $0 [all|deploy]"; exit 1 ;;
esac
