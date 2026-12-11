import { useEffect } from 'react';
import { X } from 'lucide-react';

type FilterDrawerProps = {
  open: boolean;
  onClose: () => void;
  onReset: () => void;
  resultText: string;
  children: React.ReactNode;
};

/** Bộ lọc ẩn mặc định: mobile là ngăn kéo từ dưới lên, desktop là bảng trượt bên phải. */
export function FilterDrawer({ open, onClose, onReset, resultText, children }: FilterDrawerProps) {
  useEffect(() => {
    if (!open) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose();
    };
    document.addEventListener('keydown', onKey);
    const previous = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      document.removeEventListener('keydown', onKey);
      document.body.style.overflow = previous;
    };
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-end md:items-stretch md:justify-end" role="dialog" aria-modal="true" aria-label="Bộ lọc">
      <div className="absolute inset-0 bg-black/40" onClick={onClose} />
      <div className="relative flex max-h-[88vh] w-full flex-col rounded-t-2xl bg-white md:h-full md:max-h-none md:w-[420px] md:rounded-none">
        <div className="flex items-center justify-between border-b border-neutral-200 px-4 py-2">
          <h2 className="text-base font-bold">Bộ lọc</h2>
          <button type="button" onClick={onClose} aria-label="Đóng bộ lọc" className="grid min-h-[44px] min-w-[44px] place-items-center">
            <X className="h-6 w-6" />
          </button>
        </div>
        <div className="flex-1 overflow-y-auto px-4 py-4">{children}</div>
        <div className="flex gap-3 border-t border-neutral-200 p-3">
          <button type="button" onClick={onReset} className="min-h-[48px] flex-1 border border-neutral-300 bg-white">
            <span className="text-sm font-medium">Xóa hết</span>
          </button>
          <button type="button" onClick={onClose} className="min-h-[48px] flex-[2] bg-[#e60012] text-white">
            <span className="text-sm font-medium">{resultText}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
