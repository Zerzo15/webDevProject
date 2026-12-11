import axios from 'axios';

import axiosClient, { type ApiErrorBody } from './axiosClient';

export type VoucherType = 'PERCENT' | 'FIXED_AMOUNT' | 'FREESHIP';

export type VoucherCardData = {
  id: number;
  code: string;
  type: VoucherType;
  discountValue: number;
  maxDiscountAmount: number | null;
  minOrderAmount: number;
  startDate: string;
  endDate: string;
  usable: boolean;
  claimed: boolean;
};

export type CheckoutPreview = {
  items: {
    variantId: number;
    productName: string;
    size: string;
    color: string;
    unitPrice: number;
    quantity: number;
    lineTotal: number;
  }[];
  subtotal: number;
  shippingFee: number;
  voucherId: number | null;
  voucherCode: string | null;
  discountAmount: number;
  shippingDiscount: number;
  total: number;
  cartFingerprint: string;
};

export const getAvailableVouchers = async () =>
  (await axiosClient.get<VoucherCardData[]>('/vouchers/available')).data;

export const getMyVouchers = async () =>
  (await axiosClient.get<VoucherCardData[]>('/vouchers/mine')).data;

export const claimVoucher = async (id: number) =>
  (await axiosClient.post<VoucherCardData>(`/vouchers/${id}/claim`)).data;

export const previewCheckout = async (voucherId: number | null) =>
  (await axiosClient.post<CheckoutPreview>('/checkout/preview', { voucherId })).data;

/** Câu "message" server trả về; rỗng nếu lỗi không đến từ server. */
export const serverMessage = (error: unknown): string =>
  axios.isAxiosError<ApiErrorBody>(error) ? (error.response?.data?.message ?? '') : '';
