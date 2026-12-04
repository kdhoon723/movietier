//20241476-김도훈-(2026-12-05)
// 홈: 서비스 소개, 로그인 시 추천 상위 6편, 인기 영화, 우리 평균 상위
import { Link } from 'react-router';
import { api } from '../api/client';
import { TIERS } from '../api/types';
import { useAuth } from '../components/AuthContext';
import MovieCard from '../components/MovieCard';
import { EmptyState, ErrorState, PosterGridSkeleton } from '../components/StateViews';
import { useAsync } from '../hooks/useAsync';

function MovieSection({ title, sort, more }: { title: string; sort: string; more: string }) {
  const { state, reload } = useAsync(() => api.movies({ sort }), [sort]);
  return (
    <section className="mb-5">
      <h2 className="section-title">{title}<Link to={more} className="small fw-semibold">더 보기</Link></h2>
      {state.status === 'loading' && <PosterGridSkeleton count={6} />}
      {state.status === 'error' && <ErrorState error={state.error} onRetry={reload} />}
      {state.status === 'success' && (state.data.items.length === 0
        ? <EmptyState title="아직 영화가 없어요" />
        : <div className="poster-grid">{state.data.items.slice(0, 12).map((m) => <MovieCard key={m.id} movie={m} />)}</div>)}
    </section>
  );
}

function RecommendSection() {
  const { state, reload } = useAsync(() => api.recommendations('', []), []);
  return (
    <section className="mb-5">
      <h2 className="section-title">나를 위한 추천<Link to="/recommend" className="small fw-semibold">전체 보기</Link></h2>
      {state.status === 'loading' && <PosterGridSkeleton count={6} />}
      {state.status === 'error' && <ErrorState error={state.error} onRetry={reload} />}
      {state.status === 'success' && ((state.data.items ?? []).length === 0
        ? <EmptyState title="아직 추천할 영화가 없어요" action={{ to: '/explore', label: '영화 더 매기기' }}>
            비슷한 사용자가 매긴 영화가 더 쌓이면 추천이 생겨요.
          </EmptyState>
        : <div className="poster-grid">{(state.data.items ?? []).slice(0, 6).map((r) => <MovieCard key={r.movie.id} movie={r.movie} />)}</div>)}
    </section>
  );
}

export default function HomePage() {
  const { user } = useAuth();
  return (
    <div className="container">
      <section className="home-hero">
        <div className="tier-strip" aria-hidden="true">
          {TIERS.map((t) => <span key={t} className={'tier-badge tier-bg-' + t}>{t}</span>)}
        </div>
        <h1 className="mb-2">본 영화에 티어를 매기면,<br />취향이 비슷한 사람이 영화를 골라 줘요</h1>
        <p className="lead text-body-secondary mb-4">
          S부터 D까지 내 기준으로 매기고, 나와 비슷하게 매긴 사람들의 평가로 아직 안 본 영화의 예상 티어를 확인하세요.
        </p>
        {!user && (
          <div className="d-flex gap-2 flex-wrap">
            <Link to="/signup" className="btn btn-primary btn-lg">가입하고 티어 매기기</Link>
            <Link to="/explore" className="btn btn-secondary btn-lg">먼저 둘러보기</Link>
          </div>
        )}
        {user && user.tierCount < 10 && (
          <div className="panel d-flex flex-column flex-md-row align-items-md-center gap-3">
            <div className="flex-grow-1">
              <div className="fw-bold mb-1">{user.displayName}님, 티어 {10 - user.tierCount}편만 더 매기면 추천이 열려요</div>
              <div className="progress" style={{ height: 8 }}>
                <div className="progress-bar" style={{ width: (user.tierCount / 10) * 100 + '%' }} />
              </div>
            </div>
            <Link to="/onboarding" className="btn btn-primary">이어서 매기기</Link>
          </div>
        )}
      </section>
      {user && user.tierCount >= 10 && <RecommendSection />}
      <MovieSection title="지금 인기 있는 영화" sort="popularity" more="/explore?sort=popularity" />
      <MovieSection title="우리 평균 티어가 높은 영화" sort="avgTier" more="/explore?sort=avgTier" />
    </div>
  );
}
