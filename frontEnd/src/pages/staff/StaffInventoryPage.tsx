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
import { Input } from '../../components/ui/FormControls';

const MAX_DELTA = 100_000;
const MAX_REASON = 255;
const HISTORY_SIZE = 10;
const LOW_STOCK = 5;

type Selected = { product: Product; variant: ProductVariant };

/** Màu nút theo tồn kho: hết hàng đỏ, sắp hết vàng. */
const stockTone = (quantity: number) =>
  quantity === 0
    ? 'border-red-300 bg-red-50 text-red-800'
    : quantity < LOW_STOCK
      ? 'border-amber-300 bg-amber-50 text-amber-900'
      : 'border-neutral-300 text-neutral-800 hover:bg-neutral-50';

const variantLabel = (variant: ProductVariant) =>
  [variant.color, variant.size].filter(Boolean).join(' · ') || `Biến thể #${variant.id}`;

export function StaffInventoryPage() {
  const [keyword, setKeyword] = useState('');
  const [debounced, setDebounced] = useState('');
  const [products, setProducts] = useState<Product[]>([]);
  const [lowOnly, setLowOnly] = useState(false);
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
    listProducts({ page: 0, size: 50, sorts: [{ field: 'name', direction: 'asc' }], keyword: debounced })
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

  const rows = products
    .map((product) => ({
      product,
      variants: lowOnly ? product.variants.filter((variant) => variant.stockQuantity < LOW_STOCK) : product.variants,
    }))
    .filter((row) => row.variants.length > 0 || (!lowOnly && row.product.variants.length === 0));

  const editor = selected && (
    <div className="mt-3 space-y-4 rounded-lg bg-neutral-50 p-3">
      <p className="text-sm text-neutral-600">
        {variantLabel(selected.variant)} · tồn hiện tại <strong>{selected.variant.stockQuantity}</strong>
      </p>
      <form onSubmit={(event) => void submit(event)} className="space-y-3" noValidate>
        <div className="grid gap-3 sm:grid-cols-[160px_1fr]">
          <Input
            label="Thay đổi (+ thêm, − bớt)"
            type="number"
            inputMode="numeric"
            value={delta}
            error={errors.delta}
            onChange={(event) => setDelta(event.target.value)}
          />
          <Input
            label="Lý do"
            value={reason}
            maxLength={MAX_REASON}
            error={errors.reason}
            placeholder="Ví dụ: nhập thêm, hàng lỗi"
            onChange={(event) => setReason(event.target.value)}
          />
        </div>
        {errors.server && <p role="alert" className="text-sm text-red-600">{errors.server}</p>}
        <Button type="submit" isLoading={saving}>Lưu điều chỉnh</Button>
      </form>

      <div className="space-y-2">
        <h3 className="text-sm font-semibold">Lịch sử điều chỉnh</h3>
        {historyError && <p role="alert" className="text-sm text-red-600">{historyError}</p>}
        {!history && !historyError && <Skeleton className="h-12 w-full" />}
        {history && history.content.length === 0 && (
          <p className="text-sm text-neutral-500">Chưa có điều chỉnh nào cho biến thể này.</p>
        )}
        {history && history.content.length > 0 && (
          <ul className="divide-y divide-neutral-200 text-sm">
            {history.content.map((row) => (
              <li key={row.id} className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-0.5 py-2">
                <span className={`w-12 font-semibold ${row.delta > 0 ? 'text-emerald-700' : 'text-red-700'}`}>
                  {row.delta > 0 ? `+${row.delta}` : row.delta}
                </span>
                <span className="min-w-0 flex-1 break-words">{row.reason}</span>
                <span className="text-xs text-neutral-500">
                  tồn sau {row.quantityAfter} · {row.createdBy ?? '—'} · {formatDateTime(row.createdAt)}
                </span>
              </li>
            ))}
          </ul>
        )}
        {history && history.totalElements > HISTORY_SIZE && (
          <div className="flex items-center gap-3 text-sm">
            <button
              type="button"
              className="min-h-[44px] rounded-md border border-neutral-300 px-3 disabled:opacity-40"
              disabled={historyPage <= 0}
              onClick={() => setHistoryPage((value) => Math.max(0, value - 1))}
            >
              Trước
            </button>
            <span>Trang {historyPage + 1}/{totalHistoryPages}</span>
            <button
              type="button"
              className="min-h-[44px] rounded-md border border-neutral-300 px-3 disabled:opacity-40"
              disabled={historyPage + 1 >= totalHistoryPages}
              onClick={() => setHistoryPage((value) => value + 1)}
            >
              Sau
            </button>
          </div>
        )}
      </div>
    </div>
  );

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold">Tồn kho</h1>

      <div className="flex flex-wrap items-end gap-3">
        <div className="min-w-[200px] flex-1">
          <Input
            label="Tìm sản phẩm"
            value={keyword}
            onChange={(event) => setKeyword(event.target.value)}
            placeholder="Tên sản phẩm"
          />
        </div>
        <button
          type="button"
          aria-pressed={lowOnly}
          onClick={() => setLowOnly((value) => !value)}
          className={`min-h-[44px] rounded-full border px-4 text-sm ${
            lowOnly ? 'border-neutral-900 bg-neutral-900 text-white' : 'border-neutral-300 hover:bg-neutral-50'
          }`}
        >
          Chỉ hiện sắp hết hoặc hết hàng
        </button>
      </div>

      <p className="flex flex-wrap gap-4 text-xs text-neutral-500">
        <span><span className="mr-1 inline-block h-2 w-2 rounded-full bg-amber-500" />Sắp hết (dưới {LOW_STOCK})</span>
        <span><span className="mr-1 inline-block h-2 w-2 rounded-full bg-red-500" />Hết hàng</span>
      </p>

      {searchError && <p role="alert" className="text-sm text-red-600">{searchError}</p>}
      {searching && <Skeleton className="h-20 w-full" />}
      {!searching && rows.length === 0 && !searchError && (
        <EmptyState
          title={lowOnly ? 'Không có sản phẩm sắp hết' : 'Không có sản phẩm'}
          description={lowOnly ? 'Tồn kho đang ổn. Tắt bộ lọc để xem tất cả.' : 'Thử từ khóa khác.'}
        />
      )}

      <ul className="divide-y divide-neutral-200 rounded-xl border border-neutral-200">
        {rows.map(({ product, variants }) => {
          const total = product.variants.reduce((sum, variant) => sum + variant.stockQuantity, 0);
          const hasSelected = selected?.product.id === product.id;
          return (
            <li key={product.id} className="flex gap-3 p-3">
              <div className="h-14 w-14 shrink-0 overflow-hidden rounded-lg bg-neutral-100">
                {product.primaryImageUrl && (
                  <img src={product.primaryImageUrl} alt="" loading="lazy" className="h-full w-full object-cover" />
                )}
              </div>
              <div className="min-w-0 flex-1">
                <div className="flex items-baseline justify-between gap-2">
                  <p className="font-medium">{product.name}</p>
                  <span className="whitespace-nowrap text-xs text-neutral-500">Tổng {total}</span>
                </div>
                <p className="mb-2 text-xs text-neutral-500">
                  {[product.categoryName, new Intl.NumberFormat('vi-VN').format(product.basePrice) + 'đ'].filter(Boolean).join(' · ')}
                </p>
                {product.variants.length === 0 ? (
                  <p className="text-sm text-neutral-500">Chưa có biến thể.</p>
                ) : (
                  <div className="flex flex-wrap gap-1.5">
                    {variants.map((variant) => {
                      const active = selected?.variant.id === variant.id;
                      return (
                        <button
                          key={variant.id}
                          type="button"
                          onClick={() => (active ? setSelected(null) : choose(product, variant))}
                          aria-pressed={active}
                          className={`min-h-[36px] rounded-md border px-2.5 text-xs ${stockTone(variant.stockQuantity)} ${
                            active ? 'outline outline-2 outline-offset-1 outline-blue-600' : ''
                          }`}
                        >
                          {variantLabel(variant)} · {variant.stockQuantity}
                        </button>
                      );
                    })}
                  </div>
                )}
                {hasSelected && editor}
              </div>
            </li>
          );
        })}
      </ul>
      <Toast message={toast} />
    </div>
  );
}
