//20241476-김도훈-(2026-12-05)
// 비동기 불러오기 상태(불러오는 중·성공·오류)와 다시 시도
import { useCallback, useEffect, useState, type DependencyList } from 'react';

export type AsyncState<T> =
  | { status: 'loading' }
  | { status: 'success'; data: T }
  | { status: 'error'; error: Error };

export function useAsync<T>(load: () => Promise<T>, deps: DependencyList) {
  const [state, setState] = useState<AsyncState<T>>({ status: 'loading' });
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let cancelled = false;
    setState({ status: 'loading' });
    load().then(
      (data) => { if (!cancelled) setState({ status: 'success', data }); },
      (error: unknown) => {
        if (!cancelled) setState({ status: 'error', error: error instanceof Error ? error : new Error(String(error)) });
      },
    );
    return () => { cancelled = true; };
    // load는 렌더마다 새로 만들어지므로 의존 값은 호출하는 쪽이 deps로 넘긴다
  }, [...deps, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  /** 화면에서 바뀐 데이터를 서버 응답 없이 바로 반영할 때 쓴다 */
  const setData = useCallback((update: (prev: T) => T) => {
    setState((prev) => (prev.status === 'success' ? { status: 'success', data: update(prev.data) } : prev));
  }, []);

  return { state, reload, setData };
}
