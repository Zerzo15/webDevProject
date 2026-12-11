import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import { Link, useParams } from 'react-router-dom';

import { getApiErrorMessage } from '../../api/errorUtils';
import {
  confirmPayment,
  getAdminOrder,
  getCancelReasons,
  receiveReturnedOrder,
  transitionOrder,
  type AdminOrderDetail,
  type OrderDetail,
  type TransitionBody,
} from '../../api/orderApi';
import { OrderLines, OrderTotals, RecipientBlock } from '../../components/order/OrderSummaryBlocks';
import { money } from '../../components/voucher/voucherText';
import { OrderTimeline } from '../../components/order/OrderTimeline';
import { STATUS_COLOR, STATUS_LABEL, formatDateTime, reasonLabel } from '../../components/order/orderText';
import { Button } from '../../components/ui/Button';
import { Badge, EmptyState, Spinner } from '../../components/ui/Feedback';
import { Input, Select, Textarea } from '../../components/ui/FormControls';
import { ConfirmDialog, Modal } from '../../components/ui/Modal';

const NOTE_REQUIRED = 'SHOP_OTHER';
const MAX_NOTE = 200;
const MAX_TRACKING = 100;

type Action = 'confirm' | 'ship' | 'delivered' | 'cancel' | 'failed' | 'receiveReturn';

export function StaffOrderDetailPage() {
  const { id } = useParams();
  const orderId = Number(id);
  const [detail, setDetail] = useState<AdminOrderDetail | null>(null);
  const [notFound, setNotFound] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [action, setAction] = useState<Action | null>(null);
  const [trackingCode, setTrackingCode] = useState('');
  const [reasons, setReasons] = useState<string[]>([]);
  const [reasonCode, setReasonCode] = useState('');
  const [note, setNote] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [payOpen, setPayOpen] = useState(false);

  const load = useCallback(async () => {
    if (!Number.isInteger(orderId) || orderId <= 0) {
      setNotFound(true);
      return;
    }
    try {
      setDetail(await getAdminOrder(orderId));
      setLoadError(null);
    } catch (cause) {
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

  /** Nhân viên đã thấy tiền chuyển khoản vào tài khoản. */
  const markPaid = async () => {
    setBusy(true);
    setError(null);
    try {
      const order = await confirmPayment(orderId);
      setDetail((current) => (current ? { ...current, order } : current));
      setPayOpen(false);
    } catch (cause) {
      setPayOpen(false);
      setError(getApiErrorMessage(cause, 'Không xác nhận được thanh toán.'));
    } finally {
      setBusy(false);
    }
  };

  const open = async (next: Action) => {
    setError(null);
    setFormError(null);
    setTrackingCode('');
    setReasonCode('');
    setNote('');
    setAction(next);
    if ((next === 'cancel' || next === 'failed') && reasons.length === 0) {
      try {
        setReasons(await getCancelReasons());
      } catch (cause) {
        setFormError(getApiErrorMessage(cause, 'Không tải được danh sách lý do.'));
      }
    }
  };

  const run = async (request: () => Promise<OrderDetail>) => {
    setBusy(true);
    setFormError(null);
    setError(null);
    try {
      const updated = await request();
      setDetail((current) => (current ? { ...current, order: updated } : current));
      setAction(null);
      // Lịch sử của API quản trị có người thao tác; tải lại để có đủ dữ liệu.
      await load();
    } catch (cause) {
      const message = getApiErrorMessage(cause, 'Không thực hiện được thao tác này.');
      if (action === 'confirm' || action === 'delivered' || action === 'receiveReturn') {
        setError(message);
        setAction(null);
      } else {
        setFormError(message);
      }
      await load();
    } finally {
      setBusy(false);
    }
  };

  const submit = () => {
    if (!detail) return;
    const orderNo = detail.order.id;
    const send = (body: TransitionBody) => run(() => transitionOrder(orderNo, body));

    if (action === 'confirm') return send({ to: 'AWAITING_PICKUP' });
    if (action === 'delivered') return send({ to: 'DELIVERED' });
    if (action === 'receiveReturn') return run(() => receiveReturnedOrder(orderNo));
    if (action === 'ship') {
      const code = trackingCode.trim();
      if (!code) return setFormError('Vui lòng nhập mã vận đơn.');
      if (code.length > MAX_TRACKING) return setFormError(`Mã vận đơn tối đa ${MAX_TRACKING} ký tự.`);
      return send({ to: 'SHIPPING', trackingCode: code });
    }
    // cancel | failed
    if (!reasonCode) return setFormError('Vui lòng chọn lý do.');
    if (reasonCode === NOTE_REQUIRED && note.trim() === '') {
      return setFormError('Vui lòng nhập ghi chú khi chọn lý do khác.');
    }
    return send({
      to: action === 'failed' ? 'RETURNING' : 'CANCELLED',
      reasonCode,
      note: note.trim() || undefined,
    });
  };

  if (notFound) {
    return (
      <div className="space-y-3">
        <EmptyState title="Không tìm thấy đơn hàng" description="Đơn này không tồn tại." />
        <Link to="/staff/orders" className="inline-flex min-h-[44px] items-center underline">Về danh sách đơn</Link>
      </div>
    );
  }
  if (loadError) {
    return (
      <div role="alert" className="space-y-3 text-sm text-red-600">
        {loadError}
        <div><Button variant="secondary" onClick={() => void load()}>Thử lại</Button></div>
      </div>
    );
  }
  if (!detail) {
    return <div className="grid place-items-center p-10"><Spinner /></div>;
  }

  const order = detail.order;
  const status = order.status;
  const hasReasonForm = action === 'cancel' || action === 'failed';

  return (
    <div className="space-y-6">
      <div>
        <Link to="/staff/orders" className="inline-flex min-h-[44px] items-center text-sm underline">← Danh sách đơn</Link>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold">Đơn #{order.id}</h1>
          <Badge color={STATUS_COLOR[status]}>{STATUS_LABEL[status]}</Badge>
        </div>
        <p className="text-sm text-neutral-500">
          {detail.customerEmail} · đặt lúc {formatDateTime(order.createdAt)}
        </p>
      </div>

      {error && <p role="alert" className="text-sm text-red-600">{error}</p>}

      {order.paymentMethod === 'BANK_TRANSFER' && order.paymentStatus === 'UNPAID'
        && status !== 'CANCELLED' && status !== 'RETURNING' && (
        <section className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-300 bg-amber-50 p-4">
          <div className="text-sm text-amber-900">
            <p className="font-semibold">Chờ khách chuyển khoản {money(order.total)}</p>
            <p>
              Nội dung chuyển khoản: <span className="font-mono">WELO{order.id}</span>.
              Chỉ bấm khi bạn đã thấy tiền vào tài khoản.
            </p>
          </div>
          <Button onClick={() => setPayOpen(true)} disabled={busy}>Đã nhận tiền</Button>
        </section>
      )}

      <div className="flex flex-wrap gap-3">
        {status === 'PENDING_CONFIRMATION' && (
          <Button onClick={() => void open('confirm')} disabled={busy}>Xác nhận đơn</Button>
        )}
        {status === 'AWAITING_PICKUP' && (
          <Button onClick={() => void open('ship')} disabled={busy}>Giao hàng</Button>
        )}
        {status === 'SHIPPING' && (
          <>
            <Button onClick={() => void open('delivered')} disabled={busy}>Đã giao</Button>
            <Button variant="secondary" onClick={() => void open('failed')} disabled={busy}>Giao thất bại</Button>
          </>
        )}
        {status === 'RETURNING' && (
          <Button onClick={() => void open('receiveReturn')} disabled={busy}>Đã nhận hàng hoàn</Button>
        )}
        {(status === 'PENDING_CONFIRMATION' || status === 'AWAITING_PICKUP') && (
          <Button variant="danger" onClick={() => void open('cancel')} disabled={busy}>Hủy đơn</Button>
        )}
        {(status === 'DELIVERED' || status === 'COMPLETED' || status === 'CANCELLED') && (
          <p className="text-sm text-neutral-500">Đơn ở trạng thái cuối, không còn thao tác nào.</p>
        )}
      </div>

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

      <ConfirmDialog
        open={payOpen}
        onClose={() => setPayOpen(false)}
        onConfirm={() => void markPaid()}
        title="Đã nhận tiền chuyển khoản?"
        message={`Xác nhận shop đã nhận ${money(order.total)} cho đơn #${order.id}. Khách sẽ thấy dấu tích xanh "Thanh toán thành công".`}
        confirmText="Đã nhận tiền"
        confirmVariant="primary"
        isLoading={busy}
      />

      <ConfirmDialog
        open={action === 'confirm'}
        onClose={() => setAction(null)}
        onConfirm={submit}
        isLoading={busy}
        title="Xác nhận đơn hàng?"
        message="Đơn chuyển sang 'Chờ lấy hàng'."
      />
      <ConfirmDialog
        open={action === 'delivered'}
        onClose={() => setAction(null)}
        onConfirm={submit}
        isLoading={busy}
        title="Đã giao thành công?"
        message="Đơn chuyển sang 'Đã giao'. Khách sẽ bấm 'Đã nhận hàng' để hoàn tất."
      />
      <ConfirmDialog
        open={action === 'receiveReturn'}
        onClose={() => setAction(null)}
        onConfirm={submit}
        isLoading={busy}
        title="Đã nhận lại hàng hoàn?"
        message="Đơn chuyển sang 'Đã hủy', kho được cộng lại. Chỉ xác nhận khi hàng đã thực sự về shop."
        confirmText="Đã nhận"
      />

      <Modal open={action === 'ship'} onClose={() => !busy && setAction(null)} title="Giao hàng">
        <div className="space-y-4">
          <Input
            label="Mã vận đơn"
            value={trackingCode}
            maxLength={MAX_TRACKING}
            onChange={(event) => setTrackingCode(event.target.value)}
          />
          {formError && <p role="alert" className="text-sm text-red-600">{formError}</p>}
          <div className="flex justify-end gap-3">
            <Button variant="secondary" onClick={() => setAction(null)} disabled={busy}>Đóng</Button>
            <Button onClick={submit} isLoading={busy}>Giao hàng</Button>
          </div>
        </div>
      </Modal>

      <Modal
        open={hasReasonForm}
        onClose={() => !busy && setAction(null)}
        title={action === 'failed' ? 'Giao thất bại' : 'Hủy đơn hàng'}
      >
        <div className="space-y-4">
          <p className="text-sm text-neutral-700">
            {action === 'failed'
              ? 'Hàng sẽ được hoàn về shop. Kho và voucher chỉ được trả khi bạn xác nhận đã nhận hàng hoàn.'
              : 'Kho được cộng lại và voucher (nếu có) được trả về ví của khách.'}
          </p>
          <Select label="Lý do" value={reasonCode} onChange={(event) => setReasonCode(event.target.value)}>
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
            <Button variant="secondary" onClick={() => setAction(null)} disabled={busy}>Đóng</Button>
            <Button variant="danger" onClick={submit} isLoading={busy}>
              {action === 'failed' ? 'Báo giao thất bại' : 'Xác nhận hủy'}
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
