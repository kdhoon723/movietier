//20241476-김도훈-(2026-12-05)
import { TIERS, type TierLetter } from '../api/types';

/** S~D 분포 막대 */
export default function Distribution({ distribution }: { distribution: Record<TierLetter, number> }) {
  const max = Math.max(1, ...TIERS.map((t) => distribution[t] ?? 0));
  return (
    <div data-testid="distribution">
      {TIERS.map((t) => (
        <div className="dist-row" key={t}>
          <span className={'fw-bold tier-text-' + t}>{t}</span>
          <div className="dist-track"><div className={'dist-fill tier-bg-' + t} style={{ width: ((distribution[t] ?? 0) / max) * 100 + '%' }} /></div>
          <span className="dist-count" data-tier={t}>{distribution[t] ?? 0}</span>
        </div>
      ))}
    </div>
  );
}
