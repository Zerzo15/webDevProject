import { useCallback, useEffect, useState } from 'react';

import { claimVoucher, getAvailableVouchers, type VoucherCardData } from '../api/voucherApi';
import { Button } from '../components/ui/Button';
import { EmptyState, Spinner } from '../components/ui/Feedback';
import { voucherCondition, voucherTitle } from '../components/voucher/voucherText';

export function VouchersPage() {
  const [vouchers, setVouchers] = useState<VoucherCardData[] | null>(null);
  const [claimingId, setClaimingId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(
    () => getAvailableVouchers()
      .then(setVouchers)
      .catch(() => setError('Không tải được danh sách voucher.')),
    [],
  );

  useEffect(() => {
    void load();
  }, [load]);

  const claim = async (id: number) => {
    setClaimingId(id);
    setError(null);
    try {
      const claimed = await claimVoucher(id);
      setVouchers((list) => list?.map((voucher) => (voucher.id === id ? claimed : voucher)) ?? null);
    } catch {
      // Thường là vừa hết lượt hoặc đã nhận ở tab khác: tải lại cho đúng
      setError('Không nhận được voucher này.');
      await load();
    } finally {
      setClaimingId(null);
    }
  };

  return (
    <div className="mx-auto max-w-2xl space-y-4 p-6">
      <h1 className="text-2xl font-bold">Voucher</h1>
      {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
      {vouchers === null && !error && <Spinner />}
      {vouchers?.length === 0 && (
        <EmptyState title="Chưa có voucher" description="Hiện không có voucher nào đang phát." />
      )}
      {vouchers?.map((voucher) => (
        <div key={voucher.id} className="flex items-center justify-between gap-4 border border-neutral-300 p-4">
          <div>
            <p className="font-semibold">{voucherTitle(voucher)}</p>
            <p className="text-sm text-neutral-500">{voucher.code} · {voucherCondition(voucher)}</p>
          </div>
          <Button
            variant={voucher.claimed ? 'secondary' : 'primary'}
            disabled={voucher.claimed || claimingId !== null}
            onClick={() => void claim(voucher.id)}
            className="shrink-0"
          >
            {voucher.claimed ? 'Đã nhận' : 'Nhận'}
          </Button>
        </div>
      ))}
    </div>
  );
}
