//20241476-김도훈-(2026-12-05)
interface Props {
  page: number;
  total: number;
  size: number;
  onChange: (page: number) => void;
}

/** 이전·다음과 앞뒤 2쪽 번호 */
export default function Pagination({ page, total, size, onChange }: Props) {
  const last = Math.max(1, Math.ceil(total / size));
  if (last <= 1) return null;
  const from = Math.max(1, page - 2);
  const to = Math.min(last, page + 2);
  const pages = Array.from({ length: to - from + 1 }, (_, i) => from + i);
  return (
    <nav aria-label="페이지" className="d-flex justify-content-center mt-4">
      <ul className="pagination mb-0">
        <li className={'page-item' + (page <= 1 ? ' disabled' : '')}>
          <button type="button" className="page-link" onClick={() => onChange(page - 1)}>이전</button>
        </li>
        {pages.map((p) => (
          <li key={p} className={'page-item' + (p === page ? ' active' : '')}>
            <button type="button" className="page-link" aria-current={p === page ? 'page' : undefined} onClick={() => onChange(p)}>{p}</button>
          </li>
        ))}
        <li className={'page-item' + (page >= last ? ' disabled' : '')}>
          <button type="button" className="page-link" onClick={() => onChange(page + 1)}>다음</button>
        </li>
      </ul>
    </nav>
  );
}
