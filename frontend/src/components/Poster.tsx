//20241476-김도훈-(2026-12-05)
import { useState, type ReactNode } from 'react';
import { tmdbImage } from '../api/client';

interface Props {
  path: string | null;
  title: string;
  size?: 'w185' | 'w342' | 'w500';
  corner?: ReactNode;
  eager?: boolean;
}

/** 2:3 포스터. 이미지가 없거나 깨지면 제목을 쓴 빈 포스터 */
export default function Poster({ path, title, size = 'w342', corner, eager }: Props) {
  const [failed, setFailed] = useState(false);
  const src = tmdbImage(path, size);
  return (
    <div className="poster">
      {src && !failed ? (
        <img src={src} alt={title + ' 포스터'} loading={eager ? 'eager' : 'lazy'} crossOrigin="anonymous"
             draggable={false} onError={() => setFailed(true)} />
      ) : (
        <div className="poster-fallback">{title}</div>
      )}
      {corner && <div className="poster-corner">{corner}</div>}
    </div>
  );
}
