//20241476-김도훈-(2026-12-05)
// 내 티어(/me): 티어표와 취향 분석 두 탭. 탭은 주소의 ?tab=taste로 고른다(옛 주소 /me/tiers, /me/taste도 여기로 온다)
import { Link, useSearchParams } from 'react-router';
import MyTiersTab from './MyTiersTab';
import TasteTab from './TasteTab';

const TABS = [
  { key: 'tiers', label: '티어표', to: '/me' },
  { key: 'taste', label: '취향 분석', to: '/me?tab=taste' },
] as const;

export default function MePage() {
  const [params] = useSearchParams();
  const tab = params.get('tab') === 'taste' ? 'taste' : 'tiers';
  return (
    <div className="container">
      <h1 className="h4 mb-3">내 티어</h1>
      <nav className="me-tabs mb-3" aria-label="내 티어 화면">
        {TABS.map((t) => (
          <Link key={t.key} to={t.to} replace aria-current={tab === t.key ? 'page' : undefined}
                className={'me-tab' + (tab === t.key ? ' active' : '')}>{t.label}</Link>
        ))}
      </nav>
      {tab === 'tiers' ? <MyTiersTab /> : <TasteTab />}
    </div>
  );
}
