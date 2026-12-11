import type { OrderStatus } from '../../api/orderApi';

const STEPS: { status: OrderStatus; label: string }[] = [
  { status: 'PENDING_CONFIRMATION', label: 'Đặt hàng' },
  { status: 'AWAITING_PICKUP', label: 'Đã xác nhận' },
  { status: 'SHIPPING', label: 'Đang giao' },
  { status: 'DELIVERED', label: 'Đã giao' },
  { status: 'COMPLETED', label: 'Hoàn tất' },
];

/** Thanh tiến trình đơn. Đơn đã hủy hoặc đang hoàn hàng không đi theo đường này nên không hiện. */
export function OrderProgress({ status }: { status: OrderStatus }) {
  const current = STEPS.findIndex((step) => step.status === status);
  if (current < 0) return null;
  return (
    <ol aria-label="Tiến trình đơn hàng" className="flex">
      {STEPS.map((step, index) => {
        const done = index < current;
        const now = index === current;
        return (
          <li
            key={step.status}
            aria-current={now ? 'step' : undefined}
            className={`relative flex-1 text-center text-[11px] sm:text-xs ${done || now ? 'text-neutral-900' : 'text-neutral-400'} ${now ? 'font-medium' : ''}`}
          >
            {index > 0 && (
              <span aria-hidden className={`absolute left-[-50%] top-[5px] h-0.5 w-full ${index <= current ? 'bg-neutral-900' : 'bg-neutral-200'}`} />
            )}
            <span
              aria-hidden
              className={`relative z-10 mx-auto mb-1 block h-3 w-3 rounded-full ${now ? 'bg-blue-600 ring-4 ring-blue-100' : done ? 'bg-neutral-900' : 'bg-neutral-200'}`}
            />
            {step.label}
          </li>
        );
      })}
    </ol>
  );
}
