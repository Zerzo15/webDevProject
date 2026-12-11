import axiosClient from './axiosClient';
import { notifyCartChanged } from './cartApi';
import { listCategories, listProducts, type Category, type Product } from './catalog';

/**
 * Storefront reads. The backend only accepts page sizes 10/20/50/100, so a
 * "show 8" request asks for 10 and trims the list here.
 */
export async function listNewestProducts(limit = 8): Promise<Product[]> {
  const response = await listProducts({
    page: 0,
    size: 10,
    sorts: [{ field: 'createdAt', direction: 'desc' }],
  });
  return response.content.slice(0, limit);
}

export async function listShopCategories(): Promise<Category[]> {
  const response = await listCategories({
    page: 0,
    size: 100,
    sorts: [{ field: 'displayOrder', direction: 'asc' }],
    active: true,
  });
  return response.content;
}

/** Adds one variant to the signed-in customer's cart (CUSTOMER role only). */
export async function addToCart(variantId: number, quantity = 1): Promise<void> {
  await axiosClient.post('/cart/items', { variantId, quantity });
  notifyCartChanged();
}

export type ShippingPolicy = {
  flatFee: number;
  freeThreshold: number;
};

let cachedShippingPolicy: Promise<ShippingPolicy> | null = null;

/** Chính sách phí ship từ server; nếu lỗi mạng thì dùng giá trị mặc định. */
export function getShippingPolicy(): Promise<ShippingPolicy> {
  if (!cachedShippingPolicy) {
    cachedShippingPolicy = axiosClient
      .get<ShippingPolicy>('/checkout/shipping-policy')
      .then((response) => response.data)
      .catch(() => ({ flatFee: 30000, freeThreshold: 500000 }));
  }
  return cachedShippingPolicy;
}
