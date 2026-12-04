//20241476-김도훈-(2026-12-05)
// 추천(FR-41, 47): 예상 티어가 높은 안 본 영화, 장르 필터, 국내 OTT 필터(여러 개는 하나라도 있으면)
import { useState } from 'react';
import { Link } from 'react-router';
import { api, tmdbImage } from '../api/client';
import { useAuth } from '../components/AuthContext';
import MovieCard from '../components/MovieCard';
import Poster from '../components/Poster';
import { EmptyState, ErrorState, LockedState, PosterGridSkeleton } from '../components/StateViews';
import TierBadge from '../components/TierBadge';
import { useAsync } from '../hooks/useAsync';

export default function RecommendPage() {
  const { user } = useAuth();
  const [genre, setGenre] = useState('');
  const [providers, setProviders] = useState<number[]>([]);
  const genres = useAsync(() => api.genres(), []);
  const providerList = useAsync(() => api.providers(), []);
  const { state, reload } = useAsync(() => api.recommendations(genre, providers), [genre, providers.join(','), user?.tierCount]);

  const toggleProvider = (id: number) =>
    setProviders((p) => (p.includes(id) ? p.filter((x) => x !== id) : [...p, id]));

  if (state.status === 'success' && state.data.locked) {
    return <div className="container"><h1 className="h4 mb-3">추천</h1><LockedState what="추천" count={state.data.myTierCount} goal={state.data.goal} /></div>;
  }

  const items = state.status === 'success' ? state.data.items ?? [] : [];

  return (
    <div className="container">
      <h1 className="h4 mb-1">나를 위한 추천</h1>
      <p className="small text-body-secondary mb-3">나와 비슷하게 티어를 매긴 사람들이 좋게 본, 내가 아직 안 매긴 영화예요.</p>
      <div className="panel mb-3">
        <div className="panel-title">장르</div>
        <div className="chip-row chip-scroll mb-3" data-testid="genre-chips">
          <button type="button" className={'chip' + (genre === '' ? ' active' : '')} onClick={() => setGenre('')}>전체</button>
          {genres.state.status === 'success' && genres.state.data.map((g) => (
            <button key={g.id} type="button" className={'chip' + (genre === String(g.id) ? ' active' : '')}
                    onClick={() => setGenre(genre === String(g.id) ? '' : String(g.id))}>{g.name}</button>
          ))}
        </div>
        <div className="panel-title">볼 수 있는 OTT <span className="fw-normal">(여러 개 고르면 하나라도 있는 영화)</span></div>
        <div className="chip-row chip-scroll" data-testid="ott-chips">
          {providerList.state.status === 'loading' && <span className="small text-body-secondary">불러오는 중…</span>}
          {providerList.state.status === 'error' && <span className="small text-body-secondary">OTT 목록을 불러오지 못했어요</span>}
          {providerList.state.status === 'success' && providerList.state.data.slice(0, 10).map((p) => (
            <button key={p.id} type="button" className={'chip' + (providers.includes(p.id) ? ' active' : '')}
                    aria-pressed={providers.includes(p.id)} onClick={() => toggleProvider(p.id)}>
              {p.logoPath && <img src={tmdbImage(p.logoPath, 'w92') ?? ''} alt="" />}{p.name}
            </button>
          ))}
          {providers.length > 0 && <button type="button" className="btn btn-link btn-sm" onClick={() => setProviders([])}>OTT 선택 지우기</button>}
        </div>
      </div>

      {state.status === 'loading' && <PosterGridSkeleton count={8} />}
      {state.status === 'error' && <ErrorState error={state.error} onRetry={reload} />}
      {state.status === 'success' && (
        items.length === 0 ? (
          providers.length > 0
            ? <EmptyState title="이 OTT에서 볼 수 있는 추천 영화가 없어요" action={{ onClick: () => setProviders([]), label: 'OTT 선택 지우기' }}>다른 OTT를 고르거나 장르를 바꿔 보세요.</EmptyState>
            : genre
              ? <EmptyState title="이 장르의 추천 영화가 없어요" action={{ onClick: () => setGenre(''), label: '전체 장르 보기' }} />
              : <>
                  <EmptyState title="아직 추천할 영화가 없어요. 티어를 더 매겨 보세요" action={{ to: '/explore', label: '영화 더 매기기' }}>
                    비슷한 사용자가 부족해요. 영화를 더 매기면 취향이 비슷한 사람을 찾기 쉬워져요.
                  </EmptyState>
                  {(state.data.fallback ?? []).length > 0 && (
                    <section className="mt-4" data-testid="fallback">
                      <h2 className="section-title">대신 우리 평균 상위 영화</h2>
                      <p className="small text-body-secondary">MovieTier 사용자들의 평균 티어가 높은 영화 중 아직 안 매긴 영화예요. 예상 티어가 아니에요.</p>
                      <div className="poster-grid">{(state.data.fallback ?? []).map((m) => <MovieCard key={m.id} movie={m} />)}</div>
                    </section>
                  )}
                </>
        ) : (
          <>
            <div className="small text-body-secondary mb-2" data-testid="rec-count">
              {items.length}편{state.data.widened && ' · A 이상 추천이 10편보다 적어 B 티어까지 넓혀 보여줘요'}
            </div>
            <div className="row g-3" data-testid="recommendations">
              {items.map((r) => (
                <div key={r.movie.id} className="col-12 col-sm-6 col-lg-4">
                  <div className="panel d-flex gap-3 p-2 h-100" data-movie={r.movie.id}>
                    <Link to={'/movies/' + r.movie.id} style={{ width: 92, flex: '0 0 92px' }}>
                      <Poster path={r.movie.posterPath} title={r.movie.title} size="w185" />
                    </Link>
                    <div className="flex-grow-1 min-w-0 py-1">
                      <Link to={'/movies/' + r.movie.id} className="fw-bold text-body d-block text-truncate">{r.movie.title}</Link>
                      <div className="small text-body-secondary mb-2">{r.movie.year ?? ''} · {r.movie.genres.slice(0, 2).join(' · ')}</div>
                      <div className="d-flex align-items-center gap-2 mb-2">
                        <TierBadge tier={r.prediction.tier} />
                        <div className="small lh-sm">
                          <div><strong>예상 {r.prediction.score.toFixed(1)}</strong></div>
                          <div className="text-body-secondary">비슷한 {r.prediction.neighborCount}명 기준</div>
                        </div>
                      </div>
                      <div className="d-flex flex-wrap gap-1 align-items-center" data-testid="rec-ott">
                        {r.providers.length === 0
                          ? <span className="small text-body-secondary">국내 정액제 OTT 정보 없음</span>
                          : r.providers.map((p) => p.logoPath
                            ? <img key={p.id} className="provider-logo sm" src={tmdbImage(p.logoPath, 'w92') ?? ''} alt={p.name} title={p.name} />
                            : <span key={p.id} className="small">{p.name}</span>)}
                      </div>
                    </div>
                  </div>
                </div>
              ))}
            </div>
            <p className="small text-body-secondary mt-3 mb-0">OTT 정보: JustWatch 제공</p>
          </>
        )
      )}
    </div>
  );
}
