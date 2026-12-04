//20241476-김도훈-(2026-12-05)
// 화면 아래에 잠깐 뜨는 안내 문구
import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react';

interface ToastMessage {
  id: number;
  text: string;
  error: boolean;
}

type ShowToast = (text: string, options?: { error?: boolean }) => void;

const ToastContext = createContext<ShowToast | null>(null);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [message, setMessage] = useState<ToastMessage | null>(null);
  const nextId = useRef(1);

  const show = useCallback<ShowToast>((text, options) => {
    setMessage({ id: nextId.current++, text, error: options?.error ?? false });
  }, []);

  useEffect(() => {
    if (!message) {
      return;
    }
    const timer = window.setTimeout(() => setMessage(null), 2600);
    return () => window.clearTimeout(timer);
  }, [message]);

  return (
    <ToastContext.Provider value={show}>
      {children}
      {message && (
        <div key={message.id} className={'mt-toast' + (message.error ? ' error' : '')} role="status" aria-live="polite">
          {message.text}
        </div>
      )}
    </ToastContext.Provider>
  );
}

export function useToast(): ShowToast {
  const show = useContext(ToastContext);
  if (!show) {
    throw new Error('ToastProvider 안에서만 쓸 수 있어요');
  }
  return show;
}
