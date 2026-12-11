import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import axios from 'axios';
import { Link } from 'react-router-dom';

import { getApiErrorCode } from '../api/errorUtils';
import {
  getPaymentMethods, newIdempotencyKey, placeOrder, type PaymentMethod, type PlacedOrder,
} from '../api/orderApi';
import { normalizePhone } from '../api/validators';
import {
  getMyVouchers, previewCheckout, serverMessage,
  type CheckoutPreview, type VoucherCardData,
} from '../api/voucherApi';
import { useAuth } from '../auth/AuthContext';
import { BankTransferPanel } from '../components/order/BankTransferPanel';
import { Button } from '../components/ui/Button';
import { Spinner } from '../components/ui/Feedback';
import { Input, Textarea } from '../components/ui/FormControls';
import { VoucherPicker } from '../components/voucher/VoucherPicker';
import { money } from '../components/voucher/voucherText';

const MESSAGES: Record<string, string> = {
  'Cart is empty': 'Giỏ hàng đang trống.',
  PRICE_CHANGED: 'Giá đã thay đổi. Hãy xem lại tổng tiền rồi đặt lại.',
  CART_CHANGED: 'Giỏ hàng đã thay đổi. Hãy xem lại các sản phẩm và tổng tiền trước khi đặt lại.',
  VOUCHER_NOT_CLAIMED: 'Voucher này không còn trong ví của bạn.',
  VOUCHER_INACTIVE: 'Voucher đã ngừng áp dụng.',
  VOUCHER_NOT_STARTED: 'Voucher chưa đến ngày áp dụng.',
  VOUCHER_EXPIRED: 'Voucher đã hết hạn.',
  VOUCHER_USAGE_LIMIT_REACHED: 'Voucher đã hết lượt dùng.',
  VOUCHER_MIN_ORDER_NOT_MET: 'Đơn hàng chưa đạt mức tối thiểu của voucher.',
  VOUCHER_SHIPPING_ALREADY_FREE: 'Đơn hàng đã được miễn phí giao hàng, không cần dùng voucher này.',
};

/** Hai lỗi này có câu tiếng Anh kèm id biến thể nên tra theo mã lỗi. */
const CODE_MESSAGES: Record<string, string> = {
  'Insufficient stock': 'Có món không còn đủ hàng. Hãy kiểm tra lại giỏ hàng.',
  'Product unavailable': 'Có sản phẩm đã ngừng bán. Hãy kiểm tra lại giỏ hàng.',
};

const explain = (error: unknown, fallback = 'Không tính được đơn hàng. Hãy kiểm tra lại giỏ hàng.') =>
  MESSAGES[serverMessage(error)] ?? CODE_MESSAGES[getApiErrorCode(error) ?? ''] ?? fallback;

const PHONE = /^(0|\+84)\d{9}$/;

type Shipping = { recipientName: string; phone: string; address: string; note: string };
type FieldErrors = Partial<Record<keyof Shipping, string>>;

function validate(shipping: Shipping): FieldErrors {
  const errors: FieldErrors = {};
  if (!shipping.recipientName.trim()) errors.recipientName = 'Vui lòng nhập tên người nhận.';
  if (!PHONE.test(normalizePhone(shipping.phone))) {
    errors.phone = 'Số di động Việt Nam: 0 hoặc +84, rồi 9 chữ số.';
  }
  if (!shipping.address.trim()) errors.address = 'Vui lòng nhập địa chỉ giao hàng.';
  return errors;
}

type StoredCheckoutKey = { key: string; fingerprint: string };

// RequireAuth chỉ render CheckoutPage sau khi tải xong user nên user.id luôn có giá trị
const checkoutKeyStorage = (userId: number | undefined) => `welo:checkout-key:${userId ?? 'anon'}`;

function readStoredCheckoutKey(userId: number | undefined): StoredCheckoutKey | null {
  try {
    const raw = sessionStorage.getItem(checkoutKeyStorage(userId));
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<StoredCheckoutKey>;
    if (typeof parsed.key === 'string' && typeof parsed.fingerprint === 'string') {
      return { key: parsed.key, fingerprint: parsed.fingerprint };
    }
    return null;
  } catch {
    return null;
  }
}

/** Chỉ dùng lại idempotency key khi fingerprint giỏ hàng trùng khớp; đổi giỏ thì tạo key mới. */
function resolveIdempotencyKey(userId: number | undefined, fingerprint: string): string {
  const saved = readStoredCheckoutKey(userId);
  if (saved && saved.fingerprint === fingerprint) {
    return saved.key;
  }
  const created = newIdempotencyKey();
  try {
    sessionStorage.setItem(checkoutKeyStorage(userId), JSON.stringify({ key: created, fingerprint }));
  } catch {
    // ignore storage access issues
  }
  return created;
}

function clearIdempotencyKey(userId: number | undefined): void {
  try {
    sessionStorage.removeItem(checkoutKeyStorage(userId));
  } catch {
    // ignore storage access issues
  }
}

const isUncertainNetworkError = (cause: unknown): boolean =>
  !axios.isAxiosError(cause)
  || !cause.response
  || cause.response.status === 408
  || cause.response.status >= 500;

/** Xem trước đơn, chọn voucher, chọn cách thanh toán và đặt hàng. */
export function CheckoutPage() {
  const { user } = useAuth();
  const [preview, setPreview] = useState<CheckoutPreview | null>(null);
  const [vouchers, setVouchers] = useState<VoucherCardData[]>([]);
  const [busy, setBusy] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [shipping, setShipping] = useState<Shipping>({
    recipientName: user?.fullName ?? '',
    phone: user?.phone ?? '',
    address: '',
    note: '',
  });
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [placing, setPlacing] = useState(false);
  const [uncertainSubmission, setUncertainSubmission] = useState(false);
  const [placed, setPlaced] = useState<PlacedOrder | null>(null);
  const [methods, setMethods] = useState<PaymentMethod[]>(['COD']);
  const [method, setMethod] = useState<PaymentMethod>('COD');
  // Chặn cú bấm thứ hai đến trước khi nút kịp bị khóa
  const sending = useRef(false);
  const hasPendingKey = useMemo(() => readStoredCheckoutKey(user?.id) !== null, [user?.id]);

  const loadVouchers = useCallback(
    () => getMyVouchers()
      .then(setVouchers)
      .catch(() => setError('Không tải được ví voucher.')),
    [],
  );

  useEffect(() => {
    previewCheckout(null)
      .then(setPreview)
      .catch((cause) => setError(explain(cause)))
      .finally(() => setBusy(false));
    void loadVouchers();
    // Lỗi thì chỉ còn COD
    getPaymentMethods().then(setMethods).catch(() => undefined);
  }, [loadVouchers]);

  const select = async (voucherId: number | null) => {
    setBusy(true);
    setError(null);
    setUncertainSubmission(false);
    try {
      setPreview(await previewCheckout(voucherId));
    } catch (cause) {
      setError(explain(cause)); // giữ lựa chọn và số tiền đang đúng trước đó
    } finally {
      setBusy(false);
    }
  };

  /** Đặt hàng bị từ chối: tính lại để khách thấy đúng số hiện tại trước khi bấm tiếp. */
  const refreshPreview = async (voucherId: number | null) => {
    try {
      setPreview(await previewCheckout(voucherId));
    } catch {
      try {
        setPreview(await previewCheckout(null)); // voucher hỏng thì bỏ voucher
      } catch {
        setPreview(null); // giỏ không còn mua được
      }
    }
    await loadVouchers();
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!preview || sending.current) return;
    const errors = validate(shipping);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    sending.current = true;
    setPlacing(true);
    setError(null);
    const idempotencyKey = resolveIdempotencyKey(user?.id, preview.cartFingerprint);
    try {
      const order = await placeOrder({
        recipientName: shipping.recipientName.trim(),
        phone: normalizePhone(shipping.phone),
        address: shipping.address.trim(),
        note: shipping.note.trim() || null,
        voucherId: preview.voucherId,
        expectedTotal: preview.total,
        cartFingerprint: preview.cartFingerprint,
        paymentMethod: method,
      }, idempotencyKey);
      clearIdempotencyKey(user?.id);
      setUncertainSubmission(false);
      setPlaced(order);
      window.dispatchEvent(new Event('cart:changed'));
    } catch (cause) {
      if (isUncertainNetworkError(cause)) {
        // Không gọi refreshPreview: nếu server đã tạo đơn và xóa giỏ, tải lại preview sẽ làm mất nút xác minh
        setUncertainSubmission(true);
        setError('Mất kết nối trong khi đặt hàng. Hãy bấm "Kiểm tra & thử lại" để xác minh — hệ thống sẽ không tạo đơn trùng.');
      } else {
        setUncertainSubmission(false);
        setError(explain(cause, 'Chưa đặt được hàng. Hãy thử lại.'));
        await refreshPreview(preview.voucherId);
      }
    } finally {
      sending.current = false;
      setPlacing(false);
    }
  };

  const field = (name: keyof Shipping) => ({
    'aria-label': FIELD_LABELS[name],
    label: FIELD_LABELS[name],
    value: shipping[name],
    error: fieldErrors[name],
    disabled: placing,
    onChange: (event: { target: { value: string } }) => {
      setShipping((current) => ({ ...current, [name]: event.target.value }));
      setFieldErrors((current) => ({ ...current, [name]: undefined }));
    },
  });

  if (placed) {
    const transfer = placed.paymentMethod === 'BANK_TRANSFER';
    return (
      <div className="mx-auto max-w-2xl space-y-4 p-4 sm:p-6">
        <h1 className="text-2xl font-bold">{transfer ? 'Thanh toán chuyển khoản' : 'Đặt hàng thành công'}</h1>
        <p>Mã đơn của bạn là <strong>#{placed.id}</strong>.</p>
        {transfer ? (
          <BankTransferPanel orderId={placed.id} />
        ) : (
          <p className="text-sm text-neutral-600">
            Thanh toán {money(placed.total)} khi nhận hàng. Giao đến {placed.recipientName}, {placed.address}.
          </p>
        )}
        <div className="flex flex-wrap gap-x-6">
          <Link to={`/orders/${placed.id}`} className="inline-flex min-h-[44px] items-center underline">
            Xem đơn hàng
          </Link>
          <Link to="/products" className="inline-flex min-h-[44px] items-center underline">
            Tiếp tục mua sắm
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6 p-4 sm:p-6">
      <h1 className="text-2xl font-bold">Thanh toán</h1>
      {!preview && error && <p role="alert" className="text-sm text-red-600">{error}</p>}
      {busy && !preview && <Spinner />}
      {!busy && !preview && (
        <div className="space-y-2">
          {hasPendingKey && (
            <p className="text-sm text-neutral-600">
              Nếu bạn vừa bấm đặt hàng trước khi tải lại trang, đơn hàng có thể đã được tạo.
            </p>
          )}
          <div className="flex flex-wrap gap-x-6">
            <Link to="/orders" className="inline-flex min-h-[44px] items-center underline">Xem đơn hàng của tôi</Link>
            <Link to="/cart" className="inline-flex min-h-[44px] items-center underline">Về giỏ hàng</Link>
          </div>
        </div>
      )}
      {preview && (
        <>
          <ul className="divide-y divide-neutral-200 border-y border-neutral-200">
            {preview.items.map((item) => (
              <li key={item.variantId} className="flex justify-between gap-4 py-3 text-sm">
                <span>{item.productName} ({item.size}, {item.color}) × {item.quantity}</span>
                <span className="shrink-0">{money(item.lineTotal)}</span>
              </li>
            ))}
          </ul>

          <VoucherPicker vouchers={vouchers} subtotal={preview.subtotal}
            selected={preview.voucherId} disabled={busy || placing} onSelect={(voucherId) => void select(voucherId)} />

          <dl className="space-y-1 text-sm">
            <Row label="Tiền hàng" value={money(preview.subtotal)} />
            <Row label="Phí vận chuyển" value={money(preview.shippingFee)} />
            {preview.discountAmount > 0 && <Row label="Giảm giá" value={`-${money(preview.discountAmount)}`} />}
            {preview.shippingDiscount > 0 && <Row label="Giảm phí ship" value={`-${money(preview.shippingDiscount)}`} />}
            <div className="flex justify-between border-t border-neutral-300 pt-2 text-base font-bold">
              <dt>Tổng cộng</dt>
              <dd>{money(preview.total)}</dd>
            </div>
          </dl>

          <form className="space-y-4" noValidate onSubmit={(event) => void submit(event)}>
            <h2 className="text-lg font-bold">Thông tin giao hàng</h2>
            <Input {...field('recipientName')} maxLength={100} autoComplete="name" />
            <Input {...field('phone')} type="tel" autoComplete="tel" />
            <Textarea {...field('address')} maxLength={500} autoComplete="street-address" />
            <Textarea {...field('note')} maxLength={500} />
            {methods.length > 1 && (
              <fieldset className="space-y-2">
                <legend className="text-lg font-bold">Cách thanh toán</legend>
                {methods.map((value) => (
                  <label
                    key={value}
                    className={`flex min-h-[44px] cursor-pointer items-center gap-3 rounded-lg border p-3 text-sm ${
                      method === value ? 'border-neutral-900' : 'border-neutral-300'
                    }`}
                  >
                    <input
                      type="radio"
                      name="paymentMethod"
                      value={value}
                      checked={method === value}
                      disabled={placing}
                      onChange={() => setMethod(value)}
                    />
                    {value === 'COD' ? 'Thanh toán khi nhận hàng (COD)' : 'Chuyển khoản ngân hàng (quét mã QR)'}
                  </label>
                ))}
              </fieldset>
            )}
            {/* Đặt cạnh nút: khách đang ở cuối trang vẫn thấy vì sao đơn bị từ chối */}
            {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
            <Button type="submit" className="w-full" disabled={busy || placing}>
              {placing
                ? (uncertainSubmission ? 'Đang kiểm tra đơn hàng…' : 'Đang đặt hàng…')
                : uncertainSubmission
                  ? 'Kiểm tra & thử lại'
                  : method === 'BANK_TRANSFER'
                    ? `Đặt hàng và lấy mã QR (${money(preview.total)})`
                    : `Đặt hàng (${money(preview.total)})`}
            </Button>
          </form>
        </>
      )}
    </div>
  );
}

const FIELD_LABELS: Record<keyof Shipping, string> = {
  recipientName: 'Người nhận',
  phone: 'Số điện thoại',
  address: 'Địa chỉ',
  note: 'Ghi chú (không bắt buộc)',
};

function Row({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between">
      <dt className="text-neutral-600">{label}</dt>
      <dd>{value}</dd>
    </div>
  );
}
