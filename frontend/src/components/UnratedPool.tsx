//20241476-김도훈-(2026-12-05)
// 아직 안 매긴 영화 줄과 "안 봤어요" 줄(온보딩·내 티어표 공통). 끌어 놓거나 눌러서 티어를 고른다
import type { MovieSummary } from '../api/types';
import type { Unrated } from '../hooks/useUnrated';
import { BlockSkeleton, EmptyState, ErrorState } from './StateViews';
import { DraggablePoster, DropArea, DropRow } from './TierDnd';

interface Props {
  unrated: Unrated;
  onOpen: (movie: MovieSummary) => void;
  className?: string;
}

export default function UnratedPool({ unrated, onOpen, className }: Props) {
  const { status, error, pool, skipped, loadingMore, load, more } = unrated;
  if (status === 'idle' || status === 'loading') return <div className={className}><BlockSkeleton height={160} /></div>;
  if (status === 'error' && error) return <div className={className}><ErrorState error={error} onRetry={() => void load()} /></div>;

  return (
    <div className={'unrated ' + (className ?? '')}>
      <DropArea id="pool" className="panel unrated-pool">
        <div className="section-title mb-2">
          <span>아직 안 매긴 영화 <span className="text-body-secondary small">{pool.length}편</span></span>
          <button type="button" className="btn btn-sm btn-secondary" onClick={() => void more()} disabled={loadingMore}>
            {loadingMore ? '불러오는 중…' : '다른 영화 더 보기'}
          </button>
        </div>
        {pool.length === 0
          ? <EmptyState title="이 묶음을 다 봤어요" action={{ onClick: () => void more(), label: '다른 영화 더 보기' }}>
              매긴 영화는 티어 칸에 남아 있어요.
            </EmptyState>
          : <div className="pool-strip" data-testid="pool">
              {pool.map((m) => <DraggablePoster key={m.id} movie={m} onOpen={onOpen} />)}
            </div>}
      </DropArea>
      <DropRow id="skip" label={<span className="skip-label">안 봤어요</span>}
               labelClass="bg-body-secondary" emptyText="안 본 영화를 여기에 두면 저장하지 않고 넘겨요">
        {skipped.map((m) => <DraggablePoster key={m.id} movie={m} onOpen={onOpen} />)}
      </DropRow>
    </div>
  );
}
