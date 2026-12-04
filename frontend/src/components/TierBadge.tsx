//20241476-김도훈-(2026-12-05)
import type { TierLetter } from '../api/types';

interface Props {
  tier: TierLetter | null;
  size?: 'sm' | 'lg';
  title?: string;
}

/** 티어 색 배지. 티어가 없으면 회색 "-" */
export default function TierBadge({ tier, size, title }: Props) {
  const cls = ['tier-badge', size ?? '', tier ? 'tier-bg-' + tier : 'empty'].join(' ');
  return <span className={cls} title={title}>{tier ?? '-'}</span>;
}
