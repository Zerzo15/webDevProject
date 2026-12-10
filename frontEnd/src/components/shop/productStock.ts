import type { Product } from '../../api/catalog';

/** True when the product has no variant, or no variant has stock left. */
export function isOutOfStock(product: Product): boolean {
  return product.variants.length === 0 || product.variants.every((variant) => variant.stockQuantity <= 0);
}
