//20241476-김도훈-(2026-12-05)
// 불러오는 중·오류·빈 화면·잠김 상태
import type { ReactNode } from 'react';
import { Link } from 'react-router';

export function PosterGridSkeleton({ count = 12 }: { count?: number }) {
  return (
    <div className="poster-grid" aria-busy="true" aria-label="불러오는 중">
      {Array.from({ length: count }, (_, i) => (
        <div key={i}>
          <div className="skeleton" style={{ aspectRatio: '2 / 3' }} />
          <div className="skeleton skeleton-text" style={{ width: '80%' }} />
        </div>
      ))}
    </div>
  );
}

export function BlockSkeleton({ height = 160 }: { height?: number }) {
  return <div className="skeleton" style={{ height, borderRadius: 14 }} aria-busy="true" aria-label="불러오는 중" />;
}

export function ErrorState({ error, onRetry }: { error: Error; onRetry?: () => void }) {
  return (
    <div className="state-box" role="alert">
      <div className="state-icon">!</div>
      <div className="state-title">불러오지 못했어요</div>
      <div className="mb-3">{error.message}</div>
      {onRetry && <button type="button" className="btn btn-outline-light btn-sm" onClick={onRetry}>다시 시도</button>}
    </div>
  );
}

interface EmptyProps {
  title: string;
  children?: ReactNode;
  action?: { to: string; label: string } | { onClick: () => void; label: string };
}

export function EmptyState({ title, children, action }: EmptyProps) {
  return (
    <div className="state-box">
      <div className="state-title">{title}</div>
      {children && <div className="mb-3">{children}</div>}
      {action && ('to' in action
        ? <Link to={action.to} className="btn btn-primary btn-sm">{action.label}</Link>
        : <button type="button" className="btn btn-primary btn-sm" onClick={action.onClick}>{action.label}</button>)}
    </div>
  );
}

/** 티어 10편 전에 잠긴 기능: 몇 편 더 매기면 열리는지 알려준다 */
export function LockedState({ what, count, goal }: { what: string; count: number; goal: number }) {
  const left = Math.max(0, goal - count);
  return (
    <div className="state-box">
      <div className="state-icon">🔒</div>
      <div className="state-title">티어를 {left}편 더 매기면 {what}이 열려요</div>
      <div className="mb-3">지금 {count}편 / {goal}편. 본 영화를 매길수록 취향이 비슷한 사람을 더 잘 찾아요.</div>
      <div className="progress mx-auto mb-3" style={{ maxWidth: 260, height: 8 }}>
        <div className="progress-bar" style={{ width: Math.min(100, (count / goal) * 100) + '%' }} />
      </div>
      <Link to="/onboarding" className="btn btn-primary btn-sm">티어 매기러 가기</Link>
    </div>
  );
}
