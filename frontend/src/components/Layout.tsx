//20241476-김도훈-(2026-12-05)
// 공통 화면 틀: 상단 내비게이션, 본문, 하단 출처 표기(NFR-11), 휴대폰(768px 미만) 하단 탭 바
import { useEffect } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import tmdbLogo from '../assets/tmdb-logo.svg';
import { useAuth } from './AuthContext';

const MENU = [
  { to: '/explore', label: '탐색' },
  { to: '/recommend', label: '추천' },
  { to: '/me', label: '내 티어' },
  { to: '/users', label: '사용자' },
];

export default function Layout() {
  const { user, checking, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const loginPath = '/login?next=' + encodeURIComponent(location.pathname + location.search);

  // 화면을 옮기면 맨 위로 올린다
  useEffect(() => {
    window.scrollTo(0, 0);
  }, [location.pathname]);

  const onLogout = async () => {
    await logout();
    navigate('/');
  };

  const account = checking ? null : user ? (
    <>
      <span className="small text-body-secondary text-truncate nav-user">
        <strong className="text-body">{user.displayName}</strong> · 티어 {user.tierCount}편
      </span>
      {user.role === 'ADMIN' && <a className="btn btn-sm btn-outline-light" href="/admin/collect">관리자</a>}
      <button type="button" className="btn btn-sm btn-secondary" onClick={onLogout}>로그아웃</button>
    </>
  ) : (
    <>
      <Link className="btn btn-sm btn-secondary d-none d-md-inline-block" to={loginPath}>로그인</Link>
      <Link className="btn btn-sm btn-primary" to="/signup">가입하기</Link>
    </>
  );

  const tabs = user || checking ? MENU : MENU.map((m) => (m.to === '/me' ? { to: loginPath, label: '로그인' } : m));

  return (
    <>
      <nav className="navbar navbar-expand-md navbar-dark mt-nav sticky-top">
        <div className="container flex-nowrap">
          <Link className="navbar-brand" to="/">
            <span className="mt-logo" aria-hidden="true"><span /><span /><span /><span /></span>
            MovieTier
          </Link>
          <ul className="navbar-nav me-auto gap-md-1 d-none d-md-flex flex-row">
            {MENU.map((m) => (
              <li className="nav-item" key={m.to}>
                <NavLink className="nav-link" to={m.to}>{m.label}</NavLink>
              </li>
            ))}
          </ul>
          <div className="d-flex align-items-center gap-2 min-w-0 nav-account">{account}</div>
        </div>
      </nav>

      <main className="mt-main">
        <Outlet />
      </main>

      <footer className="mt-footer">
        <div className="container d-flex flex-column flex-md-row gap-2 justify-content-between">
          <div className="d-flex align-items-center gap-2 flex-wrap">
            <img src={tmdbLogo} alt="TMDB" />
            <span>This product uses the TMDB API but is not endorsed or certified by TMDB.</span>
          </div>
          <div>OTT 정보: JustWatch 제공 · 외부 평점: MDBList 제공</div>
        </div>
      </footer>

      <nav className="mt-tabbar d-md-none" aria-label="주요 메뉴">
        {tabs.map((m) => (
          <NavLink key={m.label} className="mt-tab" to={m.to}>{m.label}</NavLink>
        ))}
      </nav>
    </>
  );
}
