-- 20241476-김도훈-(2026-12-05)
-- 관리자 지정: 먼저 화면이나 /api/auth/signup 으로 가입한 뒤, 그 아이디를 관리자로 바꾼다.
-- 사용 예: mysql ... movietier < db/admin.sql  (아이디는 실제 관리자 아이디로 바꿔서 실행)
UPDATE users SET role = 'ADMIN' WHERE username = 'admin' AND is_demo = FALSE;
