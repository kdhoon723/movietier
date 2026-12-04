//20241476-김도훈-(2026-12-05)
// 영화 탐색(FR-20~23): 제목·인물 검색, 장르·연대·언어 필터, 정렬, 페이지, DB에 없으면 TMDB에서 더 찾기
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router';
import { api, type MovieQuery } from '../api/client';
import MovieCard from '../components/MovieCard';
import Pagination from '../components/Pagination';
import Poster from '../components/Poster';
import { EmptyState, ErrorState, PosterGridSkeleton } from '../components/StateViews';
import { useAsync } from '../hooks/useAsync';

const SORTS = [
  { value: 'popularity', label: '인기순' },
  { value: 'avgTier', label: '우리 평균 티어순' },
  { value: 'tierCount', label: '평가 많은 순' },
  { value: 'release', label: '최신 개봉순' },
  { value: 'releaseAsc', label: '오래된 순' },
];

const DECADES = [
  { value: '', label: '전체 연대' },
  ...[2020, 2010, 2000, 1990, 1980, 1970, 1960].map((d) => ({ value: String(d), label: d + '년대' })),
  { value: 'old', label: '1960년 이전' },
];

function TmdbMore({ q, mode }: { q: string; mode: 'title' | 'person' }) {
  const [open, setOpen] = useState(false);
  useEffect(() => setOpen(false), [q, mode]);
  const { state, reload } = useAsync(
    () => (open ? api.searchTmdb(q, mode === 'person' ? 'person' : 'movie') : Promise.resolve(null)), [open, q, mode]);

  if (!open) {
    return (
      <div className="panel d-flex flex-column flex-sm-row align-items-sm-center gap-2 mt-4">
        <div className="flex-grow-1">
          <div className="fw-bold">찾는 영화가 없나요?</div>
          <div className="small text-body-secondary">TMDB 전체에서 "{q}"{mode === 'person' ? ' 인물의 영화' : ''}를 찾아볼게요. 열어 보면 우리 목록에 추가돼요.</div>
        </div>
        <button type="button" className="btn btn-outline-light" onClick={() => setOpen(true)}>TMDB에서 더 찾기</button>
      </div>
    );
  }
  return (
    <section className="mt-4">
      <h2 className="section-title">TMDB 검색 결과</h2>
      {state.status === 'loading' && <PosterGridSkeleton count={6} />}
      {state.status === 'error' && <ErrorState error={state.error} onRetry={reload} />}
      {state.status === 'success' && state.data && (state.data.items.length === 0
        ? <EmptyState title="TMDB에도 더 찾을 영화가 없어요">
            {state.data.inDbCount > 0 ? '검색된 영화 ' + state.data.inDbCount + '편은 이미 위 목록에 있어요.' : '검색어를 바꿔 보세요.'}
          </EmptyState>
        : <>
            {state.data.person && <p className="text-body-secondary small">인물: <strong className="text-body">{state.data.person}</strong></p>}
            <div className="poster-grid" data-testid="tmdb-results">
              {state.data.items.map((m) => (
                <Link key={m.id} to={'/movies/' + m.id} className="movie-card">
                  <Poster path={m.posterPath} title={m.title} corner={<span className="badge text-bg-dark">TMDB</span>} />
                  <div className="movie-card-title">{m.title}</div>
                  <div className="movie-card-meta">{m.year ?? '연도 미상'}</div>
                </Link>
              ))}
            </div>
          </>)}
    </section>
  );
}

export default function ExplorePage() {
  const [params, setParams] = useSearchParams();
  const mode: 'title' | 'person' = params.get('person') ? 'person' : 'title';
  const keyword = params.get('q') ?? params.get('person') ?? '';
  const query: MovieQuery = {
    q: params.get('q') ?? undefined,
    person: params.get('person') ?? undefined,
    genre: params.get('genre') ?? undefined,
    decade: params.get('decade') ?? undefined,
    lang: params.get('lang') ?? undefined,
    sort: params.get('sort') ?? 'popularity',
    page: Number(params.get('page') ?? '1') || 1,
  };
  const key = params.toString();
  const [input, setInput] = useState(keyword);
  const [inputMode, setInputMode] = useState(mode);
  useEffect(() => { setInput(keyword); setInputMode(mode); }, [keyword, mode]);

  const genres = useAsync(() => api.genres(), []);
  const languages = useAsync(() => api.languages(), []);
  const { state, reload } = useAsync(() => api.movies(query), [key]);
  useEffect(() => window.scrollTo(0, 0), [query.page]);

  /** 조건 하나를 바꾸면 1쪽으로 돌아간다 */
  const update = (changes: Record<string, string | null>) => {
    const next = new URLSearchParams(params);
    for (const [k, v] of Object.entries(changes)) {
      if (v) next.set(k, v); else next.delete(k);
    }
    if (!('page' in changes)) next.delete('page');
    setParams(next);
  };

  const onSearch = (e: FormEvent) => {
    e.preventDefault();
    const text = input.trim();
    update({ q: inputMode === 'title' ? text : null, person: inputMode === 'person' ? text : null });
  };

  const filtered = Boolean(query.q || query.person || query.genre || query.decade || query.lang);

  return (
    <div className="container">
      <h1 className="h4 mb-3">영화 탐색</h1>
      <div className="panel mb-4">
        <form className="d-flex flex-wrap gap-2 mb-3" onSubmit={onSearch} role="search">
          <div className="btn-group flex-shrink-0" role="group" aria-label="검색 대상">
            <button type="button" className={'btn ' + (inputMode === 'title' ? 'btn-primary' : 'btn-secondary')}
                    onClick={() => setInputMode('title')}>제목</button>
            <button type="button" className={'btn ' + (inputMode === 'person' ? 'btn-primary' : 'btn-secondary')}
                    onClick={() => setInputMode('person')}>인물</button>
          </div>
          <input className="form-control" type="search" value={input} onChange={(e) => setInput(e.target.value)}
                 placeholder={inputMode === 'title' ? '영화 제목 (예: 기생충)' : '감독·배우 이름 (예: 봉준호)'}
                 aria-label="검색어" maxLength={50} style={{ flex: '1 1 12rem', minWidth: 0, width: 'auto' }} />
          <button type="submit" className="btn btn-primary flex-shrink-0">검색</button>
        </form>
        <div className="row g-2">
          <div className="col-6 col-md-3">
            <select className="form-select" aria-label="장르" value={query.genre ?? ''} onChange={(e) => update({ genre: e.target.value })}>
              <option value="">전체 장르</option>
              {genres.state.status === 'success' && genres.state.data.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
            </select>
          </div>
          <div className="col-6 col-md-3">
            <select className="form-select" aria-label="연대" value={query.decade ?? ''} onChange={(e) => update({ decade: e.target.value })}>
              {DECADES.map((d) => <option key={d.value} value={d.value}>{d.label}</option>)}
            </select>
          </div>
          <div className="col-6 col-md-3">
            <select className="form-select" aria-label="언어" value={query.lang ?? ''} onChange={(e) => update({ lang: e.target.value })}>
              <option value="">전체 언어</option>
              {languages.state.status === 'success' && languages.state.data.slice(0, 20).map((l) =>
                <option key={l.code} value={l.code}>{l.name} ({l.count})</option>)}
            </select>
          </div>
          <div className="col-6 col-md-3">
            <select className="form-select" aria-label="정렬" value={query.sort} onChange={(e) => update({ sort: e.target.value })}>
              {SORTS.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
            </select>
          </div>
        </div>
      </div>

      {state.status === 'loading' && <PosterGridSkeleton count={12} />}
      {state.status === 'error' && <ErrorState error={state.error} onRetry={reload} />}
      {state.status === 'success' && (
        <>
          <div className="d-flex align-items-center justify-content-between mb-3">
            <div className="small text-body-secondary" data-testid="total">
              {query.person ? '인물 "' + query.person + '" · ' : query.q ? '"' + query.q + '" · ' : ''}총 <strong className="text-body">{state.data.total.toLocaleString()}</strong>편
            </div>
            {filtered && <button type="button" className="btn btn-sm btn-link" onClick={() => setParams(new URLSearchParams())}>조건 초기화</button>}
          </div>
          {state.data.items.length === 0
            ? <EmptyState title="조건에 맞는 영화가 없어요"
                          action={filtered ? { onClick: () => setParams(new URLSearchParams()), label: '조건 초기화' } : undefined}>
                필터를 줄이거나 다른 검색어를 넣어 보세요.
              </EmptyState>
            : <div className="poster-grid" data-testid="results">{state.data.items.map((m) => <MovieCard key={m.id} movie={m} />)}</div>}
          <Pagination page={state.data.page} total={state.data.total} size={state.data.size}
                      onChange={(p) => update({ page: String(p) })} />
        </>
      )}
      {keyword && <TmdbMore q={keyword} mode={mode} />}
    </div>
  );
}
