import { useEffect, useState } from 'react';

import {
  getMyVouchers, previewCheckout, serverMessage,
  type CheckoutPreview, type VoucherCardData,
} from '../api/voucherApi';
import { Spinner } from '../components/ui/Feedback';
import { VoucherPicker } from '../components/voucher/VoucherPicker';
import { money } from '../components/voucher/voucherText';

const MESSAGES: Record<string, string> = {
  'Cart is empty': 'Giỏ hàng đang trống.',
  VOUCHER_NOT_CLAIMED: 'Voucher này không còn trong ví của bạn.',
  VOUCHER_EXPIRED: 'Voucher đã hết hạn.',
  VOUCHER_MIN_ORDER_NOT_MET: 'Đơn hàng chưa đạt mức tối thiểu của voucher.',
};

const explain = (error: unknown) =>
  MESSAGES[serverMessage(error)] ?? 'Không tính được đơn hàng. Hãy kiểm tra lại giỏ hàng.';

/** Xem trước đơn hàng và chọn voucher. Nút đặt hàng thuộc phần đặt hàng (D3-5). */
export function CheckoutPage() {
  const [preview, setPreview] = useState<CheckoutPreview | null>(null);
  const [vouchers, setVouchers] = useState<VoucherCardData[]>([]);
  const [busy, setBusy] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    previewCheckout(null)
      .then(setPreview)
      .catch((cause) => setError(explain(cause)))
      .finally(() => setBusy(false));
    getMyVouchers()
      .then(setVouchers)
      .catch(() => setError('Không tải được ví voucher.'));
  }, []);

  const select = async (voucherId: number | null) => {
    setBusy(true);
    setError(null);
    try {
      setPreview(await previewCheckout(voucherId));
    } catch (cause) {
      setError(explain(cause)); // giữ lựa chọn và số tiền đang đúng trước đó
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="mx-auto max-w-2xl space-y-6 p-6">
      <h1 className="text-2xl font-bold">Thanh toán</h1>
      {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
      {busy && !preview && <Spinner />}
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
            selected={preview.voucherId} disabled={busy} onSelect={(voucherId) => void select(voucherId)} />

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
        </>
      )}
    </div>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between">
      <dt className="text-neutral-600">{label}</dt>
      <dd>{value}</dd>
    </div>
  );
}
