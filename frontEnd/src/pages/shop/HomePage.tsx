import { useEffect, useState } from 'react';
import { Link } from 'react-router';

import { readApiError, type Category, type Product } from '../../api/catalog';
import { listNewestProducts, listShopCategories } from '../../api/storefront';
import { ProductCard } from '../../components/shop/ProductCard';
import { Button } from '../../components/ui/Button';
import { Skeleton } from '../../components/ui/Feedback';

export function HomePage() {
  const [products, setProducts] = useState<Product[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadToken, setReloadToken] = useState(0);

  useEffect(() => {
    let cancelled = false;

    const load = async () => {
      setLoading(true);
      setError(null);
      try {
        const [newest, categoryList] = await Promise.all([
          listNewestProducts(8),
          listShopCategories(),
        ]);
        if (cancelled) return;
        setProducts(newest);
        setCategories(categoryList.slice(0, 6));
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
  }, [reloadToken]);

  return (
    <div>
      <section className="bg-neutral-900 text-white">
        <div className="mx-auto flex max-w-7xl flex-col gap-4 px-4 py-14 md:py-20">
          <p className="text-xs font-semibold tracking-[0.3em] text-neutral-400">WELO LIFEWEAR</p>
          <h1 className="max-w-2xl text-3xl font-bold leading-tight md:text-5xl">
            Đơn giản, bền, dễ mặc mỗi ngày.
          </h1>
          <p className="max-w-xl text-sm text-neutral-300 md:text-base">
            Áo, quần và phụ kiện cơ bản cho tủ đồ hằng ngày. Miễn phí giao hàng cho đơn từ 500.000đ.
          </p>
          <div>
            <Link
              to="/products"
              className="inline-flex min-h-[44px] items-center justify-center bg-[#e60012] px-6 text-sm font-semibold text-white hover:brightness-90"
            >
              Xem sản phẩm
            </Link>
          </div>
        </div>
      </section>

      <div className="mx-auto max-w-7xl px-4 py-8">
        {error && (
          <div className="border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            <p>{error}</p>
            <Button variant="secondary" className="mt-3" onClick={() => setReloadToken((value) => value + 1)}>
              Thử lại
            </Button>
          </div>
        )}

        {!error && categories.length > 0 && (
          <section className="mb-10">
            <h2 className="mb-3 text-lg font-bold">Danh mục</h2>
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
              {categories.map((category) => (
                <Link
                  key={category.id}
                  to={`/products?categoryId=${category.id}`}
                  className="flex min-h-[72px] items-center justify-center border border-neutral-200 bg-neutral-50 px-3 text-center text-sm font-medium hover:border-neutral-400"
                >
                  {category.name}
                </Link>
              ))}
            </div>
          </section>
        )}

        <section>
          <div className="mb-3 flex items-end justify-between gap-2">
            <h2 className="text-lg font-bold">Sản phẩm mới</h2>
            <Link to="/products" className="text-sm text-neutral-600 underline">
              Xem tất cả
            </Link>
          </div>

          {!error && loading && (
            <div className="grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4">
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
            <p className="border border-dashed border-neutral-300 p-8 text-center text-sm text-neutral-500">
              Chưa có sản phẩm nào. Quay lại sau nhé.
            </p>
          )}

          {!error && !loading && products.length > 0 && (
            <div className="grid grid-cols-2 gap-4 md:grid-cols-3 lg:grid-cols-4">
              {products.map((product) => (
                <ProductCard key={product.id} product={product} />
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
