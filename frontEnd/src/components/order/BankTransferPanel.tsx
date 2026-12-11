import { useEffect, useRef, useState } from 'react';
import { Check, Copy } from 'lucide-react';
import { QRCodeSVG } from 'qrcode.react';

import { createSepayCheckout, getPaymentInfo, submitSepayCheckout, type PaymentInfo } from '../../api/orderApi';
import { getApiErrorMessage } from '../../api/errorUtils';
import { Button } from '../ui/Button';
import { Spinner } from '../ui/Feedback';
import { money } from '../voucher/voucherText';

const POLL_MS = 4000;

/**
 * Mã QR chuyển khoản đúng số tiền của đơn. Hỏi server mỗi vài giây:
 * khi nhân viên xác nhận đã nhận tiền thì hiện dấu tích xanh.
 */
export function BankTransferPanel({ orderId, onPaid }: { orderId: number; onPaid?: () => void }) {
  const [info, setInfo] = useState<PaymentInfo | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [redirecting, setRedirecting] = useState(false);
  const [payError, setPayError] = useState<string | null>(null);
  const paidReported = useRef(false);

  const payOnline = async () => {
    setRedirecting(true);
    setPayError(null);
    try {
      submitSepayCheckout(await createSepayCheckout(orderId));
    } catch (cause) {
      setPayError(getApiErrorMessage(cause, 'Không mở được trang thanh toán SePay.'));
      setRedirecting(false);
    }
  };

  const paid = info?.paymentStatus === 'PAID';

  useEffect(() => {
    let cancelled = false;
    let timer: number | undefined;
    const load = async () => {
      try {
        const result = await getPaymentInfo(orderId);
        if (cancelled) return;
        setInfo(result);
        setError(null);
        if (result.paymentStatus === 'PAID') {
          if (!paidReported.current) {
            paidReported.current = true;
            onPaid?.();
          }
          return; // đã trả thì không hỏi nữa
        }
      } catch (cause) {
        if (cancelled) return;
        setError(getApiErrorMessage(cause, 'Không tải được thông tin chuyển khoản.'));
      }
      timer = window.setTimeout(() => void load(), POLL_MS);
    };
    void load();
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [orderId, onPaid]);

  if (!info) {
    return error
      ? <p role="alert" className="text-sm text-red-600">{error}</p>
      : <div className="grid place-items-center p-8"><Spinner /></div>;
  }

  if (paid) {
    return (
      <div role="status" className="space-y-3 rounded-xl border border-emerald-200 bg-emerald-50 p-6 text-center">
        <span className="mx-auto grid h-16 w-16 place-items-center rounded-full bg-emerald-600 text-white">
          <Check className="h-9 w-9" aria-hidden />
        </span>
        <p className="text-lg font-bold text-emerald-900">Thanh toán thành công</p>
        <p className="text-sm text-emerald-900">Shop đã nhận {money(info.amount)} cho đơn #{info.orderId}.</p>
      </div>
    );
  }

  return (
    <div className="space-y-4 rounded-xl border border-neutral-200 p-4 sm:p-6">
      <div className="space-y-2 text-center">
        <Button onClick={() => void payOnline()} isLoading={redirecting}>Thanh toán qua SePay</Button>
        {payError && <p role="alert" className="text-xs text-red-600">{payError}</p>}
        <p className="text-xs text-neutral-500">Hoặc quét mã QR bên dưới để chuyển khoản.</p>
      </div>
      <p className="text-center text-sm text-neutral-600">
        Mở app ngân hàng và quét mã để chuyển đúng số tiền. Số tiền và nội dung được điền sẵn.
      </p>
      <div className="mx-auto w-fit rounded-xl border border-neutral-200 bg-white p-3">
        <QRCodeSVG value={info.qrPayload} size={220} level="M" marginSize={1} />
      </div>
      <dl className="space-y-2 text-sm">
        <Line label="Ngân hàng" value={info.bankName || 'Ngân hàng'} />
        <Line label="Chủ tài khoản" value={info.accountName} />
        <Line label="Số tài khoản" value={info.accountNo} copy />
        <Line label="Số tiền" value={money(info.amount)} strong />
        <Line label="Nội dung" value={info.transferContent} copy />
      </dl>
      <p role="status" className="flex items-center justify-center gap-2 text-sm text-neutral-600">
        <Spinner /> Đang chờ shop xác nhận đã nhận tiền. Trang sẽ tự cập nhật.
      </p>
      {error && <p role="alert" className="text-center text-xs text-red-600">{error}</p>}
    </div>
  );
}

function Line({ label, value, copy, strong }: { label: string; value: string; copy?: boolean; strong?: boolean }) {
  const [copied, setCopied] = useState(false);
  const doCopy = () => {
    void navigator.clipboard?.writeText(value).then(() => {
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1500);
    });
  };
  return (
    <div className="flex items-center justify-between gap-3">
      <dt className="text-neutral-500">{label}</dt>
      <dd className={`flex items-center gap-2 text-right ${strong ? 'text-base font-bold' : 'font-medium'}`}>
        <span className="break-all">{value}</span>
        {copy && (
          <button
            type="button"
            onClick={doCopy}
            aria-label={`Sao chép ${label.toLowerCase()}`}
            className="grid min-h-[36px] min-w-[36px] place-items-center rounded-md border border-neutral-300 hover:bg-neutral-50"
          >
            {copied ? <Check className="h-4 w-4 text-emerald-600" /> : <Copy className="h-4 w-4" />}
          </button>
        )}
      </dd>
    </div>
  );
}
