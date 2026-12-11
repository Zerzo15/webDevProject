import { useEffect, useMemo, useState } from 'react';
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router';

import { listProductImages, readApiError, type Product, type ProductImage } from '../../api/catalog';
import { addToCart } from '../../api/storefront';
import axiosClient from '../../api/axiosClient';
import { useAuth } from '../../auth/AuthContext';
import { Button } from '../../components/ui/Button';
import { Skeleton, Toast } from '../../components/ui/Feedback';

const priceFormatter = new Intl.NumberFormat('vi-VN', {
  style: 'currency',
  currency: 'VND',
  maximumFractionDigits: 0,
});

export function ProductDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const { user } = useAuth();
  const productId = Number(id);
  const invalidId = !Number.isFinite(productId);
  const requestedColor = searchParams.get('color');
  const requestedSize = searchParams.get('size');

  const [product, setProduct] = useState<Product | null>(null);
  const [images, setImages] = useState<ProductImage[]>([]);
  const [activeImage, setActiveImage] = useState<string | null>(null);
  const [colour, setColour] = useState<string | null>(null);
  const [size, setSize] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [adding, setAdding] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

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

        const validColor = requestedColor && data.variants.some((variant) => variant.color === requestedColor)
          ? requestedColor
          : null;
        const validSize = requestedSize && data.variants.some((variant) => variant.size === requestedSize)
          ? requestedSize
          : null;
        const firstInStock = data.variants.find((variant) => variant.stockQuantity > 0) ?? data.variants[0];
        if (validColor && validSize) {
          setColour(validColor);
          setSize(validSize);
        } else if (validColor) {
          const matched = data.variants.find((v) => v.color === validColor && v.stockQuantity > 0)
            ?? data.variants.find((v) => v.color === validColor);
          setColour(matched?.color ?? null);
          setSize(matched?.size ?? null);
        } else if (validSize) {
          const matched = data.variants.find((v) => v.size === validSize && v.stockQuantity > 0)
            ?? data.variants.find((v) => v.size === validSize);
          setColour(matched?.color ?? null);
          setSize(matched?.size ?? null);
        } else {
          setColour(firstInStock?.color ?? null);
          setSize(firstInStock?.size ?? null);
        }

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
  }, [productId, invalidId, requestedColor, requestedSize]);

  const colours = useMemo(
    () => (product ? [...new Set(product.variants.map((variant) => variant.color))] : []),
    [product],
  );
  const sizes = useMemo(
    () => (product ? [...new Set(product.variants.map((variant) => variant.size))] : []),
    [product],
  );
  const selectedVariant = useMemo(
    () => product?.variants.find((variant) => variant.color === colour && variant.size === size) ?? null,
    [product, colour, size],
  );

  const soldOut = !selectedVariant || selectedVariant.stockQuantity <= 0;
  const hasAnyInStock = useMemo(
    () => product?.variants.some((variant) => variant.stockQuantity > 0) ?? false,
    [product],
  );
  const isCustomer = user?.role === 'CUSTOMER';

  const showToast = (message: string) => {
    setToast(message);
    window.setTimeout(() => setToast(null), 2500);
  };

  /** Chưa đăng nhập: sang trang đăng nhập, xong quay lại đúng sản phẩm và biến thể đang chọn. */
  const goToLogin = () => {
    const params = new URLSearchParams(location.search);
    if (colour) params.set('color', colour);
    if (size) params.set('size', size);
    const search = params.toString();
    navigate('/login', {
      state: {
        from: {
          pathname: location.pathname,
          search: search ? `?${search}` : '',
          hash: location.hash,
        },
      },
    });
  };

  const handleAddToCart = async () => {
    if (!selectedVariant) return;
    if (!user) {
      goToLogin();
      return;
    }
    if (!isCustomer) return;
    setAdding(true);
    try {
      await addToCart(selectedVariant.id, 1);
      showToast('Đã thêm vào giỏ hàng.');
    } catch (addError) {
      showToast(readApiError(addError).message);
    } finally {
      setAdding(false);
    }
  };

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
        <Skeleton className="aspect-[3/4] w-full rounded-none" />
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
          <div className="aspect-[3/4] overflow-hidden border border-neutral-200 bg-neutral-100">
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
                  aria-label={image.originalFilename}
                  className={`aspect-[3/4] w-16 shrink-0 overflow-hidden border ${
                    activeImage === image.imageUrl ? 'border-neutral-900' : 'border-neutral-200'
                  }`}
                >
                  <img src={image.imageUrl} alt={image.originalFilename} className="h-full w-full object-cover" />
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="flex flex-col gap-4">
          {product.categoryName && <span className="text-sm text-neutral-500">{product.categoryName}</span>}
          <h1 className="text-2xl font-bold">{product.name}</h1>
          <p className="text-xl font-semibold">{priceFormatter.format(product.basePrice)}</p>
          {product.description && <p className="text-sm leading-relaxed text-neutral-700">{product.description}</p>}

          {colours.length > 0 && (
            <div>
              <p className="mb-2 text-sm font-medium">Màu</p>
              <div className="flex flex-wrap gap-2">
                {colours.map((value) => (
                  <button
                    key={value}
                    type="button"
                    onClick={() => setColour(value)}
                    aria-pressed={colour === value}
                    className={`min-h-[44px] border px-3 text-sm ${
                      colour === value ? 'border-neutral-900 bg-neutral-900 text-white' : 'border-neutral-300'
                    }`}
                  >
                    {value}
                  </button>
                ))}
              </div>
            </div>
          )}

          {sizes.length > 0 && (
            <div>
              <p className="mb-2 text-sm font-medium">Kích cỡ</p>
              <div className="flex flex-wrap gap-2">
                {sizes.map((value) => {
                  const variant = product.variants.find((item) => item.color === colour && item.size === value);
                  const unavailable = !variant || variant.stockQuantity <= 0;
                  return (
                    <button
                      key={value}
                      type="button"
                      onClick={() => setSize(value)}
                      aria-pressed={size === value}
                      className={`min-h-[44px] min-w-[44px] border px-3 text-sm ${
                        size === value ? 'border-neutral-900 bg-neutral-900 text-white' : 'border-neutral-300'
                      } ${unavailable ? 'opacity-40' : ''}`}
                    >
                      {value}
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          <p className={`text-sm ${soldOut ? 'text-red-700' : 'text-neutral-600'}`}>
            {soldOut
              ? (hasAnyInStock
                ? 'Hết hàng cho lựa chọn này. Vui lòng chọn màu hoặc kích cỡ khác.'
                : 'Hết hàng cho lựa chọn này.')
              : `Còn ${selectedVariant.stockQuantity} sản phẩm.`}
          </p>

          {isCustomer && (
            <Button className="w-full md:w-auto" onClick={() => void handleAddToCart()} disabled={soldOut} isLoading={adding}>
              Thêm vào giỏ
            </Button>
          )}
          {!user && (
            <Button className="w-full md:w-auto" variant="secondary" disabled={soldOut} onClick={goToLogin}>
              Đăng nhập để mua
            </Button>
          )}
          {user && !isCustomer && (
            <p className="text-sm text-neutral-600">Chỉ tài khoản khách hàng mới có thể mua hàng.</p>
          )}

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
        </div>
      </div>

      <Toast message={toast} />
    </div>
  );
}
