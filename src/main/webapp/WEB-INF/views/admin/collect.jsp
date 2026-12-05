<%-- 20241476-김도훈-(2026-12-05) --%>
<%-- 관리자 수집 관리·통계 화면(FR-34). 데이터는 AdminCollectServlet이 request 속성으로 넘기고, 여기서는 JSTL로 그리기만 한다 --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%-- 숫자·날짜 형식을 요청 언어와 상관없이 한국어(3,681)로 고정한다 --%>
<fmt:setLocale value="ko_KR"/>
<!doctype html>
<html lang="ko" data-bs-theme="dark">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <c:if test="${running}">
        <meta http-equiv="refresh" content="5">
    </c:if>
    <title>수집 관리 · MovieTier 관리자</title>
    <%-- React 화면과 같은 자체 테마(Bootstrap Sass 빌드 결과, frontend/src/styles/theme.scss) --%>
    <link rel="icon" type="image/svg+xml" href="${pageContext.request.contextPath}/favicon.svg">
    <link rel="stylesheet" href="${pageContext.request.contextPath}${applicationScope.appCss}">
</head>
<body>
<nav class="navbar navbar-dark mt-nav mb-4">
    <div class="container">
        <a class="navbar-brand" href="${pageContext.request.contextPath}/">
            <span class="mt-logo" aria-hidden="true"><span></span><span></span><span></span><span></span></span>
            MovieTier 관리자
        </a>
        <span class="navbar-text small text-body-secondary"><c:out value="${admin.displayName}"/> (<c:out value="${admin.username}"/>)</span>
    </div>
</nav>

<main class="container pb-5">
    <c:if test="${not tmdbConfigured}">
        <div class="alert alert-warning" role="alert">TMDB 설정이 없어요. 설정 파일에 TMDB_API_KEY를 넣고 서버를 다시 시작해야 수집과 TMDB 검색을 할 수 있어요.</div>
    </c:if>
    <c:if test="${not empty flash}">
        <div class="alert alert-info"><c:out value="${flash}"/></div>
    </c:if>

    <div class="d-flex justify-content-between align-items-center mb-3">
        <h1 class="h3 mb-0">TMDB 수집 관리</h1>
        <form method="post" action="${pageContext.request.contextPath}/admin/collect" class="m-0">
            <input type="hidden" name="action" value="latest">
            <input type="hidden" name="csrfToken" value="${csrfToken}">
            <button type="submit" class="btn btn-primary" ${running or not tmdbConfigured ? 'disabled' : ''}>
                <c:choose>
                    <c:when test="${running}">수집 진행 중…</c:when>
                    <c:otherwise>최신 영화 수집</c:otherwise>
                </c:choose>
            </button>
        </form>
    </div>
    <p class="text-body-secondary small">최신 영화 수집: 최근 60일 개봉작(TMDB discover, 투표 10표 이상) 10페이지와 주간 트렌딩 3페이지를 받아 저장하고, 새 영화의 감독·출연·국내 OTT를 보강합니다.</p>

    <%-- 통계 카드 --%>
    <div class="row g-3 mb-4">
        <div class="col-6 col-md-3">
            <div class="card h-100"><div class="card-body">
                <div class="text-body-secondary small">영화</div>
                <div class="fs-4 fw-bold"><fmt:formatNumber value="${stats.movieCount}"/>편</div>
                <div class="small">한국 영화 <fmt:formatNumber value="${stats.koreanMovieCount}"/> · 검색으로 추가 ${stats.searchMovieCount}</div>
            </div></div>
        </div>
        <div class="col-6 col-md-3">
            <div class="card h-100"><div class="card-body">
                <div class="text-body-secondary small">사용자</div>
                <div class="fs-4 fw-bold">${stats.userCount}명</div>
                <div class="small">테스트 사용자 ${stats.demoUserCount}명 포함</div>
            </div></div>
        </div>
        <div class="col-6 col-md-3">
            <div class="card h-100"><div class="card-body">
                <div class="text-body-secondary small">티어</div>
                <div class="fs-4 fw-bold"><fmt:formatNumber value="${stats.tierCount}"/>건</div>
                <div class="small">실제 회원 ${stats.realUserTierCount}건 · 나머지는 테스트 데이터</div>
            </div></div>
        </div>
        <div class="col-6 col-md-3">
            <div class="card h-100"><div class="card-body">
                <div class="text-body-secondary small">상세·OTT 캐시</div>
                <div class="fs-4 fw-bold"><fmt:formatNumber value="${stats.detailedMovieCount}"/>편</div>
                <div class="small">OTT 7일 안 갱신 <fmt:formatNumber value="${stats.providerCachedCount}"/> · 국내 OTT 있음 <fmt:formatNumber value="${stats.movieWithOttCount}"/></div>
            </div></div>
        </div>
    </div>

    <%-- 수집 기록 --%>
    <div class="card mb-4">
        <div class="card-header fw-semibold">수집 기록 (최근 20건)</div>
        <div class="table-responsive">
            <table class="table table-sm table-hover mb-0 align-middle text-nowrap">
                <thead>
                <tr>
                    <th>#</th><th>종류</th><th>시작</th><th class="num">걸린 시간</th><th>상태</th>
                    <th class="num">받은 편수</th><th class="num">신규</th><th class="num">갱신</th><th class="num">실패</th><th>내용</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="log" items="${logs}">
                    <tr>
                        <td>${log.id}</td>
                        <td>${log.jobLabel}</td>
                        <td class="text-nowrap">${log.startedAtText}</td>
                        <td class="num">
                            <c:choose>
                                <c:when test="${log.durationSeconds != null}">${log.durationSeconds}초</c:when>
                                <c:otherwise>-</c:otherwise>
                            </c:choose>
                        </td>
                        <td>
                            <c:choose>
                                <c:when test="${log.status == 'SUCCESS'}"><span class="badge text-bg-success">성공</span></c:when>
                                <c:when test="${log.status == 'PARTIAL'}"><span class="badge text-bg-warning">일부 실패</span></c:when>
                                <c:when test="${log.status == 'RUNNING'}"><span class="badge text-bg-info">진행 중</span></c:when>
                                <c:otherwise><span class="badge text-bg-danger">실패</span></c:otherwise>
                            </c:choose>
                        </td>
                        <td class="num"><fmt:formatNumber value="${log.requestedCount}"/></td>
                        <td class="num"><fmt:formatNumber value="${log.insertedCount}"/></td>
                        <td class="num"><fmt:formatNumber value="${log.updatedCount}"/></td>
                        <td class="num ${log.failedCount > 0 ? 'text-danger fw-bold' : ''}">${log.failedCount}</td>
                        <td class="small text-body-secondary"><c:out value="${log.message}"/></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty logs}">
                    <tr><td colspan="10" class="text-center text-body-secondary py-4">수집 기록이 없습니다</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </div>

    <div class="row g-4">
        <%-- 티어 분포 --%>
        <div class="col-md-6">
            <div class="card h-100">
                <div class="card-header fw-semibold">전체 티어 분포</div>
                <div class="card-body">
                    <c:forEach var="t" items="${stats.tierDistribution}">
                        <div class="d-flex align-items-center mb-2">
                            <span class="fw-bold me-2 tier-text-${t.name}" style="width:1.5rem">${t.name}</span>
                            <div class="flex-grow-1 me-2">
                                <div class="admin-tier-bar tier-bg-${t.name}" style="width:${t.count * 100 / stats.tierMax}%"></div>
                            </div>
                            <span class="num" style="width:4rem">${t.count}</span>
                        </div>
                    </c:forEach>
                    <p class="small text-body-secondary mb-0">테스트 사용자 20명의 티어는 시연용 테스트 데이터입니다.</p>
                </div>
            </div>
        </div>
        <%-- 장르별 영화 수, 외부 평점 캐시 --%>
        <div class="col-md-6">
            <div class="card mb-4">
                <div class="card-header fw-semibold">장르별 영화 수</div>
                <div class="card-body">
                    <c:forEach var="g" items="${stats.genreCounts}">
                        <span class="chip me-1 mb-1" style="cursor:default"><c:out value="${g.name}"/> ${g.count}</span>
                    </c:forEach>
                </div>
            </div>
            <div class="card">
                <div class="card-header fw-semibold">외부 평점(MDBList) 캐시</div>
                <ul class="list-group list-group-flush">
                    <c:forEach var="r" items="${stats.ratingCache}">
                        <li class="list-group-item d-flex justify-content-between">
                            <span>${r.name}</span><span class="num">${r.count}편</span>
                        </li>
                    </c:forEach>
                    <c:if test="${empty stats.ratingCache}">
                        <li class="list-group-item text-body-secondary">아직 캐시가 없습니다</li>
                    </c:if>
                </ul>
            </div>
        </div>
    </div>
</main>

<footer class="mt-footer"><div class="container">
    This product uses the TMDB API but is not endorsed or certified by TMDB. OTT 정보: JustWatch 제공 · 외부 평점: MDBList 제공
</div></footer>
</body>
</html>
