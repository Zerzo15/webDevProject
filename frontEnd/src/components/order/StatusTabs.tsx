import type { OrderStatus } from '../../api/orderApi';
import { ALL_STATUSES, STATUS_LABEL } from './orderText';

type Props = {
  value: OrderStatus | '';
  onChange: (value: OrderStatus | '') => void;
  /** Số đơn theo trạng thái; không truyền thì không hiện số. */
  counts?: Partial<Record<OrderStatus, number>>;
  /** Trạng thái nào được hiện, theo thứ tự. Mặc định là tất cả. */
  statuses?: OrderStatus[];
};

/** Hàng tab lọc đơn theo trạng thái; cuộn ngang trên điện thoại. */
export function StatusTabs({ value, onChange, counts, statuses = ALL_STATUSES }: Props) {
  const tabs: { key: OrderStatus | ''; label: string }[] = [
    { key: '', label: 'Tất cả' },
    ...statuses.map((status) => ({ key: status, label: STATUS_LABEL[status] })),
  ];
  return (
    <div role="tablist" aria-label="Trạng thái đơn hàng" className="flex gap-1 overflow-x-auto border-b border-neutral-200">
      {tabs.map((tab) => {
        const selected = tab.key === value;
        const count = tab.key === '' ? undefined : counts?.[tab.key];
        return (
          <button
            key={tab.key || 'all'}
            type="button"
            role="tab"
            aria-selected={selected}
            onClick={() => onChange(tab.key)}
            className={`-mb-px flex min-h-[44px] shrink-0 items-center gap-1.5 border-b-2 px-3 text-sm whitespace-nowrap ${
              selected ? 'border-neutral-900 font-medium text-neutral-900' : 'border-transparent text-neutral-600 hover:text-neutral-900'
            }`}
          >
            {tab.label}
            {count !== undefined && (
              <span className="rounded-full bg-neutral-100 px-1.5 text-xs text-neutral-700">{count}</span>
            )}
          </button>
        );
      })}
    </div>
  );
}
