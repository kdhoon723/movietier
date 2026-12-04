#!/usr/bin/env bash
# 20241476-김도훈-(2026-12-05)
# 개발용 Tomcat 실행 스크립트.
# 설치본(CATALINA_HOME)은 건드리지 않고 .run/tomcat 에 CATALINA_BASE를 만들어 쓴다.
# 사용법: scripts/dev-tomcat.sh setup|deploy|start|stop|restart|status|log
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export CATALINA_HOME="${CATALINA_HOME:-$HOME/.local/opt/tomcat11}"
export CATALINA_BASE="$ROOT/.run/tomcat"
export CATALINA_PID="$CATALINA_BASE/tomcat.pid"
export MOVIETIER_ENV="${MOVIETIER_ENV:-$HOME/credentials/movietier/movietier.env}"
HTTP_PORT=18480
SHUTDOWN_PORT=18405
MVN="${MVN:-$HOME/.local/opt/maven/bin/mvn}"

setup() {
  mkdir -p "$CATALINA_BASE"/{conf,logs,temp,webapps,work,bin}
  cp "$CATALINA_HOME"/conf/{web.xml,context.xml,logging.properties,catalina.properties} "$CATALINA_BASE/conf/"
  # 포트와 접속 주소(127.0.0.1)만 바꾼 server.xml (AJP는 Tomcat 11 기본 설정에서 이미 꺼져 있다)
  sed -e "s/port=\"8005\"/port=\"$SHUTDOWN_PORT\"/" \
      -e "s/<Connector port=\"8080\"/<Connector address=\"127.0.0.1\" port=\"8080\"/" \
      -e "s/port=\"8080\"/port=\"$HTTP_PORT\"/" \
      "$CATALINA_HOME/conf/server.xml" > "$CATALINA_BASE/conf/server.xml"
  cat > "$CATALINA_BASE/bin/setenv.sh" <<SETENV
export MOVIETIER_ENV="$MOVIETIER_ENV"
export JAVA_OPTS="\${JAVA_OPTS:-} -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Seoul"
SETENV
  echo "CATALINA_BASE 준비: $CATALINA_BASE (HTTP $HTTP_PORT, shutdown $SHUTDOWN_PORT)"
}

deploy() {
  [ -f "$CATALINA_BASE/conf/server.xml" ] || setup
  (cd "$ROOT" && "$MVN" -q -DskipTests package)
  rm -rf "$CATALINA_BASE/webapps/ROOT" "$CATALINA_BASE/webapps/ROOT.war"
  cp "$ROOT/target/movietier.war" "$CATALINA_BASE/webapps/ROOT.war"
  echo "배포: webapps/ROOT.war"
}

is_running() {
  [ -f "$CATALINA_PID" ] && kill -0 "$(cat "$CATALINA_PID")" 2>/dev/null
}

start() {
  [ -f "$CATALINA_BASE/conf/server.xml" ] || setup
  if is_running; then echo "이미 실행 중 (pid $(cat "$CATALINA_PID"))"; return; fi
  "$CATALINA_HOME/bin/catalina.sh" start >/dev/null
  for _ in $(seq 1 60); do
    if curl -s -o /dev/null "http://127.0.0.1:$HTTP_PORT/"; then echo "시작: http://127.0.0.1:$HTTP_PORT/"; return; fi
    sleep 1
  done
  echo "시작 확인 실패. scripts/dev-tomcat.sh log 로 로그를 보세요" >&2
  exit 1
}

stop() {
  if is_running; then
    "$CATALINA_HOME/bin/catalina.sh" stop 20 -force >/dev/null 2>&1 || true
    echo "중지"
  else
    rm -f "$CATALINA_PID"
    echo "실행 중이 아님"
  fi
}

case "${1:-}" in
  setup) setup ;;
  deploy) deploy ;;
  start) start ;;
  stop) stop ;;
  restart) stop; deploy; start ;;
  status) if is_running; then echo "실행 중 (pid $(cat "$CATALINA_PID"))"; else echo "중지됨"; fi ;;
  log) tail -n "${2:-80}" "$CATALINA_BASE/logs/catalina.out" ;;
  *) echo "사용법: $0 setup|deploy|start|stop|restart|status|log"; exit 1 ;;
esac
