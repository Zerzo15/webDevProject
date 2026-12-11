import axiosClient from './axiosClient';

export type CartItemStatus = 'AVAILABLE' | 'INSUFFICIENT_STOCK' | 'OUT_OF_STOCK' | 'DISCONTINUED';

export type CartItem = {
  id: number;
  variantId: number;
  productId: number;
  productName: string;
  size: string;
  color: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
  /** Số lượng nhiều nhất đang mua được. */
  maxQuantity: number;
  canIncrease: boolean;
  status: CartItemStatus;
};

/** subtotal chỉ cộng các món AVAILABLE. */
export type Cart = {
  items: CartItem[];
  subtotal: number;
};

export const CART_CHANGED_EVENT = 'cart:changed';
const notifyCartChanged = () => window.dispatchEvent(new Event(CART_CHANGED_EVENT));

export const getCart = async () => (await axiosClient.get<Cart>('/cart')).data;

/** quantity là số lượng MỚI của món, không phải số cộng thêm. */
export const updateCartItem = async (itemId: number, quantity: number) => {
  const cart = (await axiosClient.put<Cart>(`/cart/items/${itemId}`, { quantity })).data;
  notifyCartChanged();
  return cart;
};

export const removeCartItem = async (itemId: number) => {
  const cart = (await axiosClient.delete<Cart>(`/cart/items/${itemId}`)).data;
  notifyCartChanged();
  return cart;
};
