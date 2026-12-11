import type { VoucherCardData } from '../../api/voucherApi';
import { money, voucherCondition, voucherTitle } from './voucherText';

type Props = {
  vouchers: VoucherCardData[];
  subtotal: number;
  selected: number | null;
  disabled?: boolean;
  onSelect: (voucherId: number | null) => void;
};

/** Lý do không chọn được; null nghĩa là chọn được. Server vẫn kiểm tra lại. */
function blockedReason(voucher: VoucherCardData, subtotal: number): string | null {
  if (!voucher.usable) return 'Ngoài thời gian áp dụng';
  if (subtotal < voucher.minOrderAmount) {
    return `Mua thêm ${money(voucher.minOrderAmount - subtotal)} để dùng`;
  }
  return null;
}

/** Bảng chọn voucher trong ví: khách chọn, không phải gõ mã. */
export function VoucherPicker({ vouchers, subtotal, selected, disabled, onSelect }: Props) {
  const row = 'flex items-start gap-3 border p-3 min-h-[44px]';

  return (
    <fieldset className="space-y-2" disabled={disabled}>
      <legend className="mb-2 font-semibold">Chọn voucher</legend>
      <label className={`${row} cursor-pointer ${selected === null ? 'border-black' : 'border-neutral-300'}`}>
        <input type="radio" name="voucher" className="mt-1 accent-[#e60012]"
          checked={selected === null} onChange={() => onSelect(null)} />
        <span className="min-w-0 break-words [overflow-wrap:anywhere] text-sm">Không dùng voucher</span>
      </label>

      {vouchers.map((voucher) => {
        const reason = blockedReason(voucher, subtotal);
        const chosen = selected === voucher.id;
        return (
          <label key={voucher.id}
            className={`${row} ${chosen ? 'border-black' : 'border-neutral-300'} ${reason ? 'opacity-50' : 'cursor-pointer'}`}>
            <input type="radio" name="voucher" className="mt-1 accent-[#e60012]"
              checked={chosen} disabled={reason !== null} onChange={() => onSelect(voucher.id)} />
            <span className="min-w-0 break-words [overflow-wrap:anywhere] text-sm">
              <span className="block font-semibold">{voucherTitle(voucher)}</span>
              <span className="block text-neutral-500">{voucher.code} · {voucherCondition(voucher)}</span>
              {reason && <span className="block text-red-600">{reason}</span>}
            </span>
          </label>
        );
      })}

      {vouchers.length === 0 && (
        <p className="text-sm text-neutral-500">Bạn chưa có voucher nào trong ví.</p>
      )}
    </fieldset>
  );
}
