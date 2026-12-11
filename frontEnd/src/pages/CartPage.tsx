import { useCallback, useEffect, useState } from 'react';
import { Minus, Plus, Trash2 } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

import { getCart, removeCartItem, subscribeCartChanged, updateCartItem, type Cart, type CartItem } from '../api/cartApi';
import { getApiErrorCode } from '../api/errorUtils';
import { Button } from '../components/ui/Button';
import { Badge, EmptyState, Spinner } from '../components/ui/Feedback';
import { ConfirmDialog } from '../components/ui/Modal';
import { money } from '../components/voucher/voucherText';

const MESSAGES: Record<string, string> = {
  'Insufficient stock': 'Kho không còn đủ số lượng bạn chọn.',
  'Product unavailable': 'Sản phẩm này đã ngừng bán.',
};

export function CartPage() {
  const navigate = useNavigate();
  const [cart, setCart] = useState<Cart | null>(null);
  const [busy, setBusy] = useState(false);
  const [loadFailed, setLoadFailed] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [removing, setRemoving] = useState<CartItem | null>(null);

  const load = useCallback(
    () => getCart()
      .then((data) => {
        setCart(data);
        setLoadFailed(false);
      })
      .catch(() => setLoadFailed(true)),
    [],
  );

  useEffect(() => {
    void load();
    const unsubscribe = subscribeCartChanged(() => void load());
    const onFocus = () => void load();
    window.addEventListener('focus', onFocus);
    return () => {
      unsubscribe();
      window.removeEventListener('focus', onFocus);
    };
  }, [load]);

  /** Mọi thao tác đều trả về giỏ mới; lỗi thì tải lại để thấy đúng tồn kho hiện tại. */
  const change = async (action: () => Promise<Cart>) => {
    setBusy(true);
    setError(null);
    try {
      setCart(await action());
    } catch (cause) {
      setError(MESSAGES[getApiErrorCode(cause) ?? ''] ?? 'Không cập nhật được giỏ hàng.');
      await load();
    } finally {
      setBusy(false);
    }
  };

  const confirmRemove = async () => {
    if (!removing) return;
    await change(() => removeCartItem(removing.id));
    setRemoving(null);
  };

  const blocked = cart?.items.some((item) => item.status !== 'AVAILABLE') ?? false;

  return (
    <div className="mx-auto max-w-2xl space-y-4 p-4 sm:p-6">
      <h1 className="text-2xl font-bold">Giỏ hàng</h1>
      {error && <p role="alert" className="text-sm text-red-600">{error}</p>}

      {loadFailed && (
        <div role="alert" className="flex flex-wrap items-center gap-3 text-sm text-red-600">
          Không tải được giỏ hàng.
          <Button variant="secondary" onClick={() => void load()}>Thử lại</Button>
        </div>
      )}
      {cart === null && !loadFailed && <Spinner />}

      {cart?.items.length === 0 && (
        <EmptyState
          title="Giỏ hàng đang trống"
          description="Hãy chọn thêm sản phẩm rồi quay lại."
          actionLabel="Xem sản phẩm"
          onAction={() => navigate('/products')}
        />
      )}

      {cart && cart.items.length > 0 && (
        <>
          <ul className="divide-y divide-neutral-200 border-y border-neutral-200">
            {cart.items.map((item) => (
              <CartLine
                key={item.id}
                item={item}
                busy={busy}
                onQuantity={(quantity) => void change(() => updateCartItem(item.id, quantity))}
                onRemove={() => setRemoving(item)}
              />
            ))}
          </ul>

          <div className="flex justify-between text-base font-bold">
            <span>Tạm tính</span>
            <span>{money(cart.subtotal)}</span>
          </div>
          {blocked && (
            <p className="text-sm text-amber-700">
              Hãy chỉnh hoặc xóa các món không mua được trước khi thanh toán.
            </p>
          )}
          <Button className="w-full" disabled={busy || blocked} onClick={() => navigate('/checkout')}>
            Thanh toán
          </Button>
        </>
      )}

      <ConfirmDialog
        open={removing !== null}
        onClose={() => setRemoving(null)}
        onConfirm={() => void confirmRemove()}
        title="Xóa khỏi giỏ?"
        message={removing ? `${removing.productName} (${removing.size}, ${removing.color})` : ''}
        confirmText="Xóa"
        isLoading={busy}
      />
    </div>
  );
}

function CartLine({ item, busy, onQuantity, onRemove }: {
  item: CartItem;
  busy: boolean;
  onQuantity: (quantity: number) => void;
  onRemove: () => void;
}) {
  const gone = item.status === 'OUT_OF_STOCK' || item.status === 'DISCONTINUED';
  const name = `${item.productName} (${item.size}, ${item.color})`;

  return (
    <li className="flex flex-col gap-3 py-4 sm:flex-row sm:items-center sm:justify-between">
      <div className="space-y-1">
        <p className={`font-semibold ${gone ? 'text-neutral-400' : ''}`}>{name}</p>
        <p className="text-sm text-neutral-500">{money(item.unitPrice)}</p>
        {item.status === 'OUT_OF_STOCK' && <Badge color="red">Hết hàng</Badge>}
        {item.status === 'DISCONTINUED' && <Badge color="gray">Ngừng bán</Badge>}
        {item.status === 'INSUFFICIENT_STOCK' && (
          <div className="flex flex-wrap items-center gap-2">
            <Badge color="amber">Chỉ còn {item.maxQuantity}</Badge>
            <Button variant="ghost" disabled={busy} onClick={() => onQuantity(item.maxQuantity)}>
              Chỉnh về {item.maxQuantity}
            </Button>
          </div>
        )}
      </div>

      <div className={`flex items-center gap-4 sm:justify-end ${gone ? 'justify-end' : 'justify-between'}`}>
        {!gone && (
          <div className="flex items-center">
            <Button
              variant="secondary"
              aria-label={`Giảm số lượng ${name}`}
              disabled={busy || item.quantity <= 1}
              onClick={() => onQuantity(item.quantity - 1)}
            >
              <Minus className="h-4 w-4" />
            </Button>
            <span className="w-10 text-center" aria-live="polite">{item.quantity}</span>
            <Button
              variant="secondary"
              aria-label={`Tăng số lượng ${name}`}
              disabled={busy || !item.canIncrease}
              onClick={() => onQuantity(item.quantity + 1)}
            >
              <Plus className="h-4 w-4" />
            </Button>
          </div>
        )}
        {!gone && <span className="min-w-24 text-right text-sm font-medium">{money(item.lineTotal)}</span>}
        <Button variant="ghost" aria-label={`Xóa ${name}`} disabled={busy} onClick={onRemove}>
          <Trash2 className="h-4 w-4" />
        </Button>
      </div>
    </li>
  );
}
