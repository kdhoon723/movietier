//20241476-김도훈-(2026-12-05)
// 사용자 목록(FR-44): 평가 수, 로그인 시 일치도. 일치도순·평가 많은 순
import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import { useAuth } from '../components/AuthContext';
import DemoBadge from '../components/DemoBadge';
import { BlockSkeleton, EmptyState, ErrorState } from '../components/StateViews';
import { useAsync } from '../hooks/useAsync';

export default function UsersPage() {
  const { user, checking } = useAuth();
  const [sort, setSort] = useState<'match' | 'tierCount' | null>(null);
  const effective = sort ?? (user ? 'match' : 'tierCount');
  const { state, reload } = useAsync(() => (checking ? new Promise<never>(() => {}) : api.users(effective)), [effective, checking, user?.id]);

  return (
    <div className="container">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h1 className="h4 mb-0">사용자</h1>
        <div className="btn-group btn-group-sm" role="group" aria-label="정렬">
          <button type="button" className={'btn ' + (effective === 'match' ? 'btn-primary' : 'btn-secondary')} disabled={!user}
                  onClick={() => setSort('match')}>일치도순</button>
          <button type="button" className={'btn ' + (effective === 'tierCount' ? 'btn-primary' : 'btn-secondary')}
                  onClick={() => setSort('tierCount')}>평가 많은 순</button>
        </div>
      </div>
      {!user && !checking && <div className="small text-body-secondary mb-3"><Link to="/login?next=%2Fusers">로그인</Link>하면 나와의 취향 일치도를 볼 수 있어요.</div>}
      {state.status === 'loading' && <BlockSkeleton height={300} />}
      {state.status === 'error' && <ErrorState error={state.error} onRetry={reload} />}
      {state.status === 'success' && (state.data.items.length === 0
        ? <EmptyState title="아직 티어를 매긴 사용자가 없어요" />
        : <div className="row g-2 g-md-3" data-testid="users">
            {state.data.items.filter((u) => u.username !== user?.username).map((u) => (
              <div key={u.username} className="col-12 col-md-6 col-lg-4">
                <Link to={'/u/' + u.username} className="panel user-card d-block text-decoration-none text-body h-100" data-user={u.username}>
                  <div className="d-flex flex-wrap align-items-baseline column-gap-2 min-w-0">
                    <span className="fw-bold">{u.displayName}</span>{u.isDemo && <DemoBadge />}
                    <span className="small text-body-secondary ms-auto">@{u.username} · {u.tierCount}편</span>
                  </div>
                  {u.match && (u.match.available && u.match.percent !== null
                    ? <div className="d-flex align-items-center gap-2 mt-2 small">
                        <span className="match-pill">{u.match.percent}%</span>
                        <div className="progress flex-grow-1" style={{ height: 6 }}><div className="progress-bar" style={{ width: u.match.percent + '%' }} /></div>
                        <span className="text-body-secondary text-nowrap">같이 본 {u.match.common}편</span>
                      </div>
                    : <div className="small text-body-secondary mt-2">같이 본 영화 {u.match.common}편 · 5편부터 일치도를 계산해요</div>)}
                </Link>
              </div>
            ))}
          </div>)}
    </div>
  );
}
