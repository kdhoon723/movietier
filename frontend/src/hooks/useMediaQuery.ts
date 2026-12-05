//20241476-김도훈-(2026-12-05)
// CSS 미디어 쿼리가 맞는지(화면 폭이 바뀌면 다시 그린다)
import { useSyncExternalStore } from 'react';

export function useMediaQuery(query: string): boolean {
  return useSyncExternalStore(
    (notify) => {
      const list = window.matchMedia(query);
      list.addEventListener('change', notify);
      return () => list.removeEventListener('change', notify);
    },
    () => window.matchMedia(query).matches,
  );
}

/** Bootstrap md 미만(768px 미만) 휴대폰 화면 */
export const PHONE = '(max-width: 767.98px)';
