import { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router';

import {
  listCategories,
  listProducts,
  listTags,
  readApiError,
  type Category,
  type Product,
  type Tag,
} from '../../api/catalog';
import { ProductCard } from '../../components/shop/ProductCard';
import { Button } from '../../components/ui/Button';
import { EmptyState, Skeleton } from '../../components/ui/Feedback';
import { FilterPanel } from '../../components/ui/FilterPanel';
import { Input, Select } from '../../components/ui/FormControls';

type FilterValues = {
  keyword: string;
  categoryId: string;
  minPrice: string;
  maxPrice: string;
  tagId: string;
  inStock: string;
  variantSize: string;
  color: string;
};

const EMPTY_FILTERS: FilterValues = {
  keyword: '',
  categoryId: '',
  minPrice: '',
  maxPrice: '',
  tagId: '',
  inStock: '',
  variantSize: '',
  color: '',
};

const PAGE_SIZES = [10, 20, 50, 100];

const SORT_OPTIONS = [
  { value: 'createdAt,desc', label: 'Mới nhất' },
  { value: 'basePrice,asc', label: 'Giá tăng dần' },
  { value: 'basePrice,desc', label: 'Giá giảm dần' },
  { value: 'name,asc', label: 'Tên A → Z' },
];

function countActiveFilters(filters: FilterValues): number {
  return Object.values(filters).filter((value) => value.trim() !== '').length;
}

function parseSort(value: string): { field: string; direction: 'asc' | 'desc' } {
  const [field, direction] = value.split(',');
  return { field, direction: direction === 'asc' ? 'asc' : 'desc' };
}

export function ProductListPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const categoryFromUrl = searchParams.get('categoryId') ?? '';
  const keywordFromUrl = searchParams.get('keyword') ?? '';

  const [filters, setFilters] = useState<FilterValues>({
    ...EMPTY_FILTERS,
    categoryId: categoryFromUrl,
    keyword: keywordFromUrl,
  });
  const [appliedFilters, setAppliedFilters] = useState<FilterValues>({
    ...EMPTY_FILTERS,
    categoryId: categoryFromUrl,
    keyword: keywordFromUrl,
  });
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [sortValue, setSortValue] = useState('createdAt,desc');

  // Tìm từ header khi đang ở trang này: URL đổi thì cập nhật từ khóa ngay trong lúc render.
  const [prevKeyword, setPrevKeyword] = useState(keywordFromUrl);
  if (prevKeyword !== keywordFromUrl) {
    setPrevKeyword(keywordFromUrl);
    setFilters((current) => ({ ...current, keyword: keywordFromUrl }));
    setAppliedFilters((current) => ({ ...current, keyword: keywordFromUrl }));
    setPage(0);
  }

  const [products, setProducts] = useState<Product[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [from, setFrom] = useState(0);
  const [to, setTo] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadToken, setReloadToken] = useState(0);

  const [categories, setCategories] = useState<Category[]>([]);
  const [tags, setTags] = useState<Tag[]>([]);

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      listCategories({ page: 0, size: 100, sorts: [{ field: 'name', direction: 'asc' }], active: true }),
      listTags(),
    ])
      .then(([categoryPage, tagList]) => {
        if (cancelled) return;
        setCategories(categoryPage.content);
        setTags(tagList);
      })
      .catch(() => {
        if (!cancelled) {
          setCategories([]);
          setTags([]);
        }
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    let cancelled = false;

    const load = async () => {
      setLoading(true);
      setError(null);
      try {
        const response = await listProducts({
          page,
          size,
          sorts: [parseSort(sortValue)],
          keyword: appliedFilters.keyword || undefined,
          categoryId: appliedFilters.categoryId === '' ? undefined : Number(appliedFilters.categoryId),
          minPrice: appliedFilters.minPrice === '' ? undefined : Number(appliedFilters.minPrice),
          maxPrice: appliedFilters.maxPrice === '' ? undefined : Number(appliedFilters.maxPrice),
          tagId: appliedFilters.tagId === '' ? undefined : Number(appliedFilters.tagId),
          inStock: appliedFilters.inStock === '' ? undefined : appliedFilters.inStock === 'true',
          variantSize: appliedFilters.variantSize || undefined,
          color: appliedFilters.color || undefined,
        });
        if (cancelled) return;
        setProducts(response.content);
        setTotalElements(response.totalElements);
        setFrom(response.from);
        setTo(response.to);
      } catch (loadError) {
        if (!cancelled) setError(readApiError(loadError).message);
      } finally {
        if (!cancelled) setLoading(false);
      }
    };

    void load();
    return () => {
      cancelled = true;
    };
  }, [page, size, sortValue, appliedFilters, reloadToken]);

  const activeCount = useMemo(() => countActiveFilters(appliedFilters), [appliedFilters]);
  const totalPages = Math.max(1, Math.ceil(totalElements / size));

  const applyFilters = useCallback(() => {
    setPage(0);
    setAppliedFilters(filters);
    const next = new URLSearchParams(searchParams);
    if (filters.categoryId) next.set('categoryId', filters.categoryId);
    else next.delete('categoryId');
    if (filters.keyword.trim()) next.set('keyword', filters.keyword.trim());
    else next.delete('keyword');
    setSearchParams(next, { replace: true });
  }, [filters, searchParams, setSearchParams]);

  const resetFilters = useCallback(() => {
    setFilters(EMPTY_FILTERS);
    setAppliedFilters(EMPTY_FILTERS);
    setPage(0);
    const next = new URLSearchParams(searchParams);
    next.delete('categoryId');
    next.delete('keyword');
    setSearchParams(next, { replace: true });
  }, [searchParams, setSearchParams]);

  const updateFilter = (key: keyof FilterValues, value: string) => {
    setFilters((current) => ({ ...current, [key]: value }));
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <div className="mb-4 flex flex-wrap items-end justify-between gap-2">
        <div>
          <h1 className="text-2xl font-bold">Sản phẩm</h1>
          <p className="text-sm text-neutral-500">Chọn theo danh mục, giá, thẻ, kích cỡ và màu.</p>
        </div>
        <span className="text-sm text-neutral-600">
          {loading ? 'Đang tải…' : `Đang hiển thị ${from}–${to} trong tổng số ${totalElements} kết quả`}
        </span>
      </div>

      <form
        onSubmit={(event) => {
          event.preventDefault();
          applyFilters();
        }}
      >
        <FilterPanel onReset={resetFilters} activeCount={activeCount}>
          <Input
            label="Từ khóa"
            placeholder="Tên, mô tả, thương hiệu…"
            value={filters.keyword}
            onChange={(event) => updateFilter('keyword', event.target.value)}
          />
          <Select
            label="Danh mục"
            value={filters.categoryId}
            onChange={(event) => updateFilter('categoryId', event.target.value)}
          >
            <option value="">Tất cả danh mục</option>
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </Select>
          <Select
            label="Thẻ"
            value={filters.tagId}
            onChange={(event) => updateFilter('tagId', event.target.value)}
          >
            <option value="">Tất cả thẻ</option>
            {tags.map((tag) => (
              <option key={tag.id} value={tag.id}>
                {tag.name}
              </option>
            ))}
          </Select>
          <Input
            label="Giá từ (đ)"
            type="number"
            min={0}
            step={1000}
            value={filters.minPrice}
            onChange={(event) => updateFilter('minPrice', event.target.value)}
          />
          <Input
            label="Giá đến (đ)"
            type="number"
            min={0}
            step={1000}
            value={filters.maxPrice}
            onChange={(event) => updateFilter('maxPrice', event.target.value)}
          />
          <Input
            label="Kích cỡ"
            placeholder="M, L, XL, 30…"
            value={filters.variantSize}
            onChange={(event) => updateFilter('variantSize', event.target.value)}
          />
          <Input
            label="Màu"
            placeholder="Đen, Trắng…"
            value={filters.color}
            onChange={(event) => updateFilter('color', event.target.value)}
          />
          <Select
            label="Tình trạng"
            value={filters.inStock}
            onChange={(event) => updateFilter('inStock', event.target.value)}
          >
            <option value="">Tất cả</option>
            <option value="true">Còn hàng</option>
            <option value="false">Hết hàng</option>
          </Select>
          <div className="flex items-end">
            <Button type="submit" className="w-full">
              Tìm
            </Button>
          </div>
        </FilterPanel>
      </form>

      <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-2">
          <label className="text-sm text-neutral-600" htmlFor="sort">
            Sắp xếp
          </label>
          <select
            id="sort"
            value={sortValue}
            onChange={(event) => {
              setSortValue(event.target.value);
              setPage(0);
            }}
            className="min-h-[44px] border border-neutral-300 bg-white px-3 text-sm"
          >
            {SORT_OPTIONS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
          <label className="text-sm text-neutral-600" htmlFor="page-size">
            Mỗi trang
          </label>
          <select
            id="page-size"
            value={size}
            onChange={(event) => {
              setSize(Number(event.target.value));
              setPage(0);
            }}
            className="min-h-[44px] border border-neutral-300 bg-white px-3 text-sm"
          >
            {PAGE_SIZES.map((value) => (
              <option key={value} value={value}>
                {value}
              </option>
            ))}
          </select>
        </div>
        <span className="text-sm text-neutral-600">
          Trang {page + 1} / {totalPages}
        </span>
      </div>

      {error && (
        <div className="mt-6 border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <p>{error}</p>
          <Button variant="secondary" className="mt-3" onClick={() => setReloadToken((value) => value + 1)}>
            Thử lại
          </Button>
        </div>
      )}

      {!error && loading && (
        <div className="mt-6 grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4">
          {Array.from({ length: 8 }).map((_, index) => (
            <div key={index} className="border border-neutral-200">
              <Skeleton className="aspect-[3/4] w-full rounded-none" />
              <div className="space-y-2 p-3">
                <Skeleton className="h-3 w-1/3" />
                <Skeleton className="h-4 w-full" />
                <Skeleton className="h-4 w-1/2" />
              </div>
            </div>
          ))}
        </div>
      )}

      {!error && !loading && products.length === 0 && (
        <div className="mt-6">
          <EmptyState
            title="Không tìm thấy sản phẩm"
            description="Thử xóa bộ lọc hoặc tìm bằng từ khóa khác."
            actionLabel="Xóa bộ lọc"
            onAction={resetFilters}
          />
        </div>
      )}

      {!error && !loading && products.length > 0 && (
        <div className="mt-6 grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4">
          {products.map((product) => (
            <ProductCard key={product.id} product={product} />
          ))}
        </div>
      )}

      {!error && !loading && products.length > 0 && (
        <div className="mt-6 flex items-center justify-center gap-2">
          <Button
            variant="secondary"
            disabled={page === 0}
            onClick={() => setPage((value) => Math.max(0, value - 1))}
          >
            Trước
          </Button>
          <Button
            variant="secondary"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((value) => value + 1)}
          >
            Sau
          </Button>
        </div>
      )}
    </div>
  );
}
