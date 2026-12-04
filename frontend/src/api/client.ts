//20241476-김도훈-(2026-12-05)
// fetch 기반 API 클라이언트. 오류 응답 {"error":{code,message}}를 ApiError로 바꾼다
import type {
  ExternalInfo, Genre, Language, MovieDetail, MovieSummary, Onboarding, PageResult, Provider,
  Recommendations, Taste, TierBoard, TierChange, TierLetter, TmdbSearchResult, User, UserBoard,
  UserListItem,
} from './types';

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

interface ErrorBody {
  error?: { code?: string; message?: string };
}

type Query = Record<string, string | number | null | undefined>;

function withQuery(path: string, query?: Query): string {
  if (!query) {
    return path;
  }
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value !== null && value !== undefined && value !== '') {
      params.set(key, String(value));
    }
  }
  const text = params.toString();
  return text ? path + '?' + text : path;
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  const init: RequestInit = { method, headers, credentials: 'same-origin' };
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    init.body = JSON.stringify(body);
  }
  let response: Response;
  try {
    response = await fetch(path, init);
  } catch {
    throw new ApiError(0, 'NETWORK', '서버에 연결하지 못했어요. 잠시 뒤 다시 시도해 주세요');
  }
  const text = response.status === 204 ? '' : await response.text();
  let data: unknown = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      throw new ApiError(response.status, 'BAD_RESPONSE', '서버 응답을 읽지 못했어요');
    }
  }
  if (!response.ok) {
    const error = (data as ErrorBody | null)?.error;
    throw new ApiError(response.status, error?.code ?? 'HTTP_' + response.status,
      error?.message ?? '요청을 처리하지 못했어요');
  }
  return data as T;
}

export interface MovieQuery {
  q?: string;
  person?: string;
  genre?: string;
  decade?: string;
  lang?: string;
  sort?: string;
  page?: number;
}

export interface BoardFilter {
  genre?: string;
  yearFrom?: string;
  yearTo?: string;
}

export const api = {
  me: () => request<User | null>('GET', '/api/auth/me'),
  login: (username: string, password: string) =>
    request<User>('POST', '/api/auth/login', { username, password }),
  signup: (username: string, password: string, displayName: string) =>
    request<User>('POST', '/api/auth/signup', { username, password, displayName }),
  logout: () => request<void>('POST', '/api/auth/logout'),

  movies: (query: MovieQuery) => request<PageResult<MovieSummary>>('GET', withQuery('/api/movies', { ...query })),
  movie: (id: number) => request<MovieDetail>('GET', '/api/movies/' + id),
  external: (id: number) => request<ExternalInfo>('GET', '/api/movies/' + id + '/external'),
  genres: () => request<Genre[]>('GET', '/api/genres'),
  languages: () => request<Language[]>('GET', '/api/languages'),
  providers: () => request<Provider[]>('GET', '/api/providers'),
  searchTmdb: (q: string, type: 'movie' | 'person') =>
    request<TmdbSearchResult>('GET', withQuery('/api/search/tmdb', { q, type })),

  setTier: (movieId: number, tier: TierLetter) => request<TierChange>('PUT', '/api/tiers/' + movieId, { tier }),
  removeTier: (movieId: number) => request<TierChange>('DELETE', '/api/tiers/' + movieId),
  myTiers: (filter: BoardFilter) => request<TierBoard>('GET', withQuery('/api/me/tiers', { ...filter })),
  onboarding: (exclude: number[]) =>
    request<Onboarding>('GET', withQuery('/api/onboarding/movies', { exclude: exclude.join(',') })),

  recommendations: (genre: string, providers: number[]) =>
    request<Recommendations>('GET', withQuery('/api/recommendations', { genre, providers: providers.join(',') })),
  taste: () => request<Taste>('GET', '/api/me/taste'),
  users: (sort: string) => request<{ items: UserListItem[] }>('GET', withQuery('/api/users', { sort })),
  userBoard: (username: string, filter: BoardFilter) =>
    request<UserBoard>('GET', withQuery('/api/users/' + encodeURIComponent(username) + '/tiers', { ...filter })),
};

/** TMDB 이미지 주소 */
export function tmdbImage(path: string | null, size: 'w92' | 'w185' | 'w342' | 'w500' | 'w780' | 'w1280'): string | null {
  return path ? 'https://image.tmdb.org/t/p/' + size + path : null;
}
