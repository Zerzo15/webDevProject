import React from 'react';

import { EmptyState, Skeleton } from './Feedback';

export type SortDirection = 'asc' | 'desc';
export type SortState = { field: string; direction: SortDirection };

export type DataTableColumn<T> = {
  id: string;
  header: string;
  sortField?: string;
  render: (row: T) => React.ReactNode;
  className?: string;
  headerClassName?: string;
};

type DataTableProps<T> = {
  rows: T[];
  columns: DataTableColumn<T>[];
  rowKey: (row: T) => React.Key;
  sorts: SortState[];
  onSortsChange: (sorts: SortState[]) => void;
  page: number;
  size: number;
  totalElements: number;
  from: number;
  to: number;
  loading?: boolean;
  onPageChange: (page: number) => void;
  onSizeChange: (size: number) => void;
  emptyTitle: string;
  emptyDescription: string;
  toolbar?: React.ReactNode;
};

const PAGE_SIZES = [10, 20, 50, 100] as const;

/**
 * Server-driven table: the parent owns page, page size and sort state.
 * Clicking a sortable header cycles asc -> desc -> off; shift-click appends
 * to the existing multi-column sort.
 */
export function DataTable<T>({
  rows,
  columns,
  rowKey,
  sorts,
  onSortsChange,
  page,
  size,
  totalElements,
  from,
  to,
  loading = false,
  onPageChange,
  onSizeChange,
  emptyTitle,
  emptyDescription,
  toolbar,
}: DataTableProps<T>) {
  const totalPages = Math.max(1, Math.ceil(totalElements / size));

  const toggleSort = (field: string, additive: boolean) => {
    const index = sorts.findIndex((sort) => sort.field === field);
    if (index === -1) {
      onSortsChange(additive ? [...sorts, { field, direction: 'asc' }] : [{ field, direction: 'asc' }]);
      return;
    }
    if (sorts[index].direction === 'asc') {
      const next = { field, direction: 'desc' as const };
      onSortsChange(
        additive
          ? sorts.map((sort, position) => (position === index ? next : sort))
          : [next],
      );
      return;
    }
    onSortsChange(sorts.filter((sort) => sort.field !== field));
  };

  const sortIndicator = (field: string) => {
    const index = sorts.findIndex((sort) => sort.field === field);
    if (index === -1) return <span aria-hidden className="text-neutral-400">⇅</span>;
    return (
      <span aria-hidden className="text-[#e60012]">
        {sorts[index].direction === 'asc' ? '↑' : '↓'}
        {sorts.length > 1 && <sup>{index + 1}</sup>}
      </span>
    );
  };

  return (
    <div className="border border-neutral-200 bg-white">
      {toolbar && <div className="flex flex-wrap items-center gap-2 border-b border-neutral-200 p-3">{toolbar}</div>}

      <div className="overflow-x-auto">
        <table className="w-full min-w-[720px] border-collapse text-sm">
          <thead className="bg-neutral-50 text-left text-xs uppercase tracking-wide text-neutral-600">
            <tr>
              {columns.map((column) => (
                <th key={column.id} scope="col" className={`px-3 py-2 font-semibold ${column.headerClassName ?? ''}`}>
                  {column.sortField ? (
                    <button
                      type="button"
                      onClick={(event) => toggleSort(column.sortField as string, event.shiftKey)}
                      className="inline-flex items-center gap-1 uppercase tracking-wide hover:text-neutral-900"
                      title="Bấm để sắp xếp, giữ Shift để sắp xếp nhiều cột"
                    >
                      {column.header}
                      {sortIndicator(column.sortField)}
                    </button>
                  ) : (
                    column.header
                  )}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-neutral-100">
            {loading &&
              Array.from({ length: 5 }).map((_, rowIndex) => (
                <tr key={`skeleton-${rowIndex}`}>
                  {columns.map((column) => (
                    <td key={column.id} className="px-3 py-3">
                      <Skeleton className="h-4 w-full" />
                    </td>
                  ))}
                </tr>
              ))}

            {!loading &&
              rows.map((row) => (
                <tr key={rowKey(row)} className="hover:bg-neutral-50">
                  {columns.map((column) => (
                    <td key={column.id} className={`px-3 py-3 align-middle ${column.className ?? ''}`}>
                      {column.render(row)}
                    </td>
                  ))}
                </tr>
              ))}
          </tbody>
        </table>
      </div>

      {!loading && rows.length === 0 && (
        <div className="p-4">
          <EmptyState title={emptyTitle} description={emptyDescription} />
        </div>
      )}

      <div className="flex flex-col gap-3 border-t border-neutral-200 p-3 text-sm md:flex-row md:items-center md:justify-between">
        <p className="text-neutral-600">
          {totalElements === 0
            ? 'Không có kết quả nào'
            : `Đang hiển thị ${from}–${to} trong tổng số ${totalElements} kết quả`}
        </p>
        <div className="flex flex-wrap items-center gap-3">
          <label className="flex items-center gap-2 text-neutral-600">
            <span>Số dòng</span>
            <select
              value={size}
              onChange={(event) => onSizeChange(Number(event.target.value))}
              className="min-h-[44px] border border-neutral-300 bg-white px-2"
            >
              {PAGE_SIZES.map((option) => (
                <option key={option} value={option}>{option}</option>
              ))}
            </select>
          </label>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => onPageChange(Math.max(0, page - 1))}
              disabled={page <= 0 || loading}
              className="min-h-[44px] border border-neutral-300 px-3 disabled:opacity-40"
            >
              Trước
            </button>
            <span className="text-neutral-600">Trang {page + 1}/{totalPages}</span>
            <button
              type="button"
              onClick={() => onPageChange(page + 1)}
              disabled={page + 1 >= totalPages || loading}
              className="min-h-[44px] border border-neutral-300 px-3 disabled:opacity-40"
            >
              Sau
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
