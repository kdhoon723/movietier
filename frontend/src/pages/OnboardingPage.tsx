//20241476-김도훈-(2026-12-05)
// 온보딩 티어 보드(FR-12): 처음 10편을 S~D 칸에 끌어 놓거나 눌러서 매긴다
import { DndContext, DragOverlay, type DragEndEvent, type DragStartEvent } from '@dnd-kit/core';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { api, ApiError } from '../api/client';
import { TIERS, type MovieSummary, type TierLetter } from '../api/types';
import { useAuth } from '../components/AuthContext';
import { BlockSkeleton, ErrorState } from '../components/StateViews';
import { DragPreview, DraggablePoster, DropRow, TierPicker, tierCollision, useTierSensors } from '../components/TierDnd';
import { useToast } from '../components/Toast';
import UnratedPool from '../components/UnratedPool';
import { useUnrated } from '../hooks/useUnrated';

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
  const unrated = useUnrated();
  const loadUnrated = unrated.load;
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const [error, setError] = useState<Error | null>(null);
  const [placed, setPlaced] = useState<Placed>(EMPTY);
  const [count, setCount] = useState(0);
  const [goal, setGoal] = useState(10);
  const [dragging, setDragging] = useState<MovieSummary | null>(null);
  const [picking, setPicking] = useState<MovieSummary | null>(null);

  const load = useCallback(() => {
    setStatus('loading');
    Promise.all([loadUnrated(), api.myTiers({})]).then(([onboarding, board]) => {
      if (onboarding) {
        setCount(onboarding.myTierCount);
        setGoal(onboarding.goal);
      }
      setPlaced(board.tiers);
      setStatus('ready');
    }, (err: unknown) => {
      setError(err instanceof Error ? err : new Error(String(err)));
      setStatus('error');
    });
  }, [loadUnrated]);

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
    unrated.take(movie.id);
    setPlaced((p) => {
      const next = withoutMovie(p, movie.id);
      next[tier] = [{ ...movie, myTier: tier }, ...next[tier]];
      return next;
    });
    api.setTier(movie.id, tier).then((r) => applyCount(r.myTierCount), fail);
  };

  /** 매긴 티어를 지우고 후보 줄이나 "안 봤어요" 줄로 옮긴다 */
  const unplace = (movie: MovieSummary, to: 'pool' | 'skip') => {
    const wasRated = tierOf(placed, movie.id) !== null;
    setPlaced((p) => withoutMovie(p, movie.id));
    unrated.put(movie, to);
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
            10편을 넘긴 뒤에도 내 티어 화면에서 계속 매길 수 있어요.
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
          </div>
          <UnratedPool unrated={unrated} onOpen={setPicking} className="onboarding-pool" />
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
