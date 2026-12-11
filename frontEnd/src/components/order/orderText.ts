import type { OrderStatus } from '../../api/orderApi';

export const STATUS_LABEL: Record<OrderStatus, string> = {
  PENDING_CONFIRMATION: 'Chờ xác nhận',
  AWAITING_PICKUP: 'Chờ lấy hàng',
  SHIPPING: 'Đang giao',
  DELIVERED: 'Đã giao',
  COMPLETED: 'Hoàn tất',
  CANCELLED: 'Đã hủy',
  RETURNING: 'Đang hoàn hàng',
};

export const STATUS_COLOR: Record<OrderStatus, 'gray' | 'green' | 'red' | 'amber'> = {
  PENDING_CONFIRMATION: 'amber',
  AWAITING_PICKUP: 'amber',
  SHIPPING: 'amber',
  DELIVERED: 'green',
  COMPLETED: 'green',
  CANCELLED: 'red',
  RETURNING: 'red',
};

export const ALL_STATUSES = Object.keys(STATUS_LABEL) as OrderStatus[];

/** Mã lý do (server chỉ lưu mã) dịch sang tiếng Việt. */
const REASON_LABEL: Record<string, string> = {
  CHANGE_ADDRESS_OR_PHONE: 'Muốn đổi địa chỉ hoặc số điện thoại',
  CHANGE_PRODUCT_OR_SIZE: 'Muốn đổi sản phẩm hoặc size',
  VOUCHER_PROBLEM: 'Vấn đề với voucher',
  FOUND_BETTER_PRICE: 'Tìm được giá tốt hơn',
  CHANGED_MIND: 'Không muốn mua nữa',
  OTHER: 'Lý do khác',
  OUT_OF_STOCK: 'Hết hàng',
  CUSTOMER_REQUESTED: 'Khách yêu cầu hủy',
  UNREACHABLE: 'Không liên lạc được với khách',
  DELIVERY_REFUSED: 'Khách từ chối nhận hàng',
  SUSPECTED_FRAUD_OR_DUPLICATE: 'Nghi gian lận hoặc đơn trùng',
  SHOP_OTHER: 'Lý do khác (shop)',
};

export const reasonLabel = (code: string): string => REASON_LABEL[code] ?? code;

/** Lịch sử lưu "MÃ" hoặc "MÃ: ghi chú"; tách ra để hiện tiếng Việt. */
export function describeReason(stored: string | null): string | null {
  if (!stored) return null;
  const [code, ...rest] = stored.split(':');
  const note = rest.join(':').trim();
  const label = REASON_LABEL[code.trim()];
  if (!label) return stored;
  return note ? `${label}: ${note}` : label;
}

export const formatDateTime = (value: string): string => new Date(value).toLocaleString('vi-VN');

export const PAYMENT_LABEL: Record<string, string> = {
  COD: 'Thanh toán khi nhận hàng (COD)',
  BANK_TRANSFER: 'Chuyển khoản ngân hàng',
};
export const PAYMENT_STATUS_LABEL: Record<string, string> = { UNPAID: 'Chưa thanh toán', PAID: 'Đã thanh toán' };
export const paymentLabel = (method: string): string => PAYMENT_LABEL[method] ?? method;
