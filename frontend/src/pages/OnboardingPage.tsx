//20241476-김도훈-(2026-12-05)
// 온보딩 티어 보드(FR-12): 인기 영화 30편을 S~D 칸에 끌어 놓거나 눌러서 매긴다
import { DndContext, DragOverlay, type DragEndEvent, type DragStartEvent } from '@dnd-kit/core';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { api, ApiError } from '../api/client';
import { TIERS, type MovieSummary, type TierLetter } from '../api/types';
import { useAuth } from '../components/AuthContext';
import { BlockSkeleton, EmptyState, ErrorState } from '../components/StateViews';
import {
  DragPreview, DraggablePoster, DropArea, DropRow, TierPicker, tierCollision, useTierSensors,
} from '../components/TierDnd';
import { useToast } from '../components/Toast';

type Placed = Record<TierLetter, MovieSummary[]>;
const EMPTY: Placed = { S: [], A: [], B: [], C: [], D: [] };

function withoutMovie(placed: Placed, id: number): Placed {
  const next = { ...EMPTY };
  for (const t of TIERS) next[t] = placed[t].filter((m) => m.id !== id);
  return next;
}

function tierOf(placed: Placed, id: number): TierLetter | null {
  return TIERS.find((t) => placed[t].some((m) => m.id === id)) ?? null;
}

export default function OnboardingPage() {
  const { setTierCount } = useAuth();
  const toast = useToast();
  const sensors = useTierSensors();
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const [error, setError] = useState<Error | null>(null);
  const [pool, setPool] = useState<MovieSummary[]>([]);
  const [placed, setPlaced] = useState<Placed>(EMPTY);
  const [skipped, setSkipped] = useState<MovieSummary[]>([]);
  const [count, setCount] = useState(0);
  const [goal, setGoal] = useState(10);
  const [loadingMore, setLoadingMore] = useState(false);
  const [dragging, setDragging] = useState<MovieSummary | null>(null);
  const [picking, setPicking] = useState<MovieSummary | null>(null);

  const load = useCallback(() => {
    setStatus('loading');
    Promise.all([api.onboarding([]), api.myTiers({})]).then(([onboarding, board]) => {
      setPool(onboarding.items);
      setCount(onboarding.myTierCount);
      setGoal(onboarding.goal);
      setPlaced(board.tiers);
      setStatus('ready');
    }, (err: unknown) => {
      setError(err instanceof Error ? err : new Error(String(err)));
      setStatus('error');
    });
  }, []);

  useEffect(load, [load]);

  const applyCount = (n: number) => {
    setCount(n);
    setTierCount(n);
  };

  const fail = (err: unknown) => {
    toast(err instanceof ApiError ? err.message : '저장하지 못했어요. 다시 시도해 주세요', { error: true });
    load();
  };

  /** 티어 칸에 놓기: 화면을 먼저 바꾸고 서버에 저장한다 */
  const place = (movie: MovieSummary, tier: TierLetter) => {
    if (tierOf(placed, movie.id) === tier) return;
    setPool((p) => p.filter((m) => m.id !== movie.id));
    setSkipped((s) => s.filter((m) => m.id !== movie.id));
    setPlaced((p) => {
      const next = withoutMovie(p, movie.id);
      next[tier] = [{ ...movie, myTier: tier }, ...next[tier]];
      return next;
    });
    api.setTier(movie.id, tier).then((r) => applyCount(r.myTierCount), fail);
  };

  /** 매긴 티어를 지우고 다른 칸으로 옮긴다 */
  const unplace = (movie: MovieSummary, to: 'pool' | 'skip') => {
    const wasRated = tierOf(placed, movie.id) !== null;
    setPlaced((p) => withoutMovie(p, movie.id));
    setPool((p) => p.filter((m) => m.id !== movie.id));
    setSkipped((s) => s.filter((m) => m.id !== movie.id));
    if (to === 'pool') setPool((p) => [{ ...movie, myTier: null }, ...p]);
    else setSkipped((s) => [{ ...movie, myTier: null }, ...s]);
    if (wasRated) api.removeTier(movie.id).then((r) => applyCount(r.myTierCount), fail);
  };

  const onDragStart = (e: DragStartEvent) => {
    setDragging((e.active.data.current?.movie as MovieSummary | undefined) ?? null);
  };

  const onDragEnd = (e: DragEndEvent) => {
    setDragging(null);
    const movie = e.active.data.current?.movie as MovieSummary | undefined;
    const target = e.over?.id;
    if (!movie || typeof target !== 'string') return;
    if (target.startsWith('tier-')) place(movie, target.slice(5) as TierLetter);
    else if (target === 'skip' || target === 'pool') unplace(movie, target);
  };

  /** 다른 영화 더 보기: 이번 화면에서 "안 봤어요"로 넘긴 영화와 지금 보이는 영화는 빼고 받는다 */
  const more = async () => {
    setLoadingMore(true);
    try {
      const exclude = [...skipped, ...pool].map((m) => m.id);
      const r = await api.onboarding(exclude);
      setPool(r.items);
      applyCount(r.myTierCount);
    } catch (err) {
      toast(err instanceof ApiError ? err.message : '영화를 더 불러오지 못했어요', { error: true });
    } finally {
      setLoadingMore(false);
    }
  };

  if (status === 'loading') {
    return <div className="container"><BlockSkeleton height={120} /><div className="mt-3"><BlockSkeleton height={420} /></div></div>;
  }
  if (status === 'error' && error) {
    return <div className="container"><ErrorState error={error} onRetry={load} /></div>;
  }

  const done = count >= goal;
  const current = picking ? tierOf(placed, picking.id) : null;

  return (
    <div className="container">
      <div className="panel mb-3 d-flex flex-column flex-md-row align-items-md-center gap-3">
        <div className="flex-grow-1">
          <h1 className="h5 mb-1">본 영화에 티어를 매겨 주세요</h1>
          <div className="small text-body-secondary mb-2">
            포스터를 끌어 S~D 칸에 놓거나, 눌러서 티어를 고르세요. 안 본 영화는 "안 봤어요"로 넘기면 돼요.
          </div>
          <div className="d-flex align-items-center gap-2">
            <div className="progress flex-grow-1" style={{ height: 10 }} role="progressbar"
                 aria-valuenow={Math.min(count, goal)} aria-valuemin={0} aria-valuemax={goal}>
              <div className="progress-bar" style={{ width: Math.min(100, (count / goal) * 100) + '%' }} />
            </div>
            <span className="fw-bold small" data-testid="progress">{Math.min(count, goal)}/{goal}</span>
          </div>
        </div>
        {done
          ? <Link to="/recommend" className="btn btn-primary">추천 보러 가기</Link>
          : <button type="button" className="btn btn-primary" disabled>추천 보러 가기 ({goal - count}편 더)</button>}
      </div>

      <DndContext sensors={sensors} collisionDetection={tierCollision} onDragStart={onDragStart} onDragEnd={onDragEnd} onDragCancel={() => setDragging(null)}>
        <div className="onboarding-layout">
        <div className="onboarding-rows">
          {TIERS.map((t) => (
            <DropRow key={t} id={'tier-' + t} label={t} labelClass={'tier-bg-' + t} emptyText="여기에 놓기">
              {placed[t].map((m) => <DraggablePoster key={m.id} movie={m} onOpen={setPicking} />)}
            </DropRow>
          ))}
          <DropRow id="skip" label={<span style={{ fontSize: '.8rem', color: 'var(--mt-muted)' }}>안 봤어요</span>}
                   labelClass="bg-body-secondary" emptyText="안 본 영화를 여기에 두면 저장하지 않고 넘겨요">
            {skipped.map((m) => <DraggablePoster key={m.id} movie={m} onOpen={setPicking} />)}
          </DropRow>
        </div>

        <DropArea id="pool" className="panel onboarding-pool">
          <div className="section-title mb-2">
            <span>아직 안 매긴 영화 <span className="text-body-secondary small">{pool.length}편</span></span>
            <button type="button" className="btn btn-sm btn-secondary" onClick={more} disabled={loadingMore}>
              {loadingMore ? '불러오는 중…' : '다른 영화 더 보기'}
            </button>
          </div>
          {pool.length === 0
            ? <EmptyState title="이 묶음을 다 봤어요" action={{ onClick: more, label: '다른 영화 더 보기' }}>
                매긴 영화는 위 칸에 남아 있어요.
              </EmptyState>
            : <div className="pool-strip" data-testid="pool">
                {pool.map((m) => <DraggablePoster key={m.id} movie={m} onOpen={setPicking} />)}
              </div>}
        </DropArea>
        </div>

        <DragOverlay>{dragging ? <DragPreview movie={dragging} /> : null}</DragOverlay>
      </DndContext>

      {picking && (
        <TierPicker movie={picking} current={current}
                    onPick={(t) => { place(picking, t); setPicking(null); }}
                    onRemove={() => { unplace(picking, 'pool'); setPicking(null); }}
                    onSkip={() => { unplace(picking, 'skip'); setPicking(null); }}
                    onClose={() => setPicking(null)} />
      )}
    </div>
  );
}
