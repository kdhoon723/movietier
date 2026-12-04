//20241476-김도훈-(2026-12-05)
// 공통 화면 틀: 상단 내비게이션, 본문, 하단 출처 표기(NFR-11)
import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import tmdbLogo from '../assets/tmdb-logo.svg';
import { useAuth } from './AuthContext';

const MENU = [
  { to: '/explore', label: '탐색' },
  { to: '/recommend', label: '추천' },
  { to: '/me/tiers', label: '내 티어표' },
  { to: '/me/taste', label: '취향 분석' },
  { to: '/users', label: '사용자' },
];

export default function Layout() {
  const { user, checking, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();

  // 화면을 옮기면 휴대폰 메뉴를 닫고 맨 위로 올린다
  useEffect(() => {
    setOpen(false);
    window.scrollTo(0, 0);
  }, [location.pathname]);

  const onLogout = async () => {
    await logout();
    navigate('/');
  };

  return (
    <>
      <nav className="navbar navbar-expand-lg navbar-dark mt-nav sticky-top">
        <div className="container">
          <Link className="navbar-brand" to="/">
            <span className="mt-logo" aria-hidden="true"><span /><span /><span /><span /></span>
            MovieTier
          </Link>
          <button className="navbar-toggler border-0" type="button" aria-label="메뉴 열기" aria-expanded={open}
                  onClick={() => setOpen((v) => !v)}>
            <span className="navbar-toggler-icon" />
          </button>
          <div className={'collapse navbar-collapse' + (open ? ' show' : '')}>
            <ul className="navbar-nav me-auto mb-2 mb-lg-0 gap-lg-1">
              {MENU.map((m) => (
                <li className="nav-item" key={m.to}>
                  <NavLink className="nav-link" to={m.to}>{m.label}</NavLink>
                </li>
              ))}
            </ul>
            <div className="d-flex align-items-center gap-2 pb-2 pb-lg-0">
              {checking ? null : user ? (
                <>
                  <span className="small text-body-secondary">
                    <strong className="text-body">{user.displayName}</strong> · 티어 {user.tierCount}편
                  </span>
                  {user.role === 'ADMIN' && <a className="btn btn-sm btn-outline-light" href="/admin/collect">관리자</a>}
                  <button type="button" className="btn btn-sm btn-secondary" onClick={onLogout}>로그아웃</button>
                </>
              ) : (
                <>
                  <Link className="btn btn-sm btn-secondary" to={'/login?next=' + encodeURIComponent(location.pathname + location.search)}>로그인</Link>
                  <Link className="btn btn-sm btn-primary" to="/signup">가입하기</Link>
                </>
              )}
            </div>
          </div>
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
    </>
  );
}
