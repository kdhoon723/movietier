//20241476-김도훈-(2026-12-05)
import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { api, ApiError } from '../api/client';
import { useAuth } from '../components/AuthContext';
import { safeNext } from './LoginPage';

interface Form {
  username: string;
  displayName: string;
  password: string;
  confirm: string;
}

type Errors = Partial<Record<keyof Form, string>>;

/** 서버(AuthService)와 같은 입력 규칙 */
function validate(form: Form): Errors {
  const errors: Errors = {};
  if (!/^[a-z0-9_]{4,20}$/.test(form.username)) {
    errors.username = '영문 소문자·숫자·밑줄 4~20자로 입력해 주세요';
  }
  const name = form.displayName.trim();
  if (name.length < 1 || name.length > 20) {
    errors.displayName = '닉네임은 1~20자로 입력해 주세요';
  }
  if (form.password.length < 8 || form.password.length > 64 || !/[A-Za-z]/.test(form.password) || !/[0-9]/.test(form.password)) {
    errors.password = '영문과 숫자를 포함해 8~64자로 입력해 주세요';
  }
  if (form.confirm !== form.password) {
    errors.confirm = '비밀번호가 서로 달라요';
  }
  return errors;
}

export default function SignupPage() {
  const { setUser } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [form, setForm] = useState<Form>({ username: '', displayName: '', password: '', confirm: '' });
  const [errors, setErrors] = useState<Errors>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [sending, setSending] = useState(false);

  const change = (key: keyof Form, value: string) => {
    setForm((f) => ({ ...f, [key]: value }));
    setErrors((e) => ({ ...e, [key]: undefined }));
  };

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const found = validate(form);
    setErrors(found);
    if (Object.values(found).some(Boolean)) {
      return;
    }
    setSending(true);
    setServerError(null);
    try {
      const user = await api.signup(form.username, form.password, form.displayName.trim());
      setUser(user);
      navigate(safeNext(params.get('next')) ?? '/onboarding', { replace: true });
    } catch (err) {
      if (err instanceof ApiError && err.code === 'DUPLICATE_USERNAME') {
        setErrors({ username: err.message });
      } else {
        setServerError(err instanceof ApiError ? err.message : '가입하지 못했어요');
      }
    } finally {
      setSending(false);
    }
  };

  const field = (key: keyof Form, label: string, type: string, autoComplete: string, help?: string) => (
    <div className="mb-3">
      <label className="form-label" htmlFor={'signup-' + key}>{label}</label>
      <input id={'signup-' + key} type={type} autoComplete={autoComplete}
             className={'form-control' + (errors[key] ? ' is-invalid' : '')}
             value={form[key]} onChange={(e) => change(key, e.target.value)} />
      {errors[key] ? <div className="invalid-feedback">{errors[key]}</div>
        : help && <div className="form-text">{help}</div>}
    </div>
  );

  return (
    <div className="container">
      <div className="panel auth-card">
        <h1 className="h4 mb-1">가입하기</h1>
        <p className="text-body-secondary small mb-4">가입하면 본 영화 10편에 티어를 매기는 것부터 시작해요.</p>
        <form onSubmit={onSubmit} noValidate>
          {field('username', '아이디', 'text', 'username', '영문 소문자·숫자·밑줄 4~20자. 내 티어표 주소(/u/아이디)에 쓰여요')}
          {field('displayName', '닉네임', 'text', 'nickname', '화면에 보이는 이름')}
          {field('password', '비밀번호', 'password', 'new-password', '영문과 숫자를 포함해 8자 이상')}
          {field('confirm', '비밀번호 확인', 'password', 'new-password')}
          {serverError && <div className="alert alert-danger py-2 small" role="alert">{serverError}</div>}
          <button type="submit" className="btn btn-primary w-100" disabled={sending}>
            {sending ? '가입 중…' : '가입하고 시작하기'}
          </button>
        </form>
        <p className="small text-body-secondary text-center mt-3 mb-0">
          이미 계정이 있어요? <Link to="/login">로그인</Link>
        </p>
      </div>
    </div>
  );
}
