import axiosClient from './axiosClient';
import type { PageResponse, SortState } from './catalog';
import type { VoucherType } from './voucherApi';

/** Voucher như quản trị viên thấy (khác thẻ voucher của khách: có số lượt và thông tin tạo/sửa). */
export type AdminVoucher = {
  id: number;
  code: string;
  type: VoucherType;
  discountValue: number;
  maxDiscountAmount: number | null;
  minOrderAmount: number;
  startDate: string;
  endDate: string;
  usageLimit: number;
  /** Số phiếu khách đã nhận; lớn hơn 0 thì backend không cho sửa. */
  claimedCount: number;
  usedCount: number;
  used: boolean;
  active: boolean;
  createdAt: string;
  createdBy: string | null;
  updatedAt: string | null;
  updatedBy: string | null;
  deletedAt: string | null;
};

export type AdminVoucherPayload = {
  code: string;
  type: VoucherType;
  discountValue: number | null;
  maxDiscountAmount: number | null;
  minOrderAmount: number;
  startDate: string;
  endDate: string;
  usageLimit: number;
  active: boolean;
};

export type AdminVoucherQuery = {
  page: number;
  size: number;
  sorts: SortState[];
  code?: string;
  type?: VoucherType;
  active?: boolean;
  validFrom?: string;
  validTo?: string;
  minOrderFrom?: number;
  minOrderTo?: number;
  deletedOnly?: boolean;
};

function buildParams(query: AdminVoucherQuery): URLSearchParams {
  const params = new URLSearchParams();
  params.set('page', String(query.page));
  params.set('size', String(query.size));
  query.sorts.forEach((sort) => params.append('sort', `${sort.field},${sort.direction}`));
  if (query.code?.trim()) params.set('code', query.code.trim());
  if (query.type) params.set('type', query.type);
  if (query.active != null) params.set('active', String(query.active));
  if (query.validFrom) params.set('validFrom', query.validFrom);
  if (query.validTo) params.set('validTo', query.validTo);
  if (query.minOrderFrom != null) params.set('minOrderFrom', String(query.minOrderFrom));
  if (query.minOrderTo != null) params.set('minOrderTo', String(query.minOrderTo));
  if (query.deletedOnly) params.set('deletedOnly', 'true');
  return params;
}

export const listAdminVouchers = async (query: AdminVoucherQuery) =>
  (await axiosClient.get<PageResponse<AdminVoucher>>(`/admin/vouchers?${buildParams(query).toString()}`)).data;

export const createAdminVoucher = async (payload: AdminVoucherPayload) =>
  (await axiosClient.post<AdminVoucher>('/admin/vouchers', payload)).data;

export const updateAdminVoucher = async (id: number, payload: AdminVoucherPayload) =>
  (await axiosClient.put<AdminVoucher>(`/admin/vouchers/${id}`, payload)).data;

export const deleteAdminVoucher = async (id: number) => {
  await axiosClient.delete(`/admin/vouchers/${id}`);
};

export const restoreAdminVoucher = async (id: number) => {
  await axiosClient.post(`/admin/vouchers/${id}/restore`);
};

export const purgeAdminVoucher = async (id: number) => {
  await axiosClient.delete(`/admin/vouchers/${id}/permanent`);
};
