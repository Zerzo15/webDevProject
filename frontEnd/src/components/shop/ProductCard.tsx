import { Link } from 'react-router';

import type { Product } from '../../api/catalog';
import { isOutOfStock } from './productStock';

const priceFormatter = new Intl.NumberFormat('vi-VN', {
  style: 'currency',
  currency: 'VND',
  maximumFractionDigits: 0,
});

export function ProductCard({ product }: { product: Product }) {
  const outOfStock = isOutOfStock(product);

  return (
    <Link
      to={`/products/${product.id}`}
      className="group flex flex-col border border-neutral-200 bg-white transition hover:border-neutral-400"
    >
      <div className="relative aspect-[3/4] overflow-hidden bg-neutral-100">
        {product.primaryImageUrl ? (
          <img
            src={product.primaryImageUrl}
            alt={product.name}
            loading="lazy"
            className="h-full w-full object-cover transition group-hover:scale-105"
          />
        ) : (
          <div className="grid h-full place-items-center text-xs font-semibold tracking-[0.3em] text-neutral-400">
            WELO
          </div>
        )}
        {outOfStock && (
          <span className="absolute left-2 top-2 bg-neutral-900 px-2 py-1 text-xs font-semibold text-white">
            Hết hàng
          </span>
        )}
      </div>
      <div className="flex flex-1 flex-col gap-1 p-3">
        {product.categoryName && (
          <span className="text-xs text-neutral-500">{product.categoryName}</span>
        )}
        <h3 className="line-clamp-2 text-sm font-medium leading-snug text-neutral-900">{product.name}</h3>
        <span className="mt-auto pt-1 text-sm font-semibold text-neutral-900">
          {priceFormatter.format(product.basePrice)}
        </span>
      </div>
    </Link>
  );
}
