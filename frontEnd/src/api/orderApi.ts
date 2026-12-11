import axiosClient from './axiosClient';

export type PlaceOrderBody = {
  recipientName: string;
  phone: string;
  address: string;
  note: string | null;
  voucherId: number | null;
  /** Tổng khách đang nhìn; server tính lại và từ chối nếu khác. */
  expectedTotal: number;
  /** Dấu vân tay giỏ hàng lúc xem trước; phát hiện đổi món dù tổng tiền giữ nguyên. */
  cartFingerprint?: string;
  /** COD (mặc định) hoặc BANK_TRANSFER. */
  paymentMethod?: PaymentMethod;
};

export type PaymentMethod = 'COD' | 'BANK_TRANSFER';
export type PaymentStatus = 'UNPAID' | 'PAID';

export type PlacedOrder = {
  id: number;
  total: number;
  recipientName: string;
  address: string;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
};

/** Gửi lại cùng một key thì server trả đơn đã tạo, không tạo đơn thứ hai. */
export const placeOrder = async (body: PlaceOrderBody, idempotencyKey: string) =>
  (await axiosClient.post<PlacedOrder>('/orders', body, {
    headers: { 'Idempotency-Key': idempotencyKey },
  })).data;

/** randomUUID chỉ có trên HTTPS hoặc localhost, nên cần đường lui khi mở qua IP nội bộ. */
export const newIdempotencyKey = (): string =>
  globalThis.crypto?.randomUUID?.() ?? `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}`;

// ---------------------------------------------------------------------------
// Đơn của tôi (khách) và quản trị đơn (Staff/Admin)
// ---------------------------------------------------------------------------

export type OrderStatus =
  | 'PENDING_CONFIRMATION'
  | 'AWAITING_PICKUP'
  | 'SHIPPING'
  | 'DELIVERED'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'RETURNING';

export type OrderPage<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  from: number;
  to: number;
};

export type OrderSort = { field: string; direction: 'asc' | 'desc' };

export type OrderSummary = {
  id: number;
  status: OrderStatus;
  createdAt: string;
  total: number;
  itemCount: number;
};

export type OrderLine = {
  variantId: number;
  productName: string;
  size: string | null;
  color: string | null;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
};

export type OrderStep = {
  from: OrderStatus | null;
  to: OrderStatus;
  changedAt: string;
  /** "MÃ" hoặc "MÃ: ghi chú". */
  reason: string | null;
  /** Chỉ có ở API quản trị. */
  changedBy?: string | null;
};

export type OrderDetail = {
  id: number;
  status: OrderStatus;
  createdAt: string;
  recipientName: string;
  recipientPhone: string;
  address: string;
  note: string | null;
  paymentMethod: string;
  paymentStatus: PaymentStatus;
  paidAt: string | null;
  trackingCode: string | null;
  items: OrderLine[];
  subtotal: number;
  shippingFee: number;
  voucherCode: string | null;
  discountAmount: number;
  shippingDiscount: number;
  total: number;
  history: OrderStep[];
};

export type AdminOrderSummary = {
  id: number;
  status: OrderStatus;
  createdAt: string;
  customerEmail: string;
  recipientName: string;
  total: number;
  paymentMethod: string;
  paymentStatus: PaymentStatus;
  itemCount: number;
};

export type AdminOrderDetail = { customerEmail: string; order: OrderDetail };

export type MyOrdersQuery = {
  page: number;
  size: number;
  sorts: OrderSort[];
  status?: OrderStatus;
};

export type AdminOrdersQuery = MyOrdersQuery & {
  /** ISO, ví dụ 2026-12-01T00:00:00Z. */
  from?: string;
  to?: string;
  minTotal?: number;
  maxTotal?: number;
  paymentMethod?: string;
  keyword?: string;
};

const pagingParams = (query: MyOrdersQuery): URLSearchParams => {
  const params = new URLSearchParams();
  params.set('page', String(query.page));
  params.set('size', String(query.size));
  query.sorts.forEach((sort) => params.append('sort', `${sort.field},${sort.direction}`));
  if (query.status) params.set('status', query.status);
  return params;
};

export const listMyOrders = async (query: MyOrdersQuery) =>
  (await axiosClient.get<OrderPage<OrderSummary>>(`/orders?${pagingParams(query)}`)).data;

export const getMyOrder = async (id: number) =>
  (await axiosClient.get<OrderDetail>(`/orders/${id}`)).data;

export const getCancelReasons = async () =>
  (await axiosClient.get<string[]>('/orders/cancel-reasons')).data;

export const cancelMyOrder = async (id: number, reasonCode: string, note: string | null) =>
  (await axiosClient.post<OrderDetail>(`/orders/${id}/cancel`, { reasonCode, note })).data;

export const confirmOrderReceived = async (id: number) =>
  (await axiosClient.post<OrderDetail>(`/orders/${id}/confirm-received`)).data;

export const listAdminOrders = async (query: AdminOrdersQuery) => {
  const params = pagingParams(query);
  if (query.from) params.set('from', query.from);
  if (query.to) params.set('to', query.to);
  if (query.minTotal != null) params.set('minTotal', String(query.minTotal));
  if (query.maxTotal != null) params.set('maxTotal', String(query.maxTotal));
  if (query.paymentMethod) params.set('paymentMethod', query.paymentMethod);
  if (query.keyword?.trim()) params.set('keyword', query.keyword.trim());
  return (await axiosClient.get<OrderPage<AdminOrderSummary>>(`/admin/orders?${params}`)).data;
};

export const getAdminOrder = async (id: number) =>
  (await axiosClient.get<AdminOrderDetail>(`/admin/orders/${id}`)).data;

export type TransitionBody = {
  to: OrderStatus;
  /** Bắt buộc khi sang SHIPPING. */
  trackingCode?: string;
  /** Bắt buộc khi sang CANCELLED hoặc RETURNING. */
  reasonCode?: string;
  note?: string;
};

export const transitionOrder = async (id: number, body: TransitionBody) =>
  (await axiosClient.post<OrderDetail>(`/admin/orders/${id}/transitions`, body)).data;

export const receiveReturnedOrder = async (id: number) =>
  (await axiosClient.post<OrderDetail>(`/admin/orders/${id}/receive-return`)).data;

// ---------------------------------------------------------------------------
// Điều chỉnh tồn kho
// ---------------------------------------------------------------------------

export type StockAdjustment = {
  id: number;
  variantId: number;
  delta: number;
  quantityAfter: number;
  reason: string;
  createdBy: string | null;
  createdAt: string;
};

export const adjustStock = async (variantId: number, delta: number, reason: string) =>
  (await axiosClient.post<StockAdjustment>(`/admin/inventory/${variantId}/adjust`, { delta, reason })).data;

export const listStockAdjustments = async (variantId: number, page: number, size: number) =>
  (await axiosClient.get<OrderPage<StockAdjustment>>(
    `/admin/inventory/${variantId}/adjustments?page=${page}&size=${size}`,
  )).data;

// ---------------------------------------------------------------------------
// Thanh toán chuyển khoản
// ---------------------------------------------------------------------------

export type PaymentInfo = {
  orderId: number;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
  paidAt: string | null;
  amount: number;
  bankName: string;
  accountNo: string;
  accountName: string;
  transferContent: string;
  /** Chuỗi để vẽ mã QR VietQR. */
  qrPayload: string;
};

/** Cách thanh toán đang mở; chuyển khoản chỉ có khi shop đã cấu hình tài khoản nhận tiền. */
export const getPaymentMethods = async () =>
  (await axiosClient.get<PaymentMethod[]>('/checkout/payment-methods')).data;

export const getPaymentInfo = async (orderId: number) =>
  (await axiosClient.get<PaymentInfo>(`/orders/${orderId}/payment`)).data;

/** Form đã ký để chuyển khách sang trang thanh toán SePay. */
export type SepayCheckout = {
  action: string;
  fields: Record<string, string>;
};

export const createSepayCheckout = async (orderId: number) =>
  (await axiosClient.post<SepayCheckout>(`/orders/${orderId}/sepay-checkout`)).data;

/** SePay yêu cầu trình duyệt POST form (không phải gọi AJAX), nên tạo form ẩn rồi gửi đi. */
export const submitSepayCheckout = (checkout: SepayCheckout) => {
  const form = document.createElement('form');
  form.method = 'POST';
  form.action = checkout.action;
  Object.entries(checkout.fields).forEach(([name, value]) => {
    const input = document.createElement('input');
    input.type = 'hidden';
    input.name = name;
    input.value = value;
    form.appendChild(input);
  });
  document.body.appendChild(form);
  form.submit();
};

/** Nhân viên xác nhận đã thấy tiền vào tài khoản. */
export const confirmPayment = async (orderId: number) =>
  (await axiosClient.post<OrderDetail>(`/admin/orders/${orderId}/confirm-payment`)).data;
