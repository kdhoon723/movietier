//20241476-김도훈-(2026-12-05)
// 내 티어표(FR-13, 14, 46): S~D 행 끌어 옮기기·눌러서 바꾸기, 장르·연도 필터, 링크 복사, 이미지로 저장
import { DndContext, DragOverlay, type DragEndEvent, type DragStartEvent } from '@dnd-kit/core';
import { useRef, useState } from 'react';
import { api, ApiError, type BoardFilter } from '../api/client';
import { TIERS, type MovieSummary, type TierBoard, type TierLetter } from '../api/types';
import { useAuth } from '../components/AuthContext';
import { BoardFilters, ExportFooter, ShareButtons } from '../components/BoardTools';
import { BlockSkeleton, EmptyState, ErrorState } from '../components/StateViews';
import { DragPreview, DraggablePoster, DropRow, TierPicker, tierCollision, useTierSensors } from '../components/TierDnd';
import { useToast } from '../components/Toast';
import { useAsync } from '../hooks/useAsync';

function move(board: TierBoard, movie: MovieSummary, to: TierLetter | null): TierBoard {
  const tiers = { ...board.tiers };
  for (const t of TIERS) tiers[t] = tiers[t].filter((m) => m.id !== movie.id);
  if (to) tiers[to] = [{ ...movie, myTier: to }, ...tiers[to]];
  return { ...board, tiers, count: to ? board.count : board.count - 1 };
}

export default function MyTiersPage() {
  const { user, setTierCount } = useAuth();
  const toast = useToast();
  const sensors = useTierSensors();
  const exportRef = useRef<HTMLDivElement>(null);
  const [filter, setFilter] = useState<BoardFilter>({});
  const [dragging, setDragging] = useState<MovieSummary | null>(null);
  const [picking, setPicking] = useState<MovieSummary | null>(null);
  const { state, reload, setData } = useAsync(() => api.myTiers(filter), [filter.genre, filter.yearFrom, filter.yearTo]);

  if (!user) return null;
  const filtered = Boolean(filter.genre || filter.yearFrom || filter.yearTo);

  const change = (movie: MovieSummary, to: TierLetter | null) => {
    if (movie.myTier === to) return;
    setData((b) => move(b, movie, to));
    const request = to ? api.setTier(movie.id, to) : api.removeTier(movie.id);
    request.then((r) => setTierCount(r.myTierCount), (err: unknown) => {
      toast(err instanceof ApiError ? err.message : '저장하지 못했어요', { error: true });
      reload();
    });
  };

  const onDragStart = (e: DragStartEvent) => setDragging((e.active.data.current?.movie as MovieSummary | undefined) ?? null);
  const onDragEnd = (e: DragEndEvent) => {
    setDragging(null);
    const movie = e.active.data.current?.movie as MovieSummary | undefined;
    const target = e.over?.id;
    if (movie && typeof target === 'string' && target.startsWith('tier-')) change(movie, target.slice(5) as TierLetter);
  };

  return (
    <div className="container">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h1 className="h4 mb-0">내 티어표</h1>
          <div className="small text-body-secondary">포스터를 다른 줄로 끌거나 눌러서 티어를 바꿔요</div>
        </div>
        <ShareButtons username={user.username} target={exportRef} />
      </div>
      <div className="panel mb-3"><BoardFilters filter={filter} onChange={setFilter} /></div>

      {state.status === 'loading' && <BlockSkeleton height={520} />}
      {state.status === 'error' && <ErrorState error={state.error} onRetry={reload} />}
      {state.status === 'success' && (state.data.count === 0 && !filtered
        ? <EmptyState title="아직 매긴 영화가 없어요" action={{ to: '/onboarding', label: '티어 매기러 가기' }}>본 영화부터 매겨 보세요.</EmptyState>
        : (
          <>
            <div className="small text-body-secondary mb-2" data-testid="board-count">
              {filtered ? '조건에 맞는 영화 ' : '전체 '}{state.data.count}편
            </div>
            {state.data.count === 0 && <div className="mb-3"><EmptyState title="조건에 맞는 영화가 없어요" action={{ onClick: () => setFilter({}), label: '필터 지우기' }} /></div>}
            <DndContext sensors={sensors} collisionDetection={tierCollision} onDragStart={onDragStart} onDragEnd={onDragEnd} onDragCancel={() => setDragging(null)}>
              <div ref={exportRef} className="p-2 rounded-3" style={{ background: 'var(--mt-bg)' }} data-testid="export-area">
                {TIERS.map((t) => (
                  <DropRow key={t} id={'tier-' + t} label={t} labelClass={'tier-bg-' + t} emptyText="없음">
                    {state.data.tiers[t].map((m) => <DraggablePoster key={m.id} movie={m} onOpen={setPicking} />)}
                  </DropRow>
                ))}
                <ExportFooter username={user.username} displayName={user.displayName} />
              </div>
              <DragOverlay>{dragging ? <DragPreview movie={dragging} /> : null}</DragOverlay>
            </DndContext>
          </>
        ))}

      {picking && (
        <TierPicker movie={picking} current={picking.myTier} showDetail
                    onPick={(t) => { change(picking, t); setPicking(null); }}
                    onRemove={() => { change(picking, null); setPicking(null); }}
                    onClose={() => setPicking(null)} />
      )}
    </div>
  );
}
