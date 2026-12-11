import { useCallback, useEffect, useState, type FormEvent } from 'react';

import { listProducts, type Product, type ProductVariant } from '../../api/catalog';
import { getApiErrorMessage } from '../../api/errorUtils';
import {
  adjustStock,
  listStockAdjustments,
  type OrderPage,
  type StockAdjustment,
} from '../../api/orderApi';
import { formatDateTime } from '../../components/order/orderText';
import { Button } from '../../components/ui/Button';
import { EmptyState, Skeleton, Toast } from '../../components/ui/Feedback';
import { Input, Textarea } from '../../components/ui/FormControls';

const MAX_DELTA = 100_000;
const MAX_REASON = 255;
const HISTORY_SIZE = 10;

type Selected = { product: Product; variant: ProductVariant };

const variantLabel = (variant: ProductVariant) =>
  [variant.color, variant.size].filter(Boolean).join(' · ') || `Biến thể #${variant.id}`;

export function StaffInventoryPage() {
  const [keyword, setKeyword] = useState('');
  const [debounced, setDebounced] = useState('');
  const [products, setProducts] = useState<Product[]>([]);
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState<string | null>(null);

  const [selected, setSelected] = useState<Selected | null>(null);
  const [history, setHistory] = useState<OrderPage<StockAdjustment> | null>(null);
  const [historyPage, setHistoryPage] = useState(0);
  const [historyError, setHistoryError] = useState<string | null>(null);

  const [delta, setDelta] = useState('');
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState<{ delta?: string; reason?: string; server?: string }>({});
  const [saving, setSaving] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebounced(keyword), 300);
    return () => window.clearTimeout(timer);
  }, [keyword]);

  useEffect(() => {
    let cancelled = false;
    // eslint-disable-next-line react-hooks/set-state-in-effect -- bắt đầu tìm: bật trạng thái chờ
    setSearching(true);
    listProducts({ page: 0, size: 10, sorts: [{ field: 'name', direction: 'asc' }], keyword: debounced })
      .then((result) => {
        if (cancelled) return;
        setProducts(result.content);
        setSearchError(null);
      })
      .catch((cause) => {
        if (!cancelled) setSearchError(getApiErrorMessage(cause, 'Không tìm được sản phẩm.'));
      })
      .finally(() => {
        if (!cancelled) setSearching(false);
      });
    return () => {
      cancelled = true;
    };
  }, [debounced]);

  const variantId = selected?.variant.id;
  const loadHistory = useCallback(async () => {
    if (variantId == null) return;
    try {
      setHistory(await listStockAdjustments(variantId, historyPage, HISTORY_SIZE));
      setHistoryError(null);
    } catch (cause) {
      setHistoryError(getApiErrorMessage(cause, 'Không tải được lịch sử điều chỉnh.'));
    }
  }, [variantId, historyPage]);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect -- tải lịch sử khi đổi biến thể hoặc trang
    void loadHistory();
  }, [loadHistory]);

  const choose = (product: Product, variant: ProductVariant) => {
    setSelected({ product, variant });
    setHistory(null);
    setHistoryPage(0);
    setDelta('');
    setReason('');
    setErrors({});
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!selected) return;
    const next: typeof errors = {};
    const amount = Number(delta);
    if (delta.trim() === '' || !Number.isInteger(amount) || amount === 0 || Math.abs(amount) > MAX_DELTA) {
      next.delta = `Nhập số nguyên khác 0, từ −${MAX_DELTA} đến ${MAX_DELTA}.`;
    } else if (selected.variant.stockQuantity + amount < 0) {
      next.delta = `Không thể bớt quá số đang có (${selected.variant.stockQuantity}).`;
    }
    const text = reason.trim();
    if (text === '') next.reason = 'Vui lòng nhập lý do.';
    else if (text.length > MAX_REASON) next.reason = `Lý do tối đa ${MAX_REASON} ký tự.`;
    setErrors(next);
    if (next.delta || next.reason) return;

    setSaving(true);
    try {
      const result = await adjustStock(selected.variant.id, amount, text);
      setSelected({ ...selected, variant: { ...selected.variant, stockQuantity: result.quantityAfter } });
      setProducts((list) => list.map((product) => (product.id === selected.product.id
        ? {
          ...product,
          variants: product.variants.map((variant) => (variant.id === selected.variant.id
            ? { ...variant, stockQuantity: result.quantityAfter }
            : variant)),
        }
        : product)));
      setDelta('');
      setReason('');
      setHistoryPage(0);
      await loadHistory();
      setToast(`Đã điều chỉnh. Tồn mới: ${result.quantityAfter}`);
      window.setTimeout(() => setToast(null), 3000);
    } catch (cause) {
      setErrors({ server: getApiErrorMessage(cause, 'Không điều chỉnh được tồn kho.') });
    } finally {
      setSaving(false);
    }
  };

  const totalHistoryPages = Math.max(1, Math.ceil((history?.totalElements ?? 0) / HISTORY_SIZE));

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">Điều chỉnh tồn kho</h1>

      <section className="space-y-3">
        <Input
          label="Tìm sản phẩm"
          value={keyword}
          onChange={(event) => setKeyword(event.target.value)}
          placeholder="Tên sản phẩm"
        />
        {searchError && <p role="alert" className="text-sm text-red-600">{searchError}</p>}
        {searching && <Skeleton className="h-16 w-full" />}
        {!searching && products.length === 0 && !searchError && (
          <EmptyState title="Không có sản phẩm" description="Thử từ khóa khác." />
        )}
        <ul className="divide-y divide-neutral-200 border border-neutral-200">
          {products.map((product) => (
            <li key={product.id} className="p-3">
              <p className="font-semibold">{product.name}</p>
              {product.variants.length === 0 ? (
                <p className="text-sm text-neutral-500">Chưa có biến thể.</p>
              ) : (
                <div className="mt-2 flex flex-wrap gap-2">
                  {product.variants.map((variant) => {
                    const active = selected?.variant.id === variant.id;
                    return (
                      <button
                        key={variant.id}
                        type="button"
                        onClick={() => choose(product, variant)}
                        aria-pressed={active}
                        className={`min-h-[44px] border px-3 text-sm ${
                          active ? 'border-neutral-900 bg-neutral-900 text-white' : 'border-neutral-300 hover:bg-neutral-50'
                        }`}
                      >
                        {variantLabel(variant)} · tồn {variant.stockQuantity}
                      </button>
                    );
                  })}
                </div>
              )}
            </li>
          ))}
        </ul>
      </section>

      {selected ? (
        <section className="space-y-4 border border-neutral-200 p-4">
          <div>
            <h2 className="text-lg font-semibold">{selected.product.name} — {variantLabel(selected.variant)}</h2>
            <p className="text-sm text-neutral-600">
              Tồn hiện tại: <strong>{selected.variant.stockQuantity}</strong>
            </p>
          </div>

          <form onSubmit={(event) => void submit(event)} className="space-y-3" noValidate>
            <Input
              label="Số lượng thay đổi (dương để thêm, âm để bớt)"
              type="number"
              inputMode="numeric"
              value={delta}
              error={errors.delta}
              onChange={(event) => setDelta(event.target.value)}
            />
            <Textarea
              label="Lý do"
              value={reason}
              maxLength={MAX_REASON}
              error={errors.reason}
              onChange={(event) => setReason(event.target.value)}
            />
            {errors.server && <p role="alert" className="text-sm text-red-600">{errors.server}</p>}
            <Button type="submit" isLoading={saving}>Lưu điều chỉnh</Button>
          </form>

          <div className="space-y-2">
            <h3 className="font-semibold">Lịch sử điều chỉnh</h3>
            {historyError && <p role="alert" className="text-sm text-red-600">{historyError}</p>}
            {!history && !historyError && <Skeleton className="h-16 w-full" />}
            {history && history.content.length === 0 && (
              <p className="text-sm text-neutral-500">Chưa có điều chỉnh nào cho biến thể này.</p>
            )}
            {history && history.content.length > 0 && (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[560px] text-sm">
                  <thead className="text-left text-xs uppercase tracking-wide text-neutral-500">
                    <tr>
                      <th className="py-2 pr-2 font-semibold">Thời gian</th>
                      <th className="px-2 py-2 text-right font-semibold">Thay đổi</th>
                      <th className="px-2 py-2 text-right font-semibold">Tồn sau</th>
                      <th className="px-2 py-2 font-semibold">Lý do</th>
                      <th className="py-2 pl-2 font-semibold">Người làm</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-neutral-100">
                    {history.content.map((row) => (
                      <tr key={row.id}>
                        <td className="py-2 pr-2">{formatDateTime(row.createdAt)}</td>
                        <td className={`px-2 py-2 text-right font-semibold ${row.delta > 0 ? 'text-emerald-700' : 'text-red-700'}`}>
                          {row.delta > 0 ? `+${row.delta}` : row.delta}
                        </td>
                        <td className="px-2 py-2 text-right">{row.quantityAfter}</td>
                        <td className="px-2 py-2 break-words">{row.reason}</td>
                        <td className="py-2 pl-2 break-all">{row.createdBy ?? '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            {history && history.totalElements > HISTORY_SIZE && (
              <div className="flex items-center gap-3 text-sm">
                <button
                  type="button"
                  className="min-h-[44px] border border-neutral-300 px-3 disabled:opacity-40"
                  disabled={historyPage <= 0}
                  onClick={() => setHistoryPage((value) => Math.max(0, value - 1))}
                >
                  Trước
                </button>
                <span>Trang {historyPage + 1}/{totalHistoryPages}</span>
                <button
                  type="button"
                  className="min-h-[44px] border border-neutral-300 px-3 disabled:opacity-40"
                  disabled={historyPage + 1 >= totalHistoryPages}
                  onClick={() => setHistoryPage((value) => value + 1)}
                >
                  Sau
                </button>
              </div>
            )}
          </div>
        </section>
      ) : (
        <EmptyState title="Chọn một biến thể" description="Chọn size/màu ở danh sách trên để xem lịch sử và điều chỉnh tồn." />
      )}
      <Toast message={toast} />
    </div>
  );
}
