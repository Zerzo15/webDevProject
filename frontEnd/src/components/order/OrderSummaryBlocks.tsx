import type { OrderDetail } from '../../api/orderApi';
import { money } from '../voucher/voucherText';
import { Badge } from '../ui/Feedback';
import { PAYMENT_STATUS_LABEL, paymentLabel } from './orderText';

/** Người nhận, thanh toán, mã vận đơn. Dùng chung cho khách và quản trị. */
export function RecipientBlock({ order }: { order: OrderDetail }) {
  return (
    <dl className="grid gap-x-6 gap-y-2 text-sm sm:grid-cols-[auto_1fr]">
      <dt className="text-neutral-500">Người nhận</dt>
      <dd>{order.recipientName} · {order.recipientPhone}</dd>
      <dt className="text-neutral-500">Địa chỉ</dt>
      <dd className="break-words">{order.address}</dd>
      {order.note && (
        <>
          <dt className="text-neutral-500">Ghi chú</dt>
          <dd className="break-words">{order.note}</dd>
        </>
      )}
      <dt className="text-neutral-500">Thanh toán</dt>
      <dd className="flex flex-wrap items-center gap-2">
        {paymentLabel(order.paymentMethod)}
        {order.paymentMethod === 'BANK_TRANSFER' && (
          <Badge color={order.paymentStatus === 'PAID' ? 'green' : 'amber'}>
            {PAYMENT_STATUS_LABEL[order.paymentStatus]}
          </Badge>
        )}
      </dd>
      {order.trackingCode && (
        <>
          <dt className="text-neutral-500">Mã vận đơn</dt>
          <dd className="font-mono">{order.trackingCode}</dd>
        </>
      )}
    </dl>
  );
}

export function OrderLines({ order }: { order: OrderDetail }) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[480px] text-sm">
        <thead className="text-left text-xs uppercase tracking-wide text-neutral-500">
          <tr>
            <th className="py-2 pr-2 font-semibold">Sản phẩm</th>
            <th className="px-2 py-2 text-right font-semibold">Đơn giá</th>
            <th className="px-2 py-2 text-right font-semibold">SL</th>
            <th className="py-2 pl-2 text-right font-semibold">Thành tiền</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-neutral-100">
          {order.items.map((line) => (
            <tr key={`${line.variantId}`}>
              <td className="py-2 pr-2">
                <p className="font-medium">{line.productName}</p>
                <p className="text-xs text-neutral-500">
                  {[line.color, line.size].filter(Boolean).join(' · ') || '—'}
                </p>
              </td>
              <td className="px-2 py-2 text-right">{money(line.unitPrice)}</td>
              <td className="px-2 py-2 text-right">{line.quantity}</td>
              <td className="py-2 pl-2 text-right">{money(line.lineTotal)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function OrderTotals({ order }: { order: OrderDetail }) {
  const row = (label: string, value: string, strong = false) => (
    <div className={`flex justify-between gap-4 ${strong ? 'border-t border-neutral-200 pt-2 text-base font-bold' : ''}`}>
      <dt className={strong ? '' : 'text-neutral-600'}>{label}</dt>
      <dd>{value}</dd>
    </div>
  );
  return (
    <dl className="ml-auto max-w-xs space-y-1 text-sm">
      {row('Tạm tính', money(order.subtotal))}
      {row('Phí vận chuyển', money(order.shippingFee))}
      {order.discountAmount > 0 &&
        row(`Giảm giá${order.voucherCode ? ` (${order.voucherCode})` : ''}`, `−${money(order.discountAmount)}`)}
      {order.shippingDiscount > 0 && row('Giảm phí vận chuyển', `−${money(order.shippingDiscount)}`)}
      {row('Tổng cộng', money(order.total), true)}
    </dl>
  );
}
