import axiosClient from './axiosClient';

export type PlaceOrderBody = {
  recipientName: string;
  phone: string;
  address: string;
  note: string | null;
  voucherCode: string | null;
  /** Tổng khách đang nhìn; server tính lại và từ chối nếu khác. */
  expectedTotal: number;
};

export type PlacedOrder = {
  id: number;
  total: number;
  recipientName: string;
  address: string;
};

/** Gửi lại cùng một key thì server trả đơn đã tạo, không tạo đơn thứ hai. */
export const placeOrder = async (body: PlaceOrderBody, idempotencyKey: string) =>
  (await axiosClient.post<PlacedOrder>('/orders', body, {
    headers: { 'Idempotency-Key': idempotencyKey },
  })).data;

/** randomUUID chỉ có trên HTTPS hoặc localhost, nên cần đường lui khi mở qua IP nội bộ. */
export const newIdempotencyKey = (): string =>
  globalThis.crypto?.randomUUID?.() ?? `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}`;
