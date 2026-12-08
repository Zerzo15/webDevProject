import type { VoucherCardData } from '../../api/voucherApi';

export const money = (value: number) => `${value.toLocaleString('vi-VN')}đ`;

export function voucherTitle(voucher: VoucherCardData): string {
  if (voucher.type === 'FREESHIP') return 'Miễn phí vận chuyển';
  if (voucher.type === 'FIXED_AMOUNT') return `Giảm ${money(voucher.discountValue)}`;
  const cap = voucher.maxDiscountAmount === null ? '' : `, tối đa ${money(voucher.maxDiscountAmount)}`;
  return `Giảm ${voucher.discountValue}%${cap}`;
}

export function voucherCondition(voucher: VoucherCardData): string {
  const min = voucher.minOrderAmount > 0 ? `Đơn từ ${money(voucher.minOrderAmount)} · ` : '';
  return `${min}HSD ${new Date(voucher.endDate).toLocaleDateString('vi-VN')}`;
}
