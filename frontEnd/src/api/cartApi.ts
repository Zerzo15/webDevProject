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
const CART_CHANNEL_NAME = 'welo-cart';
const CART_STORAGE_KEY = 'welo:cart:changed';

export function notifyCartChanged(): void {
  window.dispatchEvent(new Event(CART_CHANGED_EVENT));
  try {
    if (typeof BroadcastChannel !== 'undefined') {
      const channel = new BroadcastChannel(CART_CHANNEL_NAME);
      channel.postMessage({ type: 'changed', at: Date.now() });
      channel.close();
    }
  } catch {
    // ignore BroadcastChannel failures
  }
  try {
    localStorage.setItem(CART_STORAGE_KEY, String(Date.now()));
  } catch {
    // ignore storage failures
  }
}

export function subscribeCartChanged(listener: () => void): () => void {
  // BroadcastChannel và storage cùng bắn khi tab khác cập nhật giỏ; khử trùng trong 100ms
  let lastNotifiedAt = 0;
  const trigger = () => {
    const now = Date.now();
    if (now - lastNotifiedAt < 100) return;
    lastNotifiedAt = now;
    listener();
  };
  const onStorage = (event: StorageEvent) => {
    if (event.key === CART_STORAGE_KEY) trigger();
  };
  let channel: BroadcastChannel | null = null;
  try {
    if (typeof BroadcastChannel !== 'undefined') {
      channel = new BroadcastChannel(CART_CHANNEL_NAME);
      channel.onmessage = () => trigger();
    }
  } catch {
    channel = null;
  }
  window.addEventListener(CART_CHANGED_EVENT, trigger);
  window.addEventListener('storage', onStorage);
  return () => {
    window.removeEventListener(CART_CHANGED_EVENT, trigger);
    window.removeEventListener('storage', onStorage);
    channel?.close();
  };
}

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
