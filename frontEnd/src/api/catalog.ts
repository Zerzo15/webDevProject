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

// --- products -----------------------------------------------------------

export type ProductVariant = {
  id: number;
  size: string;
  color: string;
  stockQuantity: number;
};

export type Product = {
  id: number;
  name: string;
  slug: string;
  description: string | null;
  brand: string | null;
  material: string | null;
  basePrice: number;
  weightGrams: number;
  categoryId: number | null;
  categoryName: string | null;
  active: boolean;
  variants: ProductVariant[];
  tags: Tag[];
  primaryImageUrl: string | null;
  createdAt: string;
  createdBy: string | null;
  updatedAt: string | null;
  updatedBy: string | null;
  deletedAt: string | null;
  deletedBy: string | null;
};

export type ProductImage = {
  id: number;
  productId: number;
  imageUrl: string;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  primary: boolean;
  displayOrder: number;
};

export type VariantPayload = {
  id: number | null;
  size: string;
  color: string;
  stockQuantity: number;
};

export type ProductPayload = {
  name: string;
  slug: string | null;
  description: string | null;
  brand: string | null;
  material: string | null;
  basePrice: number;
  weightGrams: number;
  categoryId: number | null;
  active: boolean;
  variants: VariantPayload[];
  tagIds: number[];
};

export type ProductListQuery = {
  page: number;
  size: number;
  sorts: SortState[];
  keyword?: string;
  categoryId?: number;
  minPrice?: number;
  maxPrice?: number;
  tagId?: number;
  inStock?: boolean;
  active?: boolean;
  variantSize?: string;
  color?: string;
  deletedOnly?: boolean;
};

function buildProductParams(query: ProductListQuery): URLSearchParams {
  const params = new URLSearchParams();
  params.set('page', String(query.page));
  params.set('size', String(query.size));
  query.sorts.forEach((sort) => params.append('sort', `${sort.field},${sort.direction}`));
  if (query.keyword?.trim()) params.set('keyword', query.keyword.trim());
  if (query.categoryId != null) params.set('categoryId', String(query.categoryId));
  if (query.minPrice != null) params.set('minPrice', String(query.minPrice));
  if (query.maxPrice != null) params.set('maxPrice', String(query.maxPrice));
  if (query.tagId != null) params.set('tagId', String(query.tagId));
  if (query.inStock != null) params.set('inStock', String(query.inStock));
  if (query.active != null) params.set('active', String(query.active));
  if (query.variantSize?.trim()) params.set('variantSize', query.variantSize.trim());
  if (query.color?.trim()) params.set('color', query.color.trim());
  if (query.deletedOnly) params.set('deletedOnly', 'true');
  return params;
}

export async function listProducts(query: ProductListQuery): Promise<PageResponse<Product>> {
  const { data } = await axiosClient.get<PageResponse<Product>>(
    `/products?${buildProductParams(query).toString()}`,
  );
  return data;
}

export type FilterOptions = {
  sizes: string[];
  colors: string[];
  minPrice: number | null;
  maxPrice: number | null;
};

/** Size, màu và khoảng giá có thật của sản phẩm đang bán, để dựng nút lọc. */
export async function getFilterOptions(): Promise<FilterOptions> {
  const { data } = await axiosClient.get<FilterOptions>('/products/filter-options');
  return data;
}

export async function createProduct(payload: ProductPayload): Promise<Product> {
  const { data } = await axiosClient.post<Product>('/products', payload);
  return data;
}

export async function updateProduct(id: number, payload: ProductPayload): Promise<Product> {
  const { data } = await axiosClient.put<Product>(`/products/${id}`, payload);
  return data;
}

export async function deleteProduct(id: number): Promise<void> {
  await axiosClient.delete(`/products/${id}`);
}

export async function restoreProduct(id: number): Promise<void> {
  await axiosClient.post(`/products/${id}/restore`);
}

export async function purgeProduct(id: number): Promise<void> {
  await axiosClient.delete(`/products/${id}/permanent`);
}

export async function listProductImages(productId: number): Promise<ProductImage[]> {
  const { data } = await axiosClient.get<ProductImage[]>(`/products/${productId}/images`);
  return data;
}

export async function uploadProductImage(productId: number, file: File): Promise<ProductImage> {
  const form = new FormData();
  form.append('file', file);
  const { data } = await axiosClient.post<ProductImage>(
    `/products/${productId}/images`,
    form,
    { headers: { 'Content-Type': 'multipart/form-data' } },
  );
  return data;
}

export async function deleteProductImage(productId: number, imageId: number): Promise<void> {
  await axiosClient.delete(`/products/${productId}/images/${imageId}`);
}

export async function setPrimaryProductImage(
  productId: number,
  imageId: number,
): Promise<ProductImage> {
  const { data } = await axiosClient.patch<ProductImage>(
    `/products/${productId}/images/${imageId}/primary`,
  );
  return data;
}
