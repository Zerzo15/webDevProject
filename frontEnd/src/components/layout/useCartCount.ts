import { useEffect, useState } from 'react';

import { CART_CHANGED_EVENT, getCart } from '../../api/cartApi';

/** Tổng số lượng trong giỏ của customer; các vai trò khác luôn là 0. */
export function useCartCount(enabled: boolean): number {
  const [count, setCount] = useState(0);

  useEffect(() => {
    if (!enabled) return;
    let cancelled = false;
    const load = () => {
      getCart()
        .then((cart) => {
          if (!cancelled) setCount(cart.items.reduce((sum, item) => sum + item.quantity, 0));
        })
        .catch(() => undefined);
    };
    load();
    window.addEventListener(CART_CHANGED_EVENT, load);
    return () => {
      cancelled = true;
      window.removeEventListener(CART_CHANGED_EVENT, load);
    };
  }, [enabled]);

  return enabled ? count : 0;
}
