import type { OrderStep } from '../../api/orderApi';
import { Badge } from '../ui/Feedback';
import { STATUS_COLOR, STATUS_LABEL, describeReason, formatDateTime } from './orderText';

/** Dòng thời gian trạng thái, mới nhất ở dưới cùng. changedBy chỉ có ở API quản trị. */
export function OrderTimeline({ history }: { history: OrderStep[] }) {
  if (history.length === 0) {
    return <p className="text-sm text-neutral-500">Chưa có lịch sử trạng thái.</p>;
  }
  return (
    <ol className="space-y-4 border-l-2 border-neutral-200 pl-4">
      {history.map((step, index) => {
        const reason = describeReason(step.reason);
        return (
          <li key={`${step.changedAt}-${index}`} className="relative">
            <span
              aria-hidden
              className="absolute -left-[22px] top-1.5 h-3 w-3 rounded-full border-2 border-white bg-neutral-900"
            />
            <div className="flex flex-wrap items-center gap-2">
              <Badge color={STATUS_COLOR[step.to]}>{STATUS_LABEL[step.to]}</Badge>
              <time className="text-xs text-neutral-500" dateTime={step.changedAt}>
                {formatDateTime(step.changedAt)}
              </time>
              {step.changedBy && <span className="text-xs text-neutral-500">bởi {step.changedBy}</span>}
            </div>
            {reason && <p className="mt-1 text-sm text-neutral-700">{reason}</p>}
          </li>
        );
      })}
    </ol>
  );
}
