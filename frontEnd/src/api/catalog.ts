import axios from 'axios';

import axiosClient from './axiosClient';

export type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  from: number;
  to: number;
};

export type SortDirection = 'asc' | 'desc';
export type SortState = { field: string; direction: SortDirection };

export type Category = {
  id: number;
  name: string;
  slug: string;
  description: string | null;
  parentId: number | null;
  parentName: string | null;
  displayOrder: number;
  active: boolean;
  createdAt: string;
  createdBy: string | null;
  updatedAt: string | null;
  updatedBy: string | null;
  deletedAt: string | null;
  deletedBy: string | null;
};

export type Tag = { id: number; name: string; slug: string };

export type CategoryPayload = {
  name: string;
  slug: string | null;
  description: string | null;
  parentId: number | null;
  displayOrder: number;
  active: boolean;
};

export type CategoryListQuery = {
  page: number;
  size: number;
  sorts: SortState[];
  keyword?: string;
  parentId?: number;
  active?: boolean;
  hasProducts?: boolean;
  createdFrom?: string;
  createdTo?: string;
  deletedOnly?: boolean;
};

export type ApiProblem = {
  status?: number;
  message: string;
  errors?: Record<string, string>;
};

/** Turns any thrown value into a message plus optional field errors. */
export function readApiError(error: unknown): ApiProblem {
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as
      | { message?: string; errors?: Record<string, string> }
      | undefined;
    return {
      status: error.response?.status,
      message: body?.message ?? error.message ?? 'Đã xảy ra lỗi không xác định',
      errors: body?.errors,
    };
  }
  return {
    message: error instanceof Error ? error.message : 'Đã xảy ra lỗi không xác định',
  };
}

function buildCategoryParams(query: CategoryListQuery): URLSearchParams {
  const params = new URLSearchParams();
  params.set('page', String(query.page));
  params.set('size', String(query.size));
  query.sorts.forEach((sort) => params.append('sort', `${sort.field},${sort.direction}`));
  if (query.keyword?.trim()) params.set('keyword', query.keyword.trim());
  if (query.parentId != null) params.set('parentId', String(query.parentId));
  if (query.active != null) params.set('active', String(query.active));
  if (query.hasProducts != null) params.set('hasProducts', String(query.hasProducts));
  if (query.createdFrom) params.set('createdFrom', query.createdFrom);
  if (query.createdTo) params.set('createdTo', query.createdTo);
  if (query.deletedOnly) params.set('deletedOnly', 'true');
  return params;
}

export async function listCategories(query: CategoryListQuery): Promise<PageResponse<Category>> {
  const { data } = await axiosClient.get<PageResponse<Category>>(
    `/categories?${buildCategoryParams(query).toString()}`,
  );
  return data;
}

export async function getCategory(id: number): Promise<Category> {
  const { data } = await axiosClient.get<Category>(`/categories/${id}`);
  return data;
}

export async function createCategory(payload: CategoryPayload): Promise<Category> {
  const { data } = await axiosClient.post<Category>('/categories', payload);
  return data;
}

export async function updateCategory(id: number, payload: CategoryPayload): Promise<Category> {
  const { data } = await axiosClient.put<Category>(`/categories/${id}`, payload);
  return data;
}

export async function deleteCategory(id: number): Promise<void> {
  await axiosClient.delete(`/categories/${id}`);
}

export async function restoreCategory(id: number): Promise<void> {
  await axiosClient.post(`/categories/${id}/restore`);
}

export async function purgeCategory(id: number): Promise<void> {
  await axiosClient.delete(`/categories/${id}/permanent`);
}

export async function listTags(keyword?: string): Promise<Tag[]> {
  const params = new URLSearchParams();
  if (keyword?.trim()) params.set('keyword', keyword.trim());
  const query = params.toString();
  const { data } = await axiosClient.get<Tag[]>(`/tags${query ? `?${query}` : ''}`);
  return data;
}

export async function createTag(payload: { name: string; slug: string | null }): Promise<Tag> {
  const { data } = await axiosClient.post<Tag>('/tags', payload);
  return data;
}
