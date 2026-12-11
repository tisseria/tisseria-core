"use client";
import * as React from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { Button } from './button';
import { Select } from './input';
import { usePreferences } from './preferences';

export function Table({ children, label }: { children: React.ReactNode; label?: string }) {
  return (
    <div className="tablewrap">
      <table aria-label={label}>{children}</table>
    </div>
  );
}

export function usePagination<T>(rows: T[], initialSize = 25) {
  const [page, setPage] = React.useState(0);
  const [size, setSize] = React.useState(initialSize);
  const pages = Math.max(1, Math.ceil(rows.length / size));
  const current = Math.min(page, pages - 1);
  React.useEffect(() => {
    if (page > pages - 1) setPage(pages - 1);
  }, [page, pages]);
  return {
    rows: rows.slice(current * size, current * size + size),
    page: current,
    pages,
    size,
    total: rows.length,
    setPage,
    setSize: (value: number) => {
      setSize(value);
      setPage(0);
    },
  };
}

export function TablePagination({
  page,
  pages,
  size,
  total,
  setPage,
  setSize,
}: {
  page: number;
  pages: number;
  size: number;
  total: number;
  setPage: (page: number) => void;
  setSize: (size: number) => void;
}) {
  const { t } = usePreferences();
  if (total === 0) return null;
  const from = page * size + 1;
  const to = Math.min(total, from + size - 1);
  return (
    <div className="table-foot">
      <span>{t(`${from}–${to} sur ${total}`, `${from}–${to} of ${total}`)}</span>
      <div className="row">
        <label className="row">
          <span>{t('Lignes par page', 'Rows per page')}</span>
          <Select value={size} onChange={(event) => setSize(Number(event.target.value))}>
            {[10, 25, 50].map((value) => (
              <option key={value} value={value}>
                {value}
              </option>
            ))}
          </Select>
        </label>
        <Button variant="ghost" size="iconSm" aria-label={t('Page précédente', 'Previous page')} disabled={page === 0} onClick={() => setPage(page - 1)}>
          <ChevronLeft />
        </Button>
        <span aria-live="polite">
          {page + 1} / {pages}
        </span>
        <Button variant="ghost" size="iconSm" aria-label={t('Page suivante', 'Next page')} disabled={page >= pages - 1} onClick={() => setPage(page + 1)}>
          <ChevronRight />
        </Button>
      </div>
    </div>
  );
}

export function SkeletonRows({ columns, rows = 5 }: { columns: number; rows?: number }) {
  return (
    <>
      {Array.from({ length: rows }, (_, row) => (
        <tr key={row} aria-hidden="true">
          {Array.from({ length: columns }, (_, column) => (
            <td key={column}>
              <span className="skeleton" style={{ width: column === 0 ? '70%' : '45%' }} />
            </td>
          ))}
        </tr>
      ))}
    </>
  );
}
