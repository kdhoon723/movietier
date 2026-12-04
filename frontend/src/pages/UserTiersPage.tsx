//20241476-김도훈-(2026-12-05)
// 다른 사람 티어표(FR-45, 46): 공유 링크 대상. 로그인하면 일치도와 나와 다르게 평가한 영화
import { useRef, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import { api, ApiError, type BoardFilter } from '../api/client';
import type { Match } from '../api/types';
import { useAuth } from '../components/AuthContext';
import { BoardFilters, ExportFooter, ShareButtons, TierRowsView } from '../components/BoardTools';
import DemoBadge from '../components/DemoBadge';
import Poster from '../components/Poster';
import { BlockSkeleton, ErrorState } from '../components/StateViews';
import TierBadge from '../components/TierBadge';
import { useAsync } from '../hooks/useAsync';
import NotFoundPage from './NotFoundPage';

export function MatchText({ match }: { match: Match | null }) {
  if (!match) return null;
  if (match.available && match.percent !== null) {
    return <span><span className="match-pill">{match.percent}%</span> <span className="text-body-secondary small">취향 일치 · 같이 본 영화 {match.common}편</span></span>;
  }
  return <span className="text-body-secondary small">같이 본 영화가 {match.common}편이라 아직 일치도를 몰라요(5편부터)</span>;
}

export default function UserTiersPage() {
  const { username = '' } = useParams();
  const { user } = useAuth();
  const location = useLocation();
  const exportRef = useRef<HTMLDivElement>(null);
  const [filter, setFilter] = useState<BoardFilter>({});
  const { state, reload } = useAsync(() => api.userBoard(username, filter), [username, user?.id, filter.genre, filter.yearFrom, filter.yearTo]);

  if (state.status === 'loading') return <div className="container"><BlockSkeleton height={80} /><div className="mt-3"><BlockSkeleton height={480} /></div></div>;
  if (state.status === 'error') {
    if (state.error instanceof ApiError && state.error.status === 404) return <NotFoundPage what="사용자" />;
    return <div className="container"><ErrorState error={state.error} onRetry={reload} /></div>;
  }
  const b = state.data;
  const mine = user?.username === b.user.username;
  const filtered = Boolean(filter.genre || filter.yearFrom || filter.yearTo);

  return (
    <div className="container">
      <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
        <div>
          <h1 className="h4 mb-1 d-flex align-items-center gap-2 flex-wrap">
            <span>{b.user.displayName}의 티어표</span>{b.user.demo && <DemoBadge />}
          </h1>
          <div className="small text-body-secondary mb-1">@{b.user.username} · {filtered ? '조건에 맞는 영화 ' : ''}{b.count}편</div>
          <div data-testid="match">
            {mine ? <Link to="/me/tiers" className="small">내 티어표에서 편집하기</Link>
              : user ? <MatchText match={b.match} />
              : <span className="small text-body-secondary"><Link to={'/login?next=' + encodeURIComponent(location.pathname)}>로그인</Link>하면 나와의 취향 일치도를 볼 수 있어요</span>}
          </div>
        </div>
        <ShareButtons username={b.user.username} target={exportRef} />
      </div>
      <div className="panel mb-3"><BoardFilters filter={filter} onChange={setFilter} /></div>
      <div ref={exportRef} className="p-2 rounded-3 mb-4" style={{ background: 'var(--mt-bg)' }} data-testid="export-area">
        <TierRowsView tiers={b.tiers} />
        <ExportFooter username={b.user.username} displayName={b.user.displayName} />
      </div>

      {user && !mine && (
        <section>
          <h2 className="section-title">나와 다르게 평가한 영화</h2>
          {b.differences.length === 0
            ? <div className="state-box">같이 평가한 영화 중 티어가 다른 영화가 없어요.</div>
            : <div className="row g-3" data-testid="differences">
                {b.differences.map((d) => (
                  <div key={d.movie.id} className="col-12 col-md-6 col-lg-4">
                    <Link to={'/movies/' + d.movie.id} className="panel d-flex gap-3 align-items-center text-decoration-none text-body p-2">
                      <div style={{ width: 52, flex: '0 0 52px' }}><Poster path={d.movie.posterPath} title={d.movie.title} size="w185" /></div>
                      <div className="flex-grow-1 min-w-0">
                        <div className="fw-semibold text-truncate">{d.movie.title}</div>
                        <div className="small text-body-secondary">{d.movie.year ?? ''}</div>
                      </div>
                      <div className="text-center small"><TierBadge tier={d.theirTier} /><div className="text-body-secondary">{b.user.displayName}</div></div>
                      <div className="text-center small"><TierBadge tier={d.myTier} /><div className="text-body-secondary">나</div></div>
                    </Link>
                  </div>
                ))}
              </div>}
        </section>
      )}
    </div>
  );
}
