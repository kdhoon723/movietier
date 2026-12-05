<%-- 20241476-김도훈-(2026-12-05) --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!doctype html>
<html lang="ko" data-bs-theme="dark">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>권한 없음 · MovieTier</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}${applicationScope.appCss}">
</head>
<body>
<main class="container py-5">
    <div class="state-box">
    <h1 class="state-title display-6">403</h1>
    <p class="lead">관리자만 볼 수 있는 화면이에요.</p>
    <a class="btn btn-primary" href="${pageContext.request.contextPath}/">처음으로</a>
    </div>
</main>
</body>
</html>
