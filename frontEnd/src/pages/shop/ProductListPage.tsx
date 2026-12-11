import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigationType, useSearchParams } from 'react-router';
import { SlidersHorizontal, X } from 'lucide-react';

import {
  getFilterOptions,
  listCategories,
  listProducts,
  listTags,
  readApiError,
  type Category,
  type FilterOptions,
  type Product,
  type Tag,
} from '../../api/catalog';
import { FilterDrawer } from '../../components/shop/FilterDrawer';
import { FilterFields } from '../../components/shop/FilterControls';
import { ProductCard } from '../../components/shop/ProductCard';
import { Button } from '../../components/ui/Button';
import { EmptyState, Skeleton } from '../../components/ui/Feedback';
import {
  SORT_OPTIONS,
  countActiveFilters,
  moneyShort,
  parseSort,
  readFilters,
  writeFilters,
  type ProductFilters,
} from './productFilters';

/** Backend chỉ nhận 10, 20, 50 hoặc 100. */
const PAGE_SIZE = 20;

type CachedListState = {
  page: number;
  products: Product[];
  totalElements: number;
  scrollY: number;
};

const listCache = new Map<string, CachedListState>();

const chipBase = 'inline-flex min-h-[40px] shrink-0 items-center justify-center border px-4 transition';

function ProductSkeletons({ count }: { count: number }) {
  return (
    <>
      {Array.from({ length: count }).map((_, index) => (
        <div key={index} className="border border-neutral-200">
          <Skeleton className="aspect-[3/4] w-full rounded-none" />
          <div className="space-y-2 p-3">
            <Skeleton className="h-3 w-1/3" />
            <Skeleton className="h-4 w-full" />
            <Skeleton className="h-4 w-1/2" />
          </div>
        </div>
      ))}
    </>
  );
}

export function ProductListPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const navigationType = useNavigationType();
  const queryKey = searchParams.toString();
  const filters = useMemo(() => readFilters(new URLSearchParams(queryKey)), [queryKey]);

  const initialCache = navigationType === 'POP' ? listCache.get(queryKey) : undefined;
  const [revalidateMaxPage, setRevalidateMaxPage] = useState<number | null>(initialCache ? initialCache.page : null);

  const [page, setPage] = useState(initialCache?.page ?? 0);
  const [products, setProducts] = useState<Product[]>(initialCache?.products ?? []);
  const [totalElements, setTotalElements] = useState(initialCache?.totalElements ?? 0);
  const [loading, setLoading] = useState(!initialCache);
  const [prevQueryKey, setPrevQueryKey] = useState(queryKey);
  if (prevQueryKey !== queryKey) {
    setPrevQueryKey(queryKey);
    const cached = navigationType === 'POP' ? listCache.get(queryKey) : undefined;
    if (cached) {
      setRevalidateMaxPage(cached.page);
      setPage(cached.page);
      setProducts(cached.products);
      setTotalElements(cached.totalElements);
      setLoading(false);
    } else {
      setRevalidateMaxPage(null);
      setPage(0);
      setProducts([]);
      setTotalElements(0);
      setLoading(true);
    }
  }
  const productsRef = useRef(products);
  useEffect(() => {
    productsRef.current = products;
  }, [products]);
  const [error, setError] = useState<string | null>(null);
  const [reloadToken, setReloadToken] = useState(0);
  const [drawerOpen, setDrawerOpen] = useState(false);

  const [categories, setCategories] = useState<Category[]>([]);
  const [tags, setTags] = useState<Tag[]>([]);
  const [options, setOptions] = useState<FilterOptions | null>(null);

  const update = useCallback(
    (changes: Partial<ProductFilters>) => {
      setSearchParams((current) => writeFilters(current, changes), { replace: true });
    },
    [setSearchParams],
  );

  const resetAll = useCallback(() => {
    setSearchParams(new URLSearchParams(), { replace: true });
  }, [setSearchParams]);

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      listCategories({ page: 0, size: 100, sorts: [{ field: 'displayOrder', direction: 'asc' }], active: true }),
      listTags(),
    ])
      .then(([categoryPage, tagList]) => {
        if (cancelled) return;
        setCategories(categoryPage.content);
        setTags(tagList);
      })
      .catch(() => undefined);
    // Lỗi (ví dụ backend chưa có endpoint này) thì giữ danh sách dự phòng trong code.
    getFilterOptions()
      .then((result) => {
        if (!cancelled) setOptions(result);
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (initialCache?.scrollY) {
      window.requestAnimationFrame(() => window.scrollTo(0, initialCache.scrollY));
    }
    // only restore scroll on initial POP mount
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const saveScroll = () => {
      const existing = listCache.get(queryKey);
      if (existing) {
        existing.scrollY = window.scrollY;
      }
    };
    window.addEventListener('scroll', saveScroll, { passive: true });
    return () => {
      saveScroll();
      window.removeEventListener('scroll', saveScroll);
    };
  }, [queryKey]);

  useEffect(() => {
    let cancelled = false;
    const current = readFilters(new URLSearchParams(queryKey));
    const baseQuery = {
      size: PAGE_SIZE,
      sorts: [parseSort(current.sort)],
      keyword: current.keyword || undefined,
      categoryId: current.categoryId ? Number(current.categoryId) : undefined,
      tagId: current.tagId ? Number(current.tagId) : undefined,
      minPrice: current.minPrice ? Number(current.minPrice) : undefined,
      maxPrice: current.maxPrice ? Number(current.maxPrice) : undefined,
      variantSize: current.size || undefined,
      color: current.color || undefined,
      inStock: current.inStock ? true : undefined,
    };

    const load = async () => {
      if (revalidateMaxPage !== null) {
        setRevalidateMaxPage(null);
        try {
          const pages = await Promise.all(
            Array.from({ length: revalidateMaxPage + 1 }, (_, index) =>
              listProducts({ ...baseQuery, page: index }),
            ),
          );
          if (cancelled) return;
          const fresh = pages.flatMap((p) => p.content);
          const total = pages[pages.length - 1]?.totalElements ?? 0;
          setProducts(fresh);
          setTotalElements(total);
          listCache.set(queryKey, {
            page: revalidateMaxPage,
            products: fresh,
            totalElements: total,
            scrollY: window.scrollY,
          });
        } catch {
          // Keep restored cache if background revalidation fails
        }
        return;
      }

      setLoading(true);
      setError(null);
      try {
        const response = await listProducts({ ...baseQuery, page });
        if (cancelled) return;
        const next = page === 0 ? response.content : [...productsRef.current, ...response.content];
        setProducts(next);
        setTotalElements(response.totalElements);
        listCache.set(queryKey, {
          page,
          products: next,
          totalElements: response.totalElements,
          scrollY: window.scrollY,
        });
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
  }, [queryKey, page, reloadToken, revalidateMaxPage]);

  const activeCount = countActiveFilters(filters);
  const hasMore = products.length < totalElements;
  const firstLoad = loading && page === 0;
  const loadingMore = loading && page > 0;

  const activeChips = useMemo(() => {
    const chips: { key: string; label: string; remove: () => void }[] = [];
    if (filters.keyword) chips.push({ key: 'keyword', label: `Từ khóa: ${filters.keyword}`, remove: () => update({ keyword: '' }) });
    if (filters.size) chips.push({ key: 'size', label: `Size ${filters.size}`, remove: () => update({ size: '' }) });
    if (filters.color) chips.push({ key: 'color', label: `Màu ${filters.color}`, remove: () => update({ color: '' }) });
    if (filters.minPrice || filters.maxPrice) {
      const label = filters.minPrice && filters.maxPrice
        ? `${moneyShort(filters.minPrice)} – ${moneyShort(filters.maxPrice)}`
        : filters.minPrice
          ? `Từ ${moneyShort(filters.minPrice)}`
          : `Đến ${moneyShort(filters.maxPrice)}`;
      chips.push({ key: 'price', label, remove: () => update({ minPrice: '', maxPrice: '' }) });
    }
    if (filters.tagId) {
      const tag = tags.find((item) => String(item.id) === filters.tagId);
      chips.push({ key: 'tag', label: tag ? tag.name : 'Thẻ', remove: () => update({ tagId: '' }) });
    }
    if (filters.inStock) chips.push({ key: 'stock', label: 'Còn hàng', remove: () => update({ inStock: false }) });
    return chips;
  }, [filters, tags, update]);

  const resultText = loading && page === 0 ? 'Xem kết quả' : `Xem ${totalElements} sản phẩm`;

  const filterFields = <FilterFields filters={filters} tags={tags} options={options} onChange={update} />;

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <div className="mb-4 flex items-end justify-between gap-3">
        <h1 className="text-2xl font-bold">Sản phẩm</h1>
        <span className="text-sm text-neutral-600" aria-live="polite">
          {firstLoad ? 'Đang tải…' : `${totalElements} sản phẩm`}
        </span>
      </div>

      <div className="-mx-4 mb-4 flex gap-2 overflow-x-auto px-4 pb-1" role="group" aria-label="Danh mục">
        <button
          type="button"
          aria-pressed={filters.categoryId === ''}
          onClick={() => update({ categoryId: '' })}
          className={`${chipBase} ${filters.categoryId === '' ? 'border-neutral-900 bg-neutral-900 text-white' : 'border-neutral-300 bg-white hover:border-neutral-500'}`}
        >
          <span className="text-sm">Tất cả</span>
        </button>
        {categories.map((category) => {
          const active = filters.categoryId === String(category.id);
          return (
            <button
              key={category.id}
              type="button"
              aria-pressed={active}
              onClick={() => update({ categoryId: active ? '' : String(category.id) })}
              className={`${chipBase} ${active ? 'border-neutral-900 bg-neutral-900 text-white' : 'border-neutral-300 bg-white hover:border-neutral-500'}`}
            >
              <span className="text-sm whitespace-nowrap">{category.name}</span>
            </button>
          );
        })}
      </div>

      <div>
        <section aria-label="Kết quả">
          <div className="mb-3 flex items-center justify-between gap-3 md:justify-end">
            <button
              type="button"
              onClick={() => setDrawerOpen(true)}
              className="flex min-h-[44px] items-center gap-2 border border-neutral-300 bg-white px-4 hover:border-neutral-500"
            >
              <SlidersHorizontal className="h-4 w-4" aria-hidden />
              <span className="text-sm font-medium">Bộ lọc</span>
              {activeCount > 0 && (
                <span className="grid h-5 min-w-5 place-items-center rounded-full bg-[#e60012] px-1.5 text-xs text-white">
                  {activeCount}
                </span>
              )}
            </button>
            <div className="flex items-center gap-2">
              <label htmlFor="sort" className="hidden text-sm text-neutral-600 sm:block">Sắp xếp</label>
              <select
                id="sort"
                value={filters.sort}
                onChange={(event) => update({ sort: event.target.value })}
                className="min-h-[44px] border border-neutral-300 bg-white px-3 text-sm"
              >
                {SORT_OPTIONS.map((option) => (
                  <option key={option.value} value={option.value}>{option.label}</option>
                ))}
              </select>
            </div>
          </div>

          {activeChips.length > 0 && (
            <div className="mb-4 flex flex-wrap gap-2">
              {activeChips.map((chip) => (
                <button
                  key={chip.key}
                  type="button"
                  onClick={chip.remove}
                  aria-label={`Bỏ lọc ${chip.label}`}
                  className="inline-flex min-h-[36px] items-center gap-2 bg-neutral-100 px-3 hover:bg-neutral-200"
                >
                  <span className="text-sm">{chip.label}</span>
                  <X className="h-3.5 w-3.5" aria-hidden />
                </button>
              ))}
              <button type="button" onClick={resetAll} className="min-h-[36px] px-2 text-neutral-600 underline">
                <span className="text-sm">Xóa hết</span>
              </button>
            </div>
          )}

          {error && (
            <div className="border border-red-200 bg-red-50 p-4 text-sm text-red-700">
              <p>{error}</p>
              <Button variant="secondary" className="mt-3" onClick={() => setReloadToken((value) => value + 1)}>
                Thử lại
              </Button>
            </div>
          )}

          {!error && firstLoad && (
            <div className="grid grid-cols-2 gap-3 sm:gap-4 md:grid-cols-3 lg:grid-cols-4">
              <ProductSkeletons count={8} />
            </div>
          )}

          {!error && !loading && products.length === 0 && (
            <EmptyState
              title="Không tìm thấy sản phẩm"
              description="Thử bỏ bớt bộ lọc hoặc tìm bằng từ khóa khác."
              actionLabel={activeCount > 0 ? 'Xóa bộ lọc' : undefined}
              onAction={activeCount > 0 ? resetAll : undefined}
            />
          )}

          {!error && !firstLoad && products.length > 0 && (
            <>
              <div className="grid grid-cols-2 gap-3 sm:gap-4 md:grid-cols-3 lg:grid-cols-4">
                {products.map((product) => (
                  <ProductCard key={product.id} product={product} />
                ))}
                {loadingMore && <ProductSkeletons count={4} />}
              </div>

              <div className="mt-8 flex flex-col items-center gap-3">
                <p className="text-sm text-neutral-600">
                  Đã xem {products.length} / {totalElements} sản phẩm
                </p>
                {hasMore && (
                  <Button variant="secondary" className="min-w-[200px]" disabled={loadingMore} onClick={() => setPage((value) => value + 1)}>
                    {loadingMore ? 'Đang tải…' : 'Xem thêm'}
                  </Button>
                )}
              </div>
            </>
          )}
        </section>
      </div>

      <FilterDrawer open={drawerOpen} onClose={() => setDrawerOpen(false)} onReset={resetAll} resultText={resultText}>
        {filterFields}
      </FilterDrawer>
    </div>
  );
}
