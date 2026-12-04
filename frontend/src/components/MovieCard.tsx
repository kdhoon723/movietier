//20241476-김도훈-(2026-12-05)
import { Link } from 'react-router';
import type { MovieSummary } from '../api/types';
import Poster from './Poster';
import TierBadge from './TierBadge';

interface Props {
  movie: MovieSummary;
}

/** 탐색·홈의 포스터 카드: 포스터, 제목, 연도, 우리 평균 티어(3명 이상일 때), 내 티어 */
export default function MovieCard({ movie }: Props) {
  return (
    <Link to={'/movies/' + movie.id} className="movie-card">
      <Poster path={movie.posterPath} title={movie.title}
              corner={movie.myTier ? <TierBadge tier={movie.myTier} size="sm" title="내 티어" /> : undefined} />
      <div className="movie-card-title">{movie.title}</div>
      <div className="movie-card-meta d-flex align-items-center gap-1">
        <span>{movie.year ?? '연도 미상'}</span>
        {movie.avgTier ? (
          <span className="ms-auto d-inline-flex align-items-center gap-1" title={'우리 평균 ' + movie.avgScore + ' · ' + movie.tierCount + '명'}>
            <span>평균</span><TierBadge tier={movie.avgTier} size="sm" />
          </span>
        ) : movie.tierCount > 0 ? (
          <span className="ms-auto">{movie.tierCount}명 평가</span>
        ) : null}
      </div>
    </Link>
  );
}
