//20241476-김도훈-(2026-12-05)
// 영화 상세(FR-15, FR-16): 기본 정보, 세 점수(우리 평균·나의 예상·외부 평점), 분포, 내 티어, 국내 OTT
import { useState } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import { api, ApiError, tmdbImage } from '../api/client';
import { TIERS, type ExternalInfo, type MovieDetail, type TierLetter } from '../api/types';
import { useAuth } from '../components/AuthContext';
import Distribution from '../components/Distribution';
import Poster from '../components/Poster';
import { BlockSkeleton, ErrorState } from '../components/StateViews';
import TierBadge from '../components/TierBadge';
import { useToast } from '../components/Toast';
import { useAsync, type AsyncState } from '../hooks/useAsync';
import NotFoundPage from './NotFoundPage';

function AverageCard({ movie }: { movie: MovieDetail }) {
  const s = movie.stats;
  return (
    <div className="panel score-card" data-testid="avg-card">
      <div className="panel-title">우리 평균</div>
      {s.avgTier ? (
        <div className="d-flex align-items-center gap-3">
          <TierBadge tier={s.avgTier} size="lg" />
          <div>
            <div className="score-value">{s.avgScore?.toFixed(1)}</div>
            <div className="score-sub">{s.tierCount}명 평가</div>
          </div>
        </div>
      ) : (
        <div className="score-sub">평가가 3명 이상이면 평균 티어를 보여줘요. 지금 {s.tierCount}명</div>
      )}
    </div>
  );
}

function PredictionCard({ movie, loginPath }: { movie: MovieDetail; loginPath: string }) {
  const p = movie.prediction;
  let body;
  if (p.available && p.tier) {
    body = (
      <div className="d-flex align-items-center gap-3">
        <TierBadge tier={p.tier} size="lg" />
        <div>
          <div className="score-value">{p.score?.toFixed(1)}</div>
          <div className="score-sub">취향이 비슷한 {p.neighborCount}명 기준</div>
        </div>
      </div>
    );
  } else if (p.reason === 'LOGIN_REQUIRED') {
    body = <div className="score-sub">로그인하면 취향이 비슷한 사람들의 평가로 예상 티어를 알려줘요. <Link to={loginPath}>로그인</Link></div>;
  } else if (p.reason === 'NOT_ENOUGH_TIERS') {
    const left = 10 - (p.myTierCount ?? 0);
    body = <div className="score-sub">티어를 {left}편 더 매기면 예상 티어가 열려요. <Link to="/onboarding">매기러 가기</Link></div>;
  } else {
    body = <div className="score-sub"><strong className="text-body">비슷한 사용자가 부족해요.</strong> 이 영화를 본 사람 중 나와 취향이 비슷한 사람이 2명 이상이면 보여줘요. 다른 영화를 더 매기면 비슷한 사람을 찾기 쉬워져요.</div>;
  }
  return <div className="panel score-card" data-testid="prediction-card"><div className="panel-title">나의 예상</div>{body}</div>;
}

function ExternalCard({ state }: { state: AsyncState<ExternalInfo> }) {
  let body;
  if (state.status === 'loading') body = <BlockSkeleton height={56} />;
  else if (state.status === 'error' || state.data.ratings.status === 'ERROR') body = <div className="score-sub">외부 평점을 지금 불러오지 못했어요. 잠시 뒤 다시 열어 보세요.</div>;
  else if (state.data.ratings.status === 'NOT_FOUND') body = <div className="score-sub">이 영화의 외부 평점 정보가 없어요.</div>;
  else {
    const r = state.data.ratings;
    body = (
      <div className="d-flex gap-4 flex-wrap">
        <div><div className="score-value">{r.imdb ?? '-'}<small className="fs-6 text-body-secondary">/10</small></div><div className="score-sub">IMDb{r.imdbVotes ? ' · ' + r.imdbVotes.toLocaleString() + '표' : ''}</div></div>
        <div><div className="score-value">{r.rtCritic != null ? r.rtCritic + '%' : '-'}</div><div className="score-sub">로튼토마토 평론가</div></div>
        <div><div className="score-value">{r.rtAudience != null ? r.rtAudience + '%' : '-'}</div><div className="score-sub">로튼토마토 관객</div></div>
      </div>
    );
  }
  return (
    <div className="panel score-card" data-testid="external-card">
      <div className="panel-title d-flex justify-content-between"><span>외부 평점</span><span className="fw-normal">MDBList 제공</span></div>
      {body}
    </div>
  );
}

function ProvidersPanel({ state }: { state: AsyncState<ExternalInfo> }) {
  let body;
  if (state.status === 'loading') body = <BlockSkeleton height={44} />;
  else if (state.status === 'error') body = <div className="small text-body-secondary">OTT 정보를 불러오지 못했어요.</div>;
  else if (state.data.providers.items.length === 0) {
    body = <div className="small text-body-secondary">{state.data.providers.status === 'ERROR' ? 'OTT 정보를 불러오지 못했어요.' : '국내 정액제 OTT 정보 없음'}</div>;
  } else {
    body = (
      <div className="d-flex flex-wrap gap-3" data-testid="providers">
        {state.data.providers.items.map((p) => (
          <div key={p.id} className="d-flex align-items-center gap-2">
            {p.logoPath && <img className="provider-logo" src={tmdbImage(p.logoPath, 'w92') ?? ''} alt={p.name} />}
            <span className="fw-semibold">{p.name}</span>
          </div>
        ))}
      </div>
    );
  }
  return (
    <div className="panel" data-testid="ott-panel">
      <div className="panel-title d-flex justify-content-between"><span>국내 OTT (정액제)</span><span className="fw-normal">JustWatch 제공</span></div>
      {body}
    </div>
  );
}

function MyTierPanel({ movie, onChange }: { movie: MovieDetail; onChange: (m: MovieDetail) => void }) {
  const { user, setTierCount } = useAuth();
  const toast = useToast();
  const location = useLocation();
  const [saving, setSaving] = useState(false);

  if (!user) {
    return (
      <div className="panel">
        <div className="panel-title">내 티어</div>
        <Link className="btn btn-primary" to={'/login?next=' + encodeURIComponent(location.pathname)}>로그인하고 티어 매기기</Link>
      </div>
    );
  }

  const save = async (tier: TierLetter | null) => {
    setSaving(true);
    try {
      const r = tier ? await api.setTier(movie.id, tier) : await api.removeTier(movie.id);
      onChange({ ...movie, myTier: tier, stats: r.movieStats });
      setTierCount(r.myTierCount);
      toast(tier ? tier + ' 티어로 저장했어요' : '티어를 지웠어요');
    } catch (err) {
      toast(err instanceof ApiError ? err.message : '저장하지 못했어요', { error: true });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="panel">
      <div className="panel-title">내 티어</div>
      <div className="d-flex flex-wrap gap-2 align-items-center" data-testid="my-tier">
        {TIERS.map((t) => (
          <button key={t} type="button" disabled={saving} aria-pressed={movie.myTier === t}
                  className={'tier-choice' + (movie.myTier === t ? ' selected tier-bg-' + t : '')}
                  onClick={() => save(t)}>{t}</button>
        ))}
        {movie.myTier && <button type="button" className="btn btn-link btn-sm text-body-secondary" disabled={saving} onClick={() => save(null)}>지우기</button>}
      </div>
    </div>
  );
}

export default function MovieDetailPage() {
  const { id } = useParams();
  const movieId = Number(id);
  const location = useLocation();
  const { state, reload, setData } = useAsync(() => api.movie(movieId), [movieId]);
  const external = useAsync(() => api.external(movieId), [movieId]);

  if (!Number.isInteger(movieId) || movieId <= 0) return <NotFoundPage what="영화" />;
  if (state.status === 'loading') {
    return (
      <div className="container">
        <div className="row g-4">
          <div className="col-5 col-md-3"><div className="skeleton" style={{ aspectRatio: '2 / 3' }} /></div>
          <div className="col"><BlockSkeleton height={40} /><div className="mt-3"><BlockSkeleton height={200} /></div></div>
        </div>
      </div>
    );
  }
  if (state.status === 'error') {
    if (state.error instanceof ApiError && state.error.status === 404) return <NotFoundPage what="영화" />;
    return <div className="container"><ErrorState error={state.error} onRetry={reload} /></div>;
  }

  const m = state.data;
  const backdrop = tmdbImage(m.backdropPath, 'w1280');
  const loginPath = '/login?next=' + encodeURIComponent(location.pathname);

  return (
    <>
      <div className="detail-hero">
        {backdrop && <div className="detail-backdrop" style={{ backgroundImage: 'url(' + backdrop + ')' }} />}
        <div className="container">
          <div className="row g-3 g-md-4">
            <div className="col-4 col-md-3 col-lg-2"><Poster path={m.posterPath} title={m.title} size="w500" eager /></div>
            <div className="col-8 col-md-9 col-lg-10">
              <h1 className="h3 fw-bold mb-1" data-testid="title">{m.title}</h1>
              {m.originalTitle && m.originalTitle !== m.title && <div className="text-body-secondary small mb-2">{m.originalTitle}</div>}
              <div className="small mb-2 d-flex flex-wrap gap-2 align-items-center">
                <span data-testid="release">{m.releaseDate ?? '개봉일 미상'}</span>
                {m.runtime ? <span>· {m.runtime}분</span> : null}
              </div>
              <div className="chip-row mb-3" data-testid="genres">
                {m.genres.map((g) => <Link key={g.id} className="chip" to={'/explore?genre=' + g.id}>{g.name}</Link>)}
              </div>
              <div className="small mb-1" data-testid="directors">
                <span className="text-body-secondary">감독 </span>
                {m.directors.length ? m.directors.map((d, i) => (
                  <span key={d.id}>{i > 0 && ', '}<Link to={'/explore?person=' + encodeURIComponent(d.name)}>{d.name}</Link></span>
                )) : '정보 없음'}
              </div>
              <div className="small" data-testid="cast">
                <span className="text-body-secondary">출연 </span>
                {m.cast.length ? m.cast.map((c, i) => (
                  <span key={c.id}>{i > 0 && ', '}<Link to={'/explore?person=' + encodeURIComponent(c.name)}>{c.name}</Link></span>
                )) : '정보 없음'}
              </div>
              {m.overview && <p className="mt-3 mb-0 d-none d-md-block text-body-secondary" style={{ maxWidth: '52rem' }}>{m.overview}</p>}
            </div>
          </div>
          {m.overview && <p className="mt-3 mb-0 d-md-none small text-body-secondary">{m.overview}</p>}
        </div>
      </div>

      <div className="container">
        <div className="row g-3 mb-3">
          <div className="col-md-4"><AverageCard movie={m} /></div>
          <div className="col-md-4"><PredictionCard movie={m} loginPath={loginPath} /></div>
          <div className="col-md-4"><ExternalCard state={external.state} /></div>
        </div>
        <div className="row g-3">
          <div className="col-md-6">
            <MyTierPanel movie={m} onChange={(next) => setData(() => next)} />
            <div className="mt-3"><ProvidersPanel state={external.state} /></div>
          </div>
          <div className="col-md-6">
            <div className="panel h-100">
              <div className="panel-title">티어 분포 · {m.stats.tierCount}명</div>
              <Distribution distribution={m.stats.distribution} />
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
