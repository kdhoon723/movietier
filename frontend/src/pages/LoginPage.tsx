//20241476-김도훈-(2026-12-05)
import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { api, ApiError } from '../api/client';
import { useAuth } from '../components/AuthContext';

/** 로그인 뒤 돌아갈 주소. 같은 사이트 안의 경로만 받는다 */
export function safeNext(next: string | null): string | null {
  return next && next.startsWith('/') && !next.startsWith('//') ? next : null;
}

export default function LoginPage() {
  const { setUser } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [sending, setSending] = useState(false);

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!username.trim() || !password) {
      setError('아이디와 비밀번호를 입력해 주세요');
      return;
    }
    setSending(true);
    setError(null);
    try {
      const user = await api.login(username.trim(), password);
      setUser(user);
      const next = safeNext(params.get('next'));
      if (next?.startsWith('/admin')) {
        window.location.href = next;
        return;
      }
      navigate(next ?? (user.tierCount < 10 ? '/onboarding' : '/'), { replace: true });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '로그인하지 못했어요');
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="container">
      <div className="panel auth-card">
        <h1 className="h4 mb-1">로그인</h1>
        <p className="text-body-secondary small mb-4">티어를 매기고 취향이 비슷한 사람의 추천을 받아요.</p>
        <form onSubmit={onSubmit} noValidate>
          <div className="mb-3">
            <label className="form-label" htmlFor="login-username">아이디</label>
            <input id="login-username" className="form-control" autoComplete="username" value={username}
                   onChange={(e) => setUsername(e.target.value)} />
          </div>
          <div className="mb-3">
            <label className="form-label" htmlFor="login-password">비밀번호</label>
            <input id="login-password" type="password" className="form-control" autoComplete="current-password"
                   value={password} onChange={(e) => setPassword(e.target.value)} />
          </div>
          {error && <div className="alert alert-danger py-2 small" role="alert">{error}</div>}
          <button type="submit" className="btn btn-primary w-100" disabled={sending}>
            {sending ? '확인 중…' : '로그인'}
          </button>
        </form>
        <p className="small text-body-secondary text-center mt-3 mb-0">
          처음이에요? <Link to={'/signup' + (params.get('next') ? '?next=' + encodeURIComponent(params.get('next') ?? '') : '')}>가입하기</Link>
        </p>
      </div>
    </div>
  );
}
