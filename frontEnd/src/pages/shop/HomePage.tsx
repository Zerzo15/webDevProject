import { useEffect, useState } from 'react';
import { Link } from 'react-router';

import { listProducts, readApiError, type Category, type Product } from '../../api/catalog';
import { getShippingPolicy, listNewestProducts, listShopCategories } from '../../api/storefront';
import { CategoryTile } from '../../components/shop/CategoryTile';
import { ProductCard } from '../../components/shop/ProductCard';
import { Button } from '../../components/ui/Button';
import { Skeleton } from '../../components/ui/Feedback';

export function HomePage() {
  const [products, setProducts] = useState<Product[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadToken, setReloadToken] = useState(0);
  const [categoryImages, setCategoryImages] = useState<Record<number, string>>({});
  const [freeThreshold, setFreeThreshold] = useState<number>(500000);

  useEffect(() => {
    void getShippingPolicy().then((policy) => setFreeThreshold(policy.freeThreshold));
  }, []);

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

  // Ảnh thẻ danh mục: lấy ảnh chính của sản phẩm mới nhất trong từng danh mục.
  useEffect(() => {
    if (categories.length === 0) return;
    let cancelled = false;
    Promise.allSettled(
      categories.map((category) =>
        listProducts({
          page: 0,
          size: 10,
          sorts: [{ field: 'createdAt', direction: 'desc' }],
          categoryId: category.id,
        }).then((response) => [category.id, response.content.find((item) => item.primaryImageUrl)?.primaryImageUrl] as const),
      ),
    ).then((results) => {
      if (cancelled) return;
      const images: Record<number, string> = {};
      results.forEach((result) => {
        if (result.status === 'fulfilled' && result.value[1]) images[result.value[0]] = result.value[1];
      });
      setCategoryImages(images);
    });
    return () => {
      cancelled = true;
    };
  }, [categories]);

  const heroImages = products.filter((product) => product.primaryImageUrl).slice(0, 4);

  return (
    <div>
      <section className="bg-neutral-900 text-white">
        <div className="mx-auto grid max-w-7xl items-center gap-8 px-4 py-10 md:grid-cols-2 md:py-16">
          <div className="flex flex-col gap-4">
            <p className="text-xs font-semibold tracking-[0.3em] text-neutral-400">WELO LIFEWEAR</p>
            <h1 className="max-w-2xl text-3xl font-bold leading-tight md:text-5xl">
              Đơn giản, bền, dễ mặc mỗi ngày.
            </h1>
            <p className="max-w-xl text-sm text-neutral-300 md:text-base">
              Áo, quần và phụ kiện cơ bản cho tủ đồ hằng ngày.
              {freeThreshold > 0 ? ` Miễn phí giao hàng cho đơn từ ${freeThreshold.toLocaleString('vi-VN')}đ.` : ''}
            </p>
            <div>
              <Link
                to="/products"
                className="inline-flex min-h-[48px] items-center justify-center bg-[#e60012] px-8 hover:brightness-90"
              >
                <span className="text-sm font-semibold">Xem sản phẩm</span>
              </Link>
            </div>
          </div>

          {heroImages.length > 0 && (
            <div className="grid grid-cols-4 gap-2 md:max-w-xs md:grid-cols-2 md:justify-self-end md:gap-3 md:pb-6" aria-hidden="true">
              {heroImages.map((product, index) => (
                <Link
                  key={product.id}
                  to={`/products/${product.id}`}
                  tabIndex={-1}
                  className={`block aspect-[3/4] overflow-hidden bg-neutral-800 ${index % 2 === 1 ? 'md:translate-y-6' : ''}`}
                >
                  <img src={product.primaryImageUrl ?? ''} alt="" className="h-full w-full object-cover" />
                </Link>
              ))}
            </div>
          )}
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
                <CategoryTile key={category.id} category={category} imageUrl={categoryImages[category.id]} />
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
