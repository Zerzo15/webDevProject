import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';

import { listProductImages, readApiError, type Product, type ProductImage } from '../../api/catalog';
import axiosClient from '../../api/axiosClient';
import { Button } from '../../components/ui/Button';
import { Skeleton } from '../../components/ui/Feedback';

const priceFormatter = new Intl.NumberFormat('vi-VN', {
  style: 'currency',
  currency: 'VND',
  maximumFractionDigits: 0,
});

export function ProductDetailPage() {
  const { id } = useParams();
  const productId = Number(id);
  const invalidId = !Number.isFinite(productId);

  const [product, setProduct] = useState<Product | null>(null);
  const [images, setImages] = useState<ProductImage[]>([]);
  const [activeImage, setActiveImage] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (invalidId) return;
    let cancelled = false;

    const load = async () => {
      setLoading(true);
      setError(null);
      try {
        const { data } = await axiosClient.get<Product>(`/products/${productId}`);
        if (cancelled) return;
        setProduct(data);
        setActiveImage(data.primaryImageUrl);
        try {
          const imageList = await listProductImages(productId);
          if (!cancelled) setImages(imageList);
        } catch {
          if (!cancelled) setImages([]);
        }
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
  }, [productId, invalidId]);

  if (invalidId) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-12 text-center">
        <p className="text-sm text-red-700">Sản phẩm không tồn tại.</p>
        <Link to="/products" className="mt-4 inline-block text-sm underline">
          Về danh sách sản phẩm
        </Link>
      </div>
    );
  }

  if (loading) {
    return (
      <div className="mx-auto grid max-w-7xl gap-6 px-4 py-8 md:grid-cols-2">
        <Skeleton className="aspect-square w-full rounded-none" />
        <div className="space-y-3">
          <Skeleton className="h-6 w-2/3" />
          <Skeleton className="h-5 w-1/3" />
          <Skeleton className="h-24 w-full" />
        </div>
      </div>
    );
  }

  if (error || !product) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-12 text-center">
        <p className="text-sm text-red-700">{error ?? 'Không tìm thấy sản phẩm.'}</p>
        <Link to="/products" className="mt-4 inline-block text-sm underline">
          Về danh sách sản phẩm
        </Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <nav className="mb-4 text-sm text-neutral-500">
        <Link to="/" className="hover:underline">
          Trang chủ
        </Link>
        <span className="px-2">/</span>
        <Link to="/products" className="hover:underline">
          Sản phẩm
        </Link>
        <span className="px-2">/</span>
        <span className="text-neutral-900">{product.name}</span>
      </nav>

      <div className="grid gap-8 md:grid-cols-2">
        <div>
          <div className="aspect-square overflow-hidden border border-neutral-200 bg-neutral-100">
            {activeImage ? (
              <img src={activeImage} alt={product.name} className="h-full w-full object-cover" />
            ) : (
              <div className="grid h-full place-items-center text-xs font-semibold tracking-[0.3em] text-neutral-400">
                WELO
              </div>
            )}
          </div>
          {images.length > 1 && (
            <div className="mt-3 flex gap-2 overflow-x-auto">
              {images.map((image) => (
                <button
                  key={image.id}
                  type="button"
                  onClick={() => setActiveImage(image.imageUrl)}
                  className={`h-20 w-16 shrink-0 overflow-hidden border ${
                    activeImage === image.imageUrl ? 'border-neutral-900' : 'border-neutral-200'
                  }`}
                >
                  <img src={image.imageUrl} alt={image.originalFilename} className="h-full w-full object-cover" />
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="flex flex-col gap-3">
          {product.categoryName && <span className="text-sm text-neutral-500">{product.categoryName}</span>}
          <h1 className="text-2xl font-bold">{product.name}</h1>
          <p className="text-xl font-semibold">{priceFormatter.format(product.basePrice)}</p>
          {product.description && <p className="text-sm leading-relaxed text-neutral-700">{product.description}</p>}

          <dl className="grid grid-cols-2 gap-2 border-t border-neutral-200 pt-3 text-sm">
            {product.brand && (
              <>
                <dt className="text-neutral-500">Thương hiệu</dt>
                <dd>{product.brand}</dd>
              </>
            )}
            {product.material && (
              <>
                <dt className="text-neutral-500">Chất liệu</dt>
                <dd>{product.material}</dd>
              </>
            )}
            <dt className="text-neutral-500">Khối lượng</dt>
            <dd>{product.weightGrams} g</dd>
          </dl>

          {product.tags.length > 0 && (
            <div className="flex flex-wrap gap-2">
              {product.tags.map((tag) => (
                <span key={tag.id} className="bg-neutral-100 px-2 py-1 text-xs text-neutral-700">
                  {tag.name}
                </span>
              ))}
            </div>
          )}

          <Button className="mt-2 w-full md:w-auto" disabled>
            Thêm vào giỏ
          </Button>
          <p className="text-xs text-neutral-500">Chọn màu và kích cỡ sẽ có ở bước tiếp theo.</p>
        </div>
      </div>
    </div>
  );
}
