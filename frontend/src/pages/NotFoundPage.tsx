//20241476-김도훈-(2026-12-05)
import { EmptyState } from '../components/StateViews';

export default function NotFoundPage({ what = '페이지' }: { what?: string }) {
  return (
    <div className="container">
      <EmptyState title={what + '를 찾을 수 없어요'} action={{ to: '/explore', label: '영화 탐색으로' }}>
        주소가 바뀌었거나 없는 {what}예요.
      </EmptyState>
    </div>
  );
}
