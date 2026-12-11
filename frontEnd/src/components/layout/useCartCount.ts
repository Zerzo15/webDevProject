import { useEffect, useState } from 'react';

import { getCart, subscribeCartChanged } from '../../api/cartApi';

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
    const unsubscribe = subscribeCartChanged(load);
    return () => {
      cancelled = true;
      unsubscribe();
    };
  }, [enabled]);

  return enabled ? count : 0;
}
