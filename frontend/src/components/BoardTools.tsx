//20241476-김도훈-(2026-12-05)
// 티어표 공통: 장르·연도 필터, 링크 복사(FR-14), 이미지로 저장(FR-46), 읽기 전용 티어 행
import { toPng } from 'html-to-image';
import { useState, type RefObject } from 'react';
import { Link } from 'react-router';
import { api, type BoardFilter } from '../api/client';
import { TIERS, type MovieSummary, type TierLetter } from '../api/types';
import { useAsync } from '../hooks/useAsync';
import Poster from './Poster';
import { useToast } from './Toast';

export function BoardFilters({ filter, onChange }: { filter: BoardFilter; onChange: (f: BoardFilter) => void }) {
  const genres = useAsync(() => api.genres(), []);
  const years = Array.from({ length: new Date().getFullYear() - 1919 }, (_, i) => String(new Date().getFullYear() - i));
  return (
    <div className="row g-2">
      <div className="col-12 col-md-4">
        <select className="form-select" aria-label="장르" value={filter.genre ?? ''} onChange={(e) => onChange({ ...filter, genre: e.target.value || undefined })}>
          <option value="">전체 장르</option>
          {genres.state.status === 'success' && genres.state.data.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
        </select>
      </div>
      <div className="col-6 col-md-4">
        <select className="form-select" aria-label="시작 연도" value={filter.yearFrom ?? ''} onChange={(e) => onChange({ ...filter, yearFrom: e.target.value || undefined })}>
          <option value="">개봉 연도부터</option>
          {years.map((y) => <option key={y} value={y}>{y}년부터</option>)}
        </select>
      </div>
      <div className="col-6 col-md-4">
        <select className="form-select" aria-label="끝 연도" value={filter.yearTo ?? ''} onChange={(e) => onChange({ ...filter, yearTo: e.target.value || undefined })}>
          <option value="">개봉 연도까지</option>
          {years.map((y) => <option key={y} value={y}>{y}년까지</option>)}
        </select>
      </div>
    </div>
  );
}

/** 클립보드 복사. 권한이 없는 환경이면 숨은 입력칸으로 복사한다 */
async function copyText(text: string): Promise<void> {
  if (navigator.clipboard && window.isSecureContext) {
    await navigator.clipboard.writeText(text);
    return;
  }
  const area = document.createElement('textarea');
  area.value = text;
  area.style.position = 'fixed';
  area.style.opacity = '0';
  document.body.appendChild(area);
  area.select();
  const ok = document.execCommand('copy');
  area.remove();
  if (!ok) throw new Error('복사하지 못했어요');
}

export function today(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate());
}

export function ShareButtons({ username, target }: { username: string; target: RefObject<HTMLDivElement | null> }) {
  const toast = useToast();
  const [saving, setSaving] = useState(false);

  const copy = async () => {
    const url = window.location.origin + '/u/' + encodeURIComponent(username);
    try {
      await copyText(url);
      toast('티어표 주소를 복사했어요: ' + url);
    } catch {
      toast('주소를 복사하지 못했어요. 직접 복사해 주세요: ' + url, { error: true });
    }
  };

  const save = async () => {
    if (!target.current) return;
    setSaving(true);
    try {
      const dataUrl = await toPng(target.current, { pixelRatio: 2, backgroundColor: '#0c0c11', cacheBust: false });
      const link = document.createElement('a');
      link.download = 'movietier-' + username + '-' + today() + '.png';
      link.href = dataUrl;
      link.click();
      toast('티어표 이미지를 저장했어요');
    } catch {
      toast('이미지를 만들지 못했어요. 잠시 뒤 다시 시도해 주세요', { error: true });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="d-flex gap-2 flex-wrap">
      <button type="button" className="btn btn-secondary btn-sm" onClick={copy}>링크 복사</button>
      <button type="button" className="btn btn-primary btn-sm" onClick={save} disabled={saving}>{saving ? '이미지 만드는 중…' : '이미지로 저장'}</button>
    </div>
  );
}

/** 이미지에 함께 찍히는 아랫줄: 사이트 이름·아이디·날짜 */
export function ExportFooter({ username, displayName }: { username: string; displayName: string }) {
  return (
    <div className="d-flex justify-content-between align-items-center small text-body-secondary mt-2 px-1">
      <span className="d-flex align-items-center gap-2 fw-bold text-body">
        <span className="mt-logo" aria-hidden="true"><span /><span /><span /><span /></span>MovieTier
      </span>
      <span>{displayName} (@{username}) · {today()}</span>
    </div>
  );
}

/** 읽기 전용 티어 행(다른 사람 티어표) */
export function TierRowsView({ tiers }: { tiers: Record<TierLetter, MovieSummary[]> }) {
  return (
    <div>
      {TIERS.map((t) => (
        <div key={t} className="tier-row" data-row={t}>
          <div className={'tier-label tier-bg-' + t}>{t}</div>
          <div className="tier-items">
            {tiers[t].length === 0 ? <span className="tier-empty">없음</span> : tiers[t].map((m) => (
              <Link key={m.id} to={'/movies/' + m.id} className="tier-item" title={m.title}>
                <Poster path={m.posterPath} title={m.title} size="w185" />
              </Link>
            ))}
          </div>
        </div>
      ))}
    </div>
  );
}
