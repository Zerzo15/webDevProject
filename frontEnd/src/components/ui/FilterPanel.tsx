import { useState, type ReactNode } from 'react';

type FilterPanelProps = {
  children: ReactNode;
  onReset: () => void;
  activeCount: number;
  title?: string;
};

/** Collapsible filter drawer on mobile, always visible grid from md upward. */
export function FilterPanel({ children, onReset, activeCount, title = 'Bộ lọc' }: FilterPanelProps) {
  const [open, setOpen] = useState(false);

  return (
    <section className="border border-neutral-200 bg-white">
      <div className="flex items-center justify-between gap-2 px-3 py-1 md:hidden">
        <button
          type="button"
          onClick={() => setOpen((value) => !value)}
          aria-expanded={open}
          className="min-h-[44px] flex items-center gap-2 text-sm font-semibold"
        >
          {title}
          {activeCount > 0 && (
            <span className="grid h-5 min-w-5 place-items-center rounded-full bg-[#e60012] px-1.5 text-xs text-white">
              {activeCount}
            </span>
          )}
          <span aria-hidden className="text-neutral-500">{open ? '▲' : '▼'}</span>
        </button>
        <button type="button" onClick={onReset} className="min-h-[44px] px-2 text-sm text-neutral-600">
          Đặt lại
        </button>
      </div>

      <div className={`${open ? 'grid' : 'hidden'} gap-3 p-3 md:grid md:grid-cols-3 lg:grid-cols-4`}>
        {children}
        <div className="hidden items-end md:flex">
          <button type="button" onClick={onReset} className="min-h-[44px] text-sm text-neutral-600 underline">
            Đặt lại bộ lọc
          </button>
        </div>
      </div>
    </section>
  );
}
