//20241476-김도훈-(2026-12-05)
// 아직 안 매긴 영화 목록(온보딩·내 티어표 공통): 후보, "안 봤어요"로 넘긴 영화, 다른 영화 더 보기
import { useCallback, useState } from 'react';
import { api, ApiError } from '../api/client';
import type { MovieSummary, Onboarding } from '../api/types';
import { useToast } from '../components/Toast';

export type UnratedStatus = 'idle' | 'loading' | 'ready' | 'error';

export function useUnrated() {
  const toast = useToast();
  const [status, setStatus] = useState<UnratedStatus>('idle');
  const [error, setError] = useState<Error | null>(null);
  const [pool, setPool] = useState<MovieSummary[]>([]);
  const [skipped, setSkipped] = useState<MovieSummary[]>([]);
  const [loadingMore, setLoadingMore] = useState(false);

  /** 처음 후보를 받는다. 응답의 내 티어 수·목표 편수는 부른 쪽이 쓴다 */
  const load = useCallback(async (): Promise<Onboarding | null> => {
    setStatus('loading');
    try {
      const r = await api.onboarding([]);
      setPool(r.items);
      setSkipped([]);
      setStatus('ready');
      return r;
    } catch (err) {
      setError(err instanceof Error ? err : new Error(String(err)));
      setStatus('error');
      return null;
    }
  }, []);

  /** 다른 영화 더 보기: "안 봤어요"로 넘긴 영화와 지금 보이는 영화는 빼고 받는다 */
  const more = async (): Promise<Onboarding | null> => {
    setLoadingMore(true);
    try {
      const r = await api.onboarding([...skipped, ...pool].map((m) => m.id));
      setPool(r.items);
      return r;
    } catch (err) {
      toast(err instanceof ApiError ? err.message : '영화를 더 불러오지 못했어요', { error: true });
      return null;
    } finally {
      setLoadingMore(false);
    }
  };

  /** 티어를 매겨 목록에서 빠진다 */
  const take = (id: number) => {
    setPool((p) => p.filter((m) => m.id !== id));
    setSkipped((s) => s.filter((m) => m.id !== id));
  };

  /** 후보 줄(pool) 또는 "안 봤어요" 줄(skip) 맨 앞에 둔다 */
  const put = (movie: MovieSummary, to: 'pool' | 'skip') => {
    take(movie.id);
    const item = { ...movie, myTier: null };
    if (to === 'pool') setPool((p) => [item, ...p]);
    else setSkipped((s) => [item, ...s]);
  };

  const has = (id: number) => pool.some((m) => m.id === id) || skipped.some((m) => m.id === id);

  return { status, error, pool, skipped, loadingMore, load, more, take, put, has };
}

export type Unrated = ReturnType<typeof useUnrated>;
