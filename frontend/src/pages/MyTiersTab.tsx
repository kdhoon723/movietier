//20241476-김도훈-(2026-12-05)
// 내 티어 > 티어표(FR-13, 14, 46): S~D 행 끌어 옮기기·눌러서 바꾸기, 장르·연도 필터, 링크 복사, 이미지로 저장,
// 아래 "더 매기기"에서 아직 안 매긴 영화를 바로 매긴다(온보딩과 같은 목록)
import { DndContext, DragOverlay, type DragEndEvent, type DragStartEvent } from '@dnd-kit/core';
import { useEffect, useRef, useState } from 'react';
import { api, ApiError, type BoardFilter } from '../api/client';
import { TIERS, type MovieSummary, type TierBoard, type TierLetter } from '../api/types';
import { useAuth } from '../components/AuthContext';
import { BoardFilters, ExportFooter, ShareButtons } from '../components/BoardTools';
import { BlockSkeleton, EmptyState, ErrorState } from '../components/StateViews';
import { DragPreview, DraggablePoster, DropRow, TierPicker, tierCollision, useTierSensors } from '../components/TierDnd';
import { useToast } from '../components/Toast';
import UnratedPool from '../components/UnratedPool';
import { useAsync } from '../hooks/useAsync';
import { useUnrated } from '../hooks/useUnrated';

function onBoard(board: TierBoard, id: number): boolean {
  return TIERS.some((t) => board.tiers[t].some((m) => m.id === id));
}

function move(board: TierBoard, movie: MovieSummary, to: TierLetter | null): TierBoard {
  const was = onBoard(board, movie.id);
  const tiers = { ...board.tiers };
  for (const t of TIERS) tiers[t] = tiers[t].filter((m) => m.id !== movie.id);
  if (to) tiers[to] = [{ ...movie, myTier: to }, ...tiers[to]];
  return { ...board, tiers, count: board.count + (to ? 1 : 0) - (was ? 1 : 0) };
}

export default function MyTiersTab() {
  const { user, setTierCount } = useAuth();
  const toast = useToast();
  const sensors = useTierSensors();
  const unrated = useUnrated();
  const exportRef = useRef<HTMLDivElement>(null);
  const [filter, setFilter] = useState<BoardFilter>({});
  const [dragging, setDragging] = useState<MovieSummary | null>(null);
  const [picking, setPicking] = useState<MovieSummary | null>(null);
  const [moreOpen, setMoreOpen] = useState(false);
  const { state, reload, setData } = useAsync(() => api.myTiers(filter), [filter.genre, filter.yearFrom, filter.yearTo]);
  const filtered = Boolean(filter.genre || filter.yearFrom || filter.yearTo);
  const empty = state.status === 'success' && state.data.count === 0 && !filtered;
  const showPool = moreOpen || empty;

  const { status: unratedStatus, load: loadUnrated } = unrated;
  useEffect(() => {
    if (showPool && unratedStatus === 'idle') void loadUnrated();
  }, [showPool, unratedStatus, loadUnrated]);

  if (!user) return null;

  const change = (movie: MovieSummary, to: TierLetter | null) => {
    if (movie.myTier === to) return;
    const fromPool = unrated.has(movie.id);
    if (fromPool) unrated.take(movie.id);
    setData((b) => move(b, movie, to));
    const request = to ? api.setTier(movie.id, to) : api.removeTier(movie.id);
    request.then((r) => {
      setTierCount(r.myTierCount);
      // 필터를 건 상태에서 새로 매긴 영화는 조건에 안 맞을 수 있으므로 서버 결과로 다시 그린다
      if (fromPool && filtered) reload();
    }, (err: unknown) => {
      toast(err instanceof ApiError ? err.message : '저장하지 못했어요', { error: true });
      reload();
    });
  };

  /** 티어표의 영화를 후보 줄이나 "안 봤어요" 줄로 옮기면 티어를 지운다 */
  const toUnrated = (movie: MovieSummary, where: 'pool' | 'skip') => {
    if (movie.myTier) change(movie, null);
    unrated.put(movie, where);
  };

  const onDragStart = (e: DragStartEvent) => setDragging((e.active.data.current?.movie as MovieSummary | undefined) ?? null);
  const onDragEnd = (e: DragEndEvent) => {
    setDragging(null);
    const movie = e.active.data.current?.movie as MovieSummary | undefined;
    const target = e.over?.id;
    if (!movie || typeof target !== 'string') return;
    if (target.startsWith('tier-')) change(movie, target.slice(5) as TierLetter);
    else if (target === 'pool' || target === 'skip') toUnrated(movie, target);
  };

  const pickingFromPool = picking ? unrated.has(picking.id) : false;

  return (
    <>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div className="small text-body-secondary">포스터를 다른 줄로 끌거나 눌러서 티어를 바꿔요</div>
        <ShareButtons username={user.username} target={exportRef} />
      </div>
      <div className="panel mb-3"><BoardFilters filter={filter} onChange={setFilter} /></div>

      <DndContext sensors={sensors} collisionDetection={tierCollision} onDragStart={onDragStart} onDragEnd={onDragEnd} onDragCancel={() => setDragging(null)}>
        {state.status === 'loading' && <BlockSkeleton height={520} />}
        {state.status === 'error' && <ErrorState error={state.error} onRetry={reload} />}
        {state.status === 'success' && (empty
          ? <div className="mb-3"><EmptyState title="아직 매긴 영화가 없어요" action={{ to: '/onboarding', label: '처음 10편 매기기' }}>아래 목록에서 본 영화를 바로 매겨도 돼요.</EmptyState></div>
          : (
            <>
              <div className="small text-body-secondary mb-2" data-testid="board-count">
                {filtered ? '조건에 맞는 영화 ' : '전체 '}{state.data.count}편
              </div>
              {state.data.count === 0 && <div className="mb-3"><EmptyState title="조건에 맞는 영화가 없어요" action={{ onClick: () => setFilter({}), label: '필터 지우기' }} /></div>}
              <div ref={exportRef} className="p-2 rounded-3" style={{ background: 'var(--mt-bg)' }} data-testid="export-area">
                {TIERS.map((t) => (
                  <DropRow key={t} id={'tier-' + t} label={t} labelClass={'tier-bg-' + t} emptyText="없음">
                    {state.data.tiers[t].map((m) => <DraggablePoster key={m.id} movie={m} onOpen={setPicking} />)}
                  </DropRow>
                ))}
                <ExportFooter username={user.username} displayName={user.displayName} />
              </div>
            </>
          ))}

        <div className="mt-3">
          {!empty && (
            <button type="button" className="btn btn-secondary w-100 more-toggle" aria-expanded={showPool}
                    aria-controls="more-tiers" onClick={() => setMoreOpen((v) => !v)} data-testid="more-toggle">
              {showPool ? '더 매기기 접기' : '더 매기기 · 아직 안 매긴 영화 보기'}
            </button>
          )}
          {showPool && <div id="more-tiers" className="mt-2"><UnratedPool unrated={unrated} onOpen={setPicking} /></div>}
        </div>
        <DragOverlay>{dragging ? <DragPreview movie={dragging} /> : null}</DragOverlay>
      </DndContext>

      {picking && (
        <TierPicker movie={picking} current={picking.myTier} showDetail
                    onPick={(t) => { change(picking, t); setPicking(null); }}
                    onRemove={() => { change(picking, null); setPicking(null); }}
                    onSkip={pickingFromPool ? () => { unrated.put(picking, 'skip'); setPicking(null); } : undefined}
                    onClose={() => setPicking(null)} />
      )}
    </>
  );
}
