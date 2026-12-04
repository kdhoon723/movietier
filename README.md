# MovieTier

본 영화를 S/A/B/C/D 티어로 매기면, 나와 취향이 비슷한 사람들의 평가로 "나에게 맞는 예상 티어"와 추천 영화를 보여주는 웹 서비스입니다. 영화 데이터는 TMDB Open API로 수집해 MySQL에 저장합니다.

2026-2학기 웹프로그래밍 기말 과제 · 김도훈(20241476)

- 요구사항: [docs/requirements.md](docs/requirements.md)
- 설계: [docs/design.md](docs/design.md)

## 기술 스택
Java 17 · Jakarta Servlet/JSP/JSTL · Tomcat 11 · Maven · MySQL 8.4(JDBC) · Gson · React 19 + TypeScript(Vite, React Router) · Bootstrap 5(Sass 자체 테마) · dnd-kit · html-to-image · Pretendard

## 실행 방법

### 1. 준비
- JDK 17 이상, Maven 3.9, Tomcat 11, MySQL 8.x, Node 22
- 설정 파일: [.env.example](.env.example)을 저장소 밖에 복사해 값을 채우고, 그 경로를 환경변수 `MOVIETIER_ENV`로 지정합니다(같은 이름의 환경변수로 줘도 됩니다).
  - `TMDB_API_KEY`: TMDB v3 API 키
  - `MDBLIST_API_KEY`: MDBList API 키
  - `DB_URL`, `DB_USER`, `DB_PASSWORD`: MySQL 접속 정보

### 2. DB 만들기
```bash
mysql -u <사용자> -p movietier < db/schema.sql
```

### 3. 영화 수집(TMDB)
```bash
export MOVIETIER_ENV=/path/to/movietier.env
mvn -q -DskipFrontend=true compile exec:java -Dexec.args=initial   # 목록 수집(인기·평점 상위·한국 영화·트렌딩)
mvn -q -DskipFrontend=true compile exec:java -Dexec.args=detail    # 상세 보강(감독·출연·국내 OTT·IMDb ID)
mvn -q -DskipFrontend=true compile exec:java -Dexec.mainClass=com.movietier.tool.DemoSeedMain   # 시연용 테스트 사용자 20명과 티어
```

### 4. 서버 실행
```bash
mvn package                       # frontend의 npm ci·npm run build까지 실행해 React 화면을 넣은 target/movietier.war
scripts/dev-tomcat.sh restart     # .run/tomcat 에 CATALINA_BASE를 만들고 ROOT로 배포, http://127.0.0.1:18480/
curl http://127.0.0.1:18480/api/health
```
- 화면: http://127.0.0.1:18480/ (React), 관리자 수집 화면: http://127.0.0.1:18480/admin/collect (JSP)
- 관리자 지정: 가입한 뒤 `db/admin.sql`의 아이디를 바꿔 실행합니다.

### 5. 화면 개발(선택)
```bash
cd frontend
npm ci
npm run dev        # http://127.0.0.1:5174/ , /api·/admin 요청은 Tomcat(18480)으로 넘긴다
npm run typecheck  # TypeScript 검사
```

## 테스트
```bash
mvn test                 # JUnit(점수 계산, TMDB 재시도 규칙, 파싱 등)
scripts/tc-api.sh        # API 테스트 케이스(curl). 개발 Tomcat 실행·시연 데이터 적재 상태에서
scripts/tc-env.sh        # 키 없음·잘못된 키·DB 연결 실패·캐시 테스트(설정을 바꿔 개발 Tomcat을 다시 시작한 뒤 원래대로 되돌림)
```
테스트 케이스는 [docs/test-cases.md](docs/test-cases.md), 결과는 [docs/test-results.md](docs/test-results.md)에 있습니다.

## 운영 배포
운영 Tomcat은 `172.17.0.1:8795`(shutdown 8796)에만 열고, 앞단의 Cloudflare 터널이 https://movietier.kdhoon.me 요청을 이 주소로 넘깁니다. CATALINA_BASE는 `~/.local/share/movietier/tomcat`, 설정 파일은 `MOVIETIER_ENV=/home/kdhoon/credentials/movietier/movietier.env`입니다.

```bash
# 1. 빌드(React 빌드 포함)
mvn package
# 2. CATALINA_BASE 만들기 + WAR 배포 + systemd 사용자 유닛 설치(deploy/movietier.service)
scripts/prod-setup.sh
# 3. 서비스 시작(부팅 때 자동 시작은 loginctl enable-linger 상태여야 한다)
systemctl --user enable --now movietier
# 4. 확인
curl http://172.17.0.1:8795/api/health
journalctl --user -u movietier -n 50
# 5. Cloudflare 터널에서 movietier.kdhoon.me → http://172.17.0.1:8795 로 연결한 뒤
curl -sI https://movietier.kdhoon.me/
```
- 다시 배포: `mvn package && scripts/prod-setup.sh deploy && systemctl --user restart movietier`
- https: 터널이 보내는 `X-Forwarded-Proto: https`를 `src/main/webapp/META-INF/context.xml`의 RemoteIpValve가 반영해 세션 쿠키에 `Secure`가 붙습니다. 이 헤더는 내부 주소(127.x, 10.x, 172.16~31.x, 192.168.x)에서 온 요청일 때만 믿습니다.

## 출처
This product uses the TMDB API but is not endorsed or certified by TMDB.
