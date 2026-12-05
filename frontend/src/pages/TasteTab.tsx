//20241476-김도훈-(2026-12-05)
// 내 티어 > 취향 분석(FR-42): 티어 분포, 평균, 내 평균보다 후하게·박하게 주는 장르·감독·연대
import { api } from '../api/client';
import type { TasteRank } from '../api/types';
import Distribution from '../components/Distribution';
import { BlockSkeleton, ErrorState, LockedState } from '../components/StateViews';
import { useAsync } from '../hooks/useAsync';

function DeltaList({ title, items, kind, minNote }: { title: string; items: TasteRank['generous']; kind: 'generous' | 'harsh'; minNote: string }) {
  const max = Math.max(0.5, ...items.map((i) => Math.abs(i.delta)));
  const color = kind === 'generous' ? 'var(--mt-tier-C)' : 'var(--mt-tier-S)';
  return (
    <div>
      <div className="small fw-bold mb-2" style={{ color }}>{title}</div>
      {items.length === 0 ? <div className="small text-body-secondary">{minNote}</div> : items.map((i) => (
        <div key={i.name} className="mb-2" data-testid={kind + '-item'}>
          <div className="d-flex justify-content-between small"><span className="fw-semibold">{i.name}</span>
            <span className="text-body-secondary">{i.delta > 0 ? '+' : ''}{i.delta.toFixed(2)} · {i.count}편</span></div>
          <div className="dist-track" style={{ height: 6, background: 'var(--mt-surface-2)', borderRadius: 4 }}>
            <div style={{ width: (Math.abs(i.delta) / max) * 100 + '%', height: '100%', background: color, borderRadius: 4 }} />
          </div>
        </div>
      ))}
    </div>
  );
}

function RankPanel({ title, rank, min }: { title: string; rank: TasteRank | undefined; min: string }) {
  if (!rank) return null;
  return (
    <div className="panel h-100">
      <div className="panel-title">{title}</div>
      <div className="row g-3">
        <div className="col-6"><DeltaList title="후하게 줘요" items={rank.generous} kind="generous" minNote={'기준 이상 높은 항목이 없어요(' + min + ')'} /></div>
        <div className="col-6"><DeltaList title="박하게 줘요" items={rank.harsh} kind="harsh" minNote={'기준 이상 낮은 항목이 없어요(' + min + ')'} /></div>
      </div>
    </div>
  );
}

export default function TasteTab() {
  const { state, reload } = useAsync(() => api.taste(), []);
  if (state.status === 'loading') return <><BlockSkeleton height={200} /><div className="mt-3"><BlockSkeleton height={300} /></div></>;
  if (state.status === 'error') return <ErrorState error={state.error} onRetry={reload} />;
  const t = state.data;
  if (t.locked) return <LockedState what="취향 분석" count={t.tierCount} goal={t.goal} />;
  return (
    <>
      <p className="small text-body-secondary mb-3">숫자는 내 평균 점수(S=5 … D=1)보다 그 묶음에 몇 점 더 주거나 덜 주는지예요.</p>
      <div className="row g-3 mb-3">
        <div className="col-md-4">
          <div className="panel h-100">
            <div className="panel-title">요약</div>
            <div className="taste-summary">
              <div><div className="score-value" data-testid="taste-count">{t.tierCount}편</div><div className="score-sub">매긴 영화</div></div>
              <div><div className="score-value">{t.mean?.toFixed(1)}</div><div className="score-sub">내 평균 점수</div></div>
            </div>
          </div>
        </div>
        <div className="col-md-8">
          <div className="panel h-100"><div className="panel-title">내 티어 분포</div><Distribution distribution={t.distribution} /></div>
        </div>
      </div>
      <div className="row g-3">
        <div className="col-lg-6"><RankPanel title="장르" rank={t.genres} min="장르당 3편 이상" /></div>
        <div className="col-lg-6"><RankPanel title="감독" rank={t.directors} min="감독당 2편 이상" /></div>
        <div className="col-lg-6"><RankPanel title="연대" rank={t.decades} min="연대당 3편 이상" /></div>
      </div>
    </>
  );
}
