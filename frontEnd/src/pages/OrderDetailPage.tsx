import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import { Link, useParams, useSearchParams } from 'react-router-dom';

import { getApiErrorMessage } from '../api/errorUtils';
import {
  cancelMyOrder,
  confirmOrderReceived,
  getCancelReasons,
  getMyOrder,
  type OrderDetail,
} from '../api/orderApi';
import { OrderLines, OrderTotals, RecipientBlock } from '../components/order/OrderSummaryBlocks';
import { OrderTimeline } from '../components/order/OrderTimeline';
import { STATUS_COLOR, STATUS_LABEL, formatDateTime, reasonLabel } from '../components/order/orderText';
import { BankTransferPanel } from '../components/order/BankTransferPanel';
import { OrderProgress } from '../components/order/OrderProgress';
import { Button } from '../components/ui/Button';
import { Badge, EmptyState, Spinner } from '../components/ui/Feedback';
import { Select, Textarea } from '../components/ui/FormControls';
import { Modal } from '../components/ui/Modal';

const NOTE_REQUIRED = 'OTHER';
const MAX_NOTE = 200;

export function OrderDetailPage() {
  const { id } = useParams();
  const orderId = Number(id);
  const [searchParams] = useSearchParams();
  const paymentResult = searchParams.get('payment'); // success | error | cancel, do SePay chuyển về
  const [order, setOrder] = useState<OrderDetail | null>(null);
  const [notFound, setNotFound] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  const [cancelOpen, setCancelOpen] = useState(false);
  const [reasons, setReasons] = useState<string[]>([]);
  const [reasonCode, setReasonCode] = useState('');
  const [note, setNote] = useState('');
  const [formError, setFormError] = useState<string | null>(null);

  const load = useCallback(async () => {
    if (!Number.isInteger(orderId) || orderId <= 0) {
      setNotFound(true);
      return;
    }
    try {
      setOrder(await getMyOrder(orderId));
      setLoadError(null);
    } catch (cause) {
      // Đơn của người khác cũng trả 404 để không lộ đơn có tồn tại hay không.
      if (axios.isAxiosError(cause) && cause.response?.status === 404) {
        setNotFound(true);
      } else {
        setLoadError(getApiErrorMessage(cause, 'Không tải được đơn hàng.'));
      }
    }
  }, [orderId]);

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect -- tải dữ liệu khi vào trang
    void load();
  }, [load]);

  const openCancel = async () => {
    setActionError(null);
    setFormError(null);
    setReasonCode('');
    setNote('');
    setCancelOpen(true);
    if (reasons.length === 0) {
      try {
        setReasons(await getCancelReasons());
      } catch (cause) {
        setFormError(getApiErrorMessage(cause, 'Không tải được danh sách lý do.'));
      }
    }
  };

  const submitCancel = async () => {
    if (!order) return;
    if (!reasonCode) {
      setFormError('Vui lòng chọn lý do hủy.');
      return;
    }
    if (reasonCode === NOTE_REQUIRED && note.trim() === '') {
      setFormError('Vui lòng nhập ghi chú khi chọn "Lý do khác".');
      return;
    }
    setBusy(true);
    setFormError(null);
    try {
      setOrder(await cancelMyOrder(order.id, reasonCode, note.trim() || null));
      setCancelOpen(false);
    } catch (cause) {
      setFormError(getApiErrorMessage(cause, 'Không hủy được đơn hàng.'));
      await load();
    } finally {
      setBusy(false);
    }
  };

  const received = async () => {
    if (!order) return;
    setBusy(true);
    setActionError(null);
    try {
      setOrder(await confirmOrderReceived(order.id));
    } catch (cause) {
      setActionError(getApiErrorMessage(cause, 'Không xác nhận được. Vui lòng thử lại.'));
      await load();
    } finally {
      setBusy(false);
    }
  };

  if (notFound) {
    return (
      <div className="mx-auto max-w-3xl p-4 sm:p-6">
        <EmptyState title="Không tìm thấy đơn hàng" description="Đơn này không tồn tại hoặc không phải của bạn." />
        <Link to="/orders" className="mt-4 inline-flex min-h-[44px] items-center underline">Về danh sách đơn</Link>
      </div>
    );
  }
  if (loadError) {
    return (
      <div role="alert" className="mx-auto max-w-3xl space-y-3 p-4 text-sm text-red-600 sm:p-6">
        {loadError}
        <div><Button variant="secondary" onClick={() => void load()}>Thử lại</Button></div>
      </div>
    );
  }
  if (!order) {
    return <div className="grid place-items-center p-10"><Spinner /></div>;
  }

  const canCancel = order.status === 'PENDING_CONFIRMATION' || order.status === 'AWAITING_PICKUP' || order.status === 'SHIPPING';
  const isShipping = order.status === 'SHIPPING';

  return (
    <div className="mx-auto max-w-3xl space-y-6 p-4 sm:p-6">
      <div>
        <Link to="/orders" className="inline-flex min-h-[44px] items-center text-sm underline">← Đơn hàng của tôi</Link>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold">Đơn #{order.id}</h1>
          <Badge color={STATUS_COLOR[order.status]}>{STATUS_LABEL[order.status]}</Badge>
        </div>
        <p className="text-sm text-neutral-500">Đặt lúc {formatDateTime(order.createdAt)}</p>
      </div>

      <OrderProgress status={order.status} />

      {paymentResult === 'success' && (
        <p role="status" className="border border-emerald-300 bg-emerald-50 p-3 text-sm text-emerald-900">
          Đã nhận kết quả từ SePay. Hệ thống đang xác nhận thanh toán, trạng thái sẽ tự cập nhật bên dưới.
        </p>
      )}
      {(paymentResult === 'error' || paymentResult === 'cancel') && (
        <p role="alert" className="border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900">
          {paymentResult === 'cancel' ? 'Bạn đã hủy thanh toán.' : 'Thanh toán không thành công.'} Bạn có thể thử lại bên dưới.
        </p>
      )}

      {order.paymentMethod === 'BANK_TRANSFER' && order.status !== 'CANCELLED' && order.status !== 'RETURNING' && (
        <section className="space-y-3">
          <h2 className="text-lg font-semibold">Thanh toán</h2>
          <BankTransferPanel orderId={order.id} />
        </section>
      )}

      {actionError && <p role="alert" className="text-sm text-red-600">{actionError}</p>}

      {(canCancel || order.status === 'DELIVERED') && (
        <div className="flex flex-wrap gap-3">
          {order.status === 'DELIVERED' && (
            <Button onClick={() => void received()} isLoading={busy}>Đã nhận hàng</Button>
          )}
          {canCancel && (
            <Button variant="secondary" onClick={() => void openCancel()} disabled={busy}>
              {isShipping ? 'Hủy và hoàn hàng' : 'Hủy đơn'}
            </Button>
          )}
        </div>
      )}
      {order.status === 'RETURNING' && (
        <p className="border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900">
          Hàng đang được hoàn về shop. Đơn sẽ chuyển sang "Đã hủy" khi shop nhận lại hàng.
        </p>
      )}

      <section className="space-y-3">
        <h2 className="text-lg font-semibold">Giao hàng</h2>
        <RecipientBlock order={order} />
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-semibold">Sản phẩm</h2>
        <OrderLines order={order} />
        <OrderTotals order={order} />
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-semibold">Lịch sử đơn hàng</h2>
        <OrderTimeline history={order.history} />
      </section>

      <Modal open={cancelOpen} onClose={() => !busy && setCancelOpen(false)} title={isShipping ? 'Hủy và hoàn hàng' : 'Hủy đơn hàng'}>
        <div className="space-y-4">
          {order.voucherCode && (
            <p role="alert" className="border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900">
              Đơn này dùng voucher <strong>{order.voucherCode}</strong>. Nếu bạn tự hủy, voucher sẽ <strong>không được trả lại</strong> vào ví.
            </p>
          )}
          {isShipping && (
            <p className="text-sm text-neutral-700">
              Đơn đang giao. Hủy bây giờ nghĩa là hàng sẽ được hoàn về shop; đơn chỉ chuyển sang "Đã hủy" khi shop nhận lại hàng.
            </p>
          )}
          <Select label="Lý do hủy" value={reasonCode} onChange={(event) => setReasonCode(event.target.value)}>
            <option value="">— Chọn lý do —</option>
            {reasons.map((code) => (
              <option key={code} value={code}>{reasonLabel(code)}</option>
            ))}
          </Select>
          <Textarea
            label={reasonCode === NOTE_REQUIRED ? 'Ghi chú (bắt buộc)' : 'Ghi chú (không bắt buộc)'}
            value={note}
            maxLength={MAX_NOTE}
            onChange={(event) => setNote(event.target.value)}
          />
          {formError && <p role="alert" className="text-sm text-red-600">{formError}</p>}
          <div className="flex justify-end gap-3">
            <Button variant="secondary" onClick={() => setCancelOpen(false)} disabled={busy}>Giữ đơn</Button>
            <Button variant="danger" onClick={() => void submitCancel()} isLoading={busy}>Xác nhận hủy</Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
