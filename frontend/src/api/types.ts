//20241476-김도훈-(2026-12-05)
// 서버 JSON 응답 타입(design.md 6.5 REST API 목록)

export type TierLetter = 'S' | 'A' | 'B' | 'C' | 'D';
export const TIERS: readonly TierLetter[] = ['S', 'A', 'B', 'C', 'D'];

export interface User {
  id: number;
  username: string;
  displayName: string;
  role: 'USER' | 'ADMIN';
  demo: boolean;
  createdAt: string;
  tierCount: number;
}

export interface MovieSummary {
  id: number;
  title: string;
  originalTitle: string | null;
  year: number | null;
  releaseDate: string | null;
  posterPath: string | null;
  originalLanguage: string | null;
  genres: string[];
  avgScore: number | null;
  avgTier: TierLetter | null;
  tierCount: number;
  myTier: TierLetter | null;
}

export interface PageResult<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export interface Genre {
  id: number;
  name: string;
}

export interface Language {
  code: string;
  name: string;
  count: number;
}

export interface Provider {
  id: number;
  name: string;
  logoPath: string | null;
  movieCount: number | null;
}

export interface PersonRef {
  id: number;
  name: string;
  profilePath: string | null;
}

export interface TierStats {
  avgScore: number | null;
  avgTier: TierLetter | null;
  tierCount: number;
  distribution: Record<TierLetter, number>;
}

export type PredictionReason = 'LOGIN_REQUIRED' | 'NOT_ENOUGH_TIERS' | 'NOT_ENOUGH_NEIGHBORS';

export interface Prediction {
  available: boolean;
  score: number | null;
  tier: TierLetter | null;
  neighborCount: number;
  reason: PredictionReason | null;
  myTierCount: number | null;
}

export interface MovieDetail {
  id: number;
  title: string;
  originalTitle: string | null;
  originalLanguage: string | null;
  releaseDate: string | null;
  year: number | null;
  runtime: number | null;
  overview: string | null;
  posterPath: string | null;
  backdropPath: string | null;
  imdbId: string | null;
  tmdbVoteAverage: number | null;
  tmdbVoteCount: number | null;
  genres: Genre[];
  directors: PersonRef[];
  cast: PersonRef[];
  stats: TierStats;
  myTier: TierLetter | null;
  prediction: Prediction;
}

export interface ExternalRatings {
  status: 'OK' | 'NOT_FOUND' | 'ERROR';
  imdb: number | null;
  imdbVotes: number | null;
  rtCritic: number | null;
  rtAudience: number | null;
  fetchedAt: string | null;
}

export interface ExternalInfo {
  providers: { status: 'OK' | 'ERROR'; items: Provider[]; fetchedAt: string | null };
  ratings: ExternalRatings;
}

export interface TmdbSearchItem {
  id: number;
  title: string;
  originalTitle: string | null;
  year: number | null;
  posterPath: string | null;
  inDb: boolean;
}

export interface TmdbSearchResult {
  type: 'movie' | 'person';
  /** type=person일 때 가장 잘 맞는 인물 이름 */
  person: string | null;
  inDbCount: number;
  items: TmdbSearchItem[];
}

export interface TierChange {
  movieId: number;
  tier?: TierLetter;
  score?: number;
  myTierCount: number;
  movieStats: TierStats;
}

export interface TierBoard {
  user: User;
  tiers: Record<TierLetter, MovieSummary[]>;
  count: number;
}

export interface Onboarding {
  items: MovieSummary[];
  myTierCount: number;
  goal: number;
}

export interface RecommendItem {
  movie: MovieSummary;
  prediction: { score: number; tier: TierLetter; neighborCount: number };
  providers: Provider[];
}

export interface Recommendations {
  myTierCount: number;
  goal: number;
  locked: boolean;
  widened?: boolean;
  candidateCount?: number;
  items?: RecommendItem[];
  /** 추천이 0편일 때 대신 보여주는 우리 평균 상위 영화(내가 안 매긴 것) */
  fallback?: MovieSummary[];
}

export interface TasteItem {
  name: string;
  delta: number;
  count: number;
}

export interface TasteRank {
  generous: TasteItem[];
  harsh: TasteItem[];
}

export interface Taste {
  tierCount: number;
  goal: number;
  locked: boolean;
  distribution: Record<TierLetter, number>;
  mean?: number;
  genres?: TasteRank;
  directors?: TasteRank;
  decades?: TasteRank;
}

export interface Match {
  available: boolean;
  percent: number | null;
  common: number;
}

export interface UserListItem {
  username: string;
  displayName: string;
  isDemo: boolean;
  tierCount: number;
  match: Match | null;
}

export interface Difference {
  movie: MovieSummary;
  theirTier: TierLetter;
  myTier: TierLetter;
}

export interface UserBoard extends TierBoard {
  match: Match | null;
  differences: Difference[];
}
