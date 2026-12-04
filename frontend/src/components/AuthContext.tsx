//20241476-김도훈-(2026-12-05)
// 로그인 상태(/api/auth/me)를 앱 전체에 나눠 준다
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api } from '../api/client';
import type { User } from '../api/types';

interface AuthValue {
  user: User | null;
  /** 처음 /api/auth/me 응답을 받기 전이면 true */
  checking: boolean;
  setUser: (user: User | null) => void;
  /** 티어를 매겨 평가 수가 바뀌었을 때 화면 상단 정보도 맞춘다 */
  setTierCount: (count: number) => void;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [checking, setChecking] = useState(true);

  useEffect(() => {
    api.me().then(setUser, () => setUser(null)).finally(() => setChecking(false));
  }, []);

  const setTierCount = useCallback((count: number) => {
    setUser((prev) => (prev ? { ...prev, tierCount: count } : prev));
  }, []);

  const logout = useCallback(async () => {
    try {
      await api.logout();
    } finally {
      setUser(null);
    }
  }, []);

  const value = useMemo(() => ({ user, checking, setUser, setTierCount, logout }), [user, checking, setTierCount, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthValue {
  const value = useContext(AuthContext);
  if (!value) {
    throw new Error('AuthProvider 안에서만 쓸 수 있어요');
  }
  return value;
}
