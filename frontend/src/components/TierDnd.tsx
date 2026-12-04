//20241476-김도훈-(2026-12-05)
// 티어 보드 공통 부품: 끌기 센서, 끌 수 있는 포스터, 놓는 칸, 눌러서 고르는 선택창
import {
  KeyboardSensor, MouseSensor, TouchSensor, pointerWithin, rectIntersection, useDraggable, useDroppable, useSensor,
  useSensors, type CollisionDetection,
} from '@dnd-kit/core';
import { useEffect, type ReactNode } from 'react';
import { Link } from 'react-router';
import type { MovieSummary, TierLetter } from '../api/types';
import { TIERS } from '../api/types';
import Poster from './Poster';

/** 마우스는 6px 움직이면, 터치는 0.2초 누르고 있으면 끌기 시작(그냥 누르면 선택창) */
export function useTierSensors() {
  return useSensors(
    useSensor(MouseSensor, { activationConstraint: { distance: 6 } }),
    useSensor(TouchSensor, { activationConstraint: { delay: 200, tolerance: 8 } }),
    useSensor(KeyboardSensor),
  );
}

/**
 * 놓을 칸 판정: 손가락·마우스가 들어가 있는 칸을 우선한다.
 * 기본값(겹친 넓이)은 포스터가 작고 칸이 길어 엉뚱한 칸이 잡혔다(troubleshooting.md).
 * 키보드로 끌 때는 포인터가 없으므로 겹친 넓이로 고른다.
 */
export const tierCollision: CollisionDetection = (args) => {
  const hits = pointerWithin(args);
  return hits.length > 0 ? hits : rectIntersection(args);
};

interface DraggableProps {
  movie: MovieSummary;
  disabled?: boolean;
  onOpen: (movie: MovieSummary) => void;
}

export function DraggablePoster({ movie, disabled, onOpen }: DraggableProps) {
  const { attributes, listeners, setNodeRef, isDragging } = useDraggable({ id: movie.id, data: { movie }, disabled });
  return (
    <div ref={setNodeRef} {...listeners} {...attributes}
         className={'tier-item drag-item' + (isDragging ? ' dragging' : '')}
         role="button" aria-label={movie.title + ' 티어 고르기'} title={movie.title}
         onClick={() => onOpen(movie)}
         onKeyDown={(e) => {
           // 키보드 사용자는 Enter로 선택창을 연다(Space는 끌기)
           if (e.key === 'Enter') onOpen(movie);
           listeners?.onKeyDown?.(e);
         }}>
      <Poster path={movie.posterPath} title={movie.title} size="w185" />
    </div>
  );
}

export function DragPreview({ movie }: { movie: MovieSummary }) {
  return (
    <div className="tier-item drag-overlay" style={{ width: '5rem' }}>
      <Poster path={movie.posterPath} title={movie.title} size="w185" />
    </div>
  );
}

interface RowProps {
  id: string;
  label: ReactNode;
  labelClass: string;
  emptyText: string;
  children: ReactNode;
}

/** 티어 한 줄(왼쪽 색 띠 + 포스터들). 끌어 놓을 수 있다 */
export function DropRow({ id, label, labelClass, emptyText, children }: RowProps) {
  const { setNodeRef, isOver } = useDroppable({ id });
  const hasChildren = Array.isArray(children) ? children.length > 0 : Boolean(children);
  return (
    <div ref={setNodeRef} className={'tier-row' + (isOver ? ' drop-over' : '')} data-drop={id}>
      <div className={'tier-label ' + labelClass}>{label}</div>
      <div className="tier-items">
        {hasChildren ? children : <span className="tier-empty">{emptyText}</span>}
      </div>
    </div>
  );
}

/** 끌어 놓을 수 있는 일반 영역(아직 안 매긴 영화 등) */
export function DropArea({ id, className, children }: { id: string; className?: string; children: ReactNode }) {
  const { setNodeRef, isOver } = useDroppable({ id });
  return (
    <div ref={setNodeRef} data-drop={id} className={(className ?? '') + (isOver ? ' drop-over' : '')}>
      {children}
    </div>
  );
}

interface PickerProps {
  movie: MovieSummary;
  current: TierLetter | null;
  onPick: (tier: TierLetter) => void;
  onRemove?: () => void;
  onSkip?: () => void;
  onClose: () => void;
  /** 선택창에서 상세 화면으로 가는 링크를 보여줄지 */
  showDetail?: boolean;
}

/** 휴대폰 대체 방법: 포스터를 누르면 S~D를 고르는 선택창 */
export function TierPicker({ movie, current, onPick, onRemove, onSkip, onClose, showDetail }: PickerProps) {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  return (
    <div className="tier-picker-backdrop" onClick={onClose}>
      <div className="tier-picker" role="dialog" aria-modal="true" aria-label={movie.title + ' 티어 고르기'}
           onClick={(e) => e.stopPropagation()}>
        <div className="d-flex gap-3 mb-3">
          <div style={{ width: 64, flex: '0 0 64px' }}><Poster path={movie.posterPath} title={movie.title} size="w185" /></div>
          <div className="min-w-0">
            <div className="fw-bold">{movie.title}</div>
            <div className="small text-body-secondary">{movie.year ?? ''} {movie.genres.slice(0, 3).join(' · ')}</div>
            <div className="small text-body-secondary mt-1">{current ? '지금 ' + current + ' 티어' : '이 영화를 몇 티어로 볼까요?'}</div>
            {showDetail && <Link className="small" to={'/movies/' + movie.id}>상세 보기</Link>}
          </div>
        </div>
        <div className="tier-picker-buttons mb-3">
          {TIERS.map((t) => (
            <button key={t} type="button" className={'tier-pick tier-bg-' + t + (current === t ? ' current' : '')}
                    onClick={() => onPick(t)}>{t}</button>
          ))}
        </div>
        <div className="d-flex gap-2">
          {onSkip && <button type="button" className="btn btn-secondary flex-fill" onClick={onSkip}>안 봤어요</button>}
          {onRemove && current && <button type="button" className="btn btn-outline-danger flex-fill" onClick={onRemove}>티어 지우기</button>}
          <button type="button" className="btn btn-outline-light flex-fill" onClick={onClose}>닫기</button>
        </div>
      </div>
    </div>
  );
}
