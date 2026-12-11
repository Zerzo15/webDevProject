/** Bộ lọc trang danh sách sản phẩm. Toàn bộ trạng thái nằm trên URL để tải lại hoặc gửi link vẫn giữ nguyên. */

export type ProductFilters = {
  keyword: string;
  categoryId: string;
  tagId: string;
  minPrice: string;
  maxPrice: string;
  size: string;
  color: string;
  inStock: boolean;
  sort: string;
};

export const DEFAULT_SORT = 'createdAt,desc';

export const SORT_OPTIONS = [
  { value: 'createdAt,desc', label: 'Mới nhất' },
  { value: 'basePrice,asc', label: 'Giá tăng dần' },
  { value: 'basePrice,desc', label: 'Giá giảm dần' },
  { value: 'name,asc', label: 'Tên A → Z' },
];

/** Tên phải khớp đúng dữ liệu variant (API so sánh bằng, không phân biệt hoa thường). */
export const SIZE_GROUPS = [
  { label: 'Áo', sizes: ['S', 'M', 'L', 'XL', 'Free'] },
  { label: 'Quần', sizes: ['28', '29', '30', '31', '32', '34'] },
  { label: 'Giày', sizes: ['36', '37', '38', '39', '40', '41', '42', '43'] },
];

export const COLORS = [
  { name: 'Đen', hex: '#171717' },
  { name: 'Trắng', hex: '#ffffff' },
  { name: 'Xám', hex: '#9ca3af' },
  { name: 'Be', hex: '#d9c7a3' },
  { name: 'Nâu', hex: '#7c5a3c' },
  { name: 'Hồng', hex: '#f3a6b8' },
  { name: 'Xanh', hex: '#2f6fdb' },
  { name: 'Xanh nhạt', hex: '#9ec5f0' },
  { name: 'Xanh đậm', hex: '#1d3f8a' },
  { name: 'Xanh navy', hex: '#14213d' },
  { name: 'Xanh rêu', hex: '#5b6b3a' },
];

export const PRICE_PRESETS = [
  { label: 'Dưới 300.000đ', min: '', max: '300000' },
  { label: '300.000đ – 500.000đ', min: '300000', max: '500000' },
  { label: 'Trên 500.000đ', min: '500000', max: '' },
];

const KEYS = {
  keyword: 'keyword',
  categoryId: 'categoryId',
  tagId: 'tagId',
  minPrice: 'minPrice',
  maxPrice: 'maxPrice',
  size: 'size',
  color: 'color',
  sort: 'sort',
} as const;

export function readFilters(params: URLSearchParams): ProductFilters {
  return {
    keyword: params.get(KEYS.keyword) ?? '',
    categoryId: params.get(KEYS.categoryId) ?? '',
    tagId: params.get(KEYS.tagId) ?? '',
    minPrice: params.get(KEYS.minPrice) ?? '',
    maxPrice: params.get(KEYS.maxPrice) ?? '',
    size: params.get(KEYS.size) ?? '',
    color: params.get(KEYS.color) ?? '',
    inStock: params.get('inStock') === 'true',
    sort: SORT_OPTIONS.some((option) => option.value === params.get(KEYS.sort))
      ? (params.get(KEYS.sort) as string)
      : DEFAULT_SORT,
  };
}

/** Ghi các giá trị đổi vào bản sao của params; giá trị rỗng/mặc định thì xóa khỏi URL. */
export function writeFilters(params: URLSearchParams, changes: Partial<ProductFilters>): URLSearchParams {
  const next = new URLSearchParams(params);
  (Object.entries(changes) as [keyof ProductFilters, string | boolean][]).forEach(([key, value]) => {
    if (key === 'inStock') {
      if (value) next.set('inStock', 'true');
      else next.delete('inStock');
      return;
    }
    const text = String(value).trim();
    if (text === '' || (key === 'sort' && text === DEFAULT_SORT)) next.delete(key);
    else next.set(key, text);
  });
  return next;
}

export function countActiveFilters(filters: ProductFilters): number {
  return [
    filters.keyword,
    filters.categoryId,
    filters.tagId,
    filters.minPrice || filters.maxPrice,
    filters.size,
    filters.color,
    filters.inStock ? 'x' : '',
  ].filter((value) => value !== '').length;
}

export function parseSort(value: string): { field: string; direction: 'asc' | 'desc' } {
  const [field, direction] = value.split(',');
  return { field, direction: direction === 'asc' ? 'asc' : 'desc' };
}

export const moneyShort = (value: string) => `${Number(value).toLocaleString('vi-VN')}đ`;

const FALLBACK_SWATCH = '#d4d4d4';

/** Màu hiển thị cho một tên màu bất kỳ; tên lạ thì dùng màu trung tính. */
export function swatchFor(name: string): string {
  return COLORS.find((color) => color.name.toLowerCase() === name.toLowerCase())?.hex ?? FALLBACK_SWATCH;
}

/** Chia size có thật thành nhóm Áo (chữ), Quần (số ≤ 35), Giày (số ≥ 36). */
export function groupSizes(sizes: string[]): { label: string; sizes: string[] }[] {
  const isNumber = (size: string) => /^\d+$/.test(size);
  return [
    { label: 'Áo', sizes: sizes.filter((size) => !isNumber(size)) },
    { label: 'Quần', sizes: sizes.filter((size) => isNumber(size) && Number(size) <= 35) },
    { label: 'Giày', sizes: sizes.filter((size) => isNumber(size) && Number(size) >= 36) },
  ].filter((group) => group.sizes.length > 0);
}
