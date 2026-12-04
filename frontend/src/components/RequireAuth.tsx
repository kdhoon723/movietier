//20241476-김도훈-(2026-12-05)
// 로그인이 필요한 화면: 로그인하지 않았으면 /login?next=현재주소 로 보낸다(서버도 401을 준다)
import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router';
import { useAuth } from './AuthContext';
import { BlockSkeleton } from './StateViews';

export default function RequireAuth({ children }: { children: ReactNode }) {
  const { user, checking } = useAuth();
  const location = useLocation();
  if (checking) {
    return <BlockSkeleton height={240} />;
  }
  if (!user) {
    const next = location.pathname + location.search;
    return <Navigate to={'/login?next=' + encodeURIComponent(next)} replace />;
  }
  return <>{children}</>;
}
