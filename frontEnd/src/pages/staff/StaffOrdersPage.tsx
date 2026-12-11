import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { getApiErrorMessage } from '../../api/errorUtils';
import {
  listAdminOrders,
  type AdminOrderSummary,
  type OrderPage,
  type OrderStatus,
} from '../../api/orderApi';
import { StatusTabs } from '../../components/order/StatusTabs';
import { STATUS_COLOR, STATUS_LABEL, formatDateTime } from '../../components/order/orderText';
import { Button } from '../../components/ui/Button';
import { DataTable, type DataTableColumn, type SortState } from '../../components/ui/DataTable';
import { Badge } from '../../components/ui/Feedback';
import { FilterPanel } from '../../components/ui/FilterPanel';
import { Input, Select } from '../../components/ui/FormControls';
import { money } from '../../components/voucher/voucherText';

const DEFAULT_SORTS: SortState[] = [{ field: 'createdAt', direction: 'desc' }];

const COLUMNS: DataTableColumn<AdminOrderSummary>[] = [
  {
    id: 'id',
    header: 'Mã đơn',
    sortField: 'id',
    render: (row) => <Link to={`/staff/orders/${row.id}`} className="font-semibold underline">#{row.id}</Link>,
  },
  { id: 'createdAt', header: 'Ngày đặt', sortField: 'createdAt', render: (row) => formatDateTime(row.createdAt) },
  {
    id: 'customer',
    header: 'Khách hàng',
    render: (row) => (
      <div className="min-w-0">
        <p className="truncate font-medium">{row.recipientName}</p>
        <p className="truncate text-xs text-neutral-500">{row.customerEmail}</p>
      </div>
    ),
  },
  { id: 'items', header: 'Số món', render: (row) => row.itemCount },
  {
    id: 'total',
    header: 'Tổng tiền',
    sortField: 'totalAmount',
    className: 'text-right',
    headerClassName: 'text-right',
    render: (row) => money(row.total),
  },
  {
    id: 'payment',
    header: 'Thanh toán',
    render: (row) => (
      <div className="space-y-1">
        <p>{row.paymentMethod === 'BANK_TRANSFER' ? 'Chuyển khoản' : 'COD'}</p>
        {row.paymentMethod === 'BANK_TRANSFER' && (
          <Badge color={row.paymentStatus === 'PAID' ? 'green' : 'amber'}>
            {row.paymentStatus === 'PAID' ? 'Đã thanh toán' : 'Chưa thanh toán'}
          </Badge>
        )}
      </div>
    ),
  },
  {
    id: 'status',
    header: 'Trạng thái',
    sortField: 'status',
    render: (row) => <Badge color={STATUS_COLOR[row.status]}>{STATUS_LABEL[row.status]}</Badge>,
  },
];

/** Ô ngày (yyyy-mm-dd, giờ máy) → mốc ISO; để trống thì không lọc. */
const startOfDay = (value: string) => (value ? new Date(`${value}T00:00:00`).toISOString() : undefined);
const endOfDay = (value: string) => (value ? new Date(`${value}T23:59:59.999`).toISOString() : undefined);
/** Các tab trạng thái, theo thứ tự xử lý. */
const TAB_STATUSES: OrderStatus[] = ['PENDING_CONFIRMATION', 'AWAITING_PICKUP', 'SHIPPING', 'DELIVERED', 'RETURNING', 'COMPLETED', 'CANCELLED'];

const toNumber = (value: string) => (value.trim() === '' ? undefined : Number(value));

export function StaffOrdersPage() {
  const [status, setStatus] = useState<OrderStatus | ''>('');
  const [keyword, setKeyword] = useState('');
  const [debouncedKeyword, setDebouncedKeyword] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [minTotal, setMinTotal] = useState('');
  const [maxTotal, setMaxTotal] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('');

  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [sorts, setSorts] = useState<SortState[]>(DEFAULT_SORTS);
  const [data, setData] = useState<OrderPage<AdminOrderSummary> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  const dateRangeInvalid = Boolean(from && to && from > to);
  const min = toNumber(minTotal);
  const max = toNumber(maxTotal);
  const totalInvalid = (min != null && (Number.isNaN(min) || min < 0))
    || (max != null && (Number.isNaN(max) || max < 0))
    || (min != null && max != null && min > max);
  const filtersInvalid = dateRangeInvalid || totalInvalid;

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedKeyword(keyword);
      setPage(0);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [keyword]);

  useEffect(() => {
    if (filtersInvalid) return;
    let cancelled = false;
    // eslint-disable-next-line react-hooks/set-state-in-effect -- bắt đầu tải: bật trạng thái chờ
    setLoading(true);
    listAdminOrders({
      page,
      size,
      sorts,
      status: status || undefined,
      from: startOfDay(from),
      to: endOfDay(to),
      minTotal: min,
      maxTotal: max,
      paymentMethod: paymentMethod || undefined,
      keyword: debouncedKeyword,
    })
      .then((result) => {
        if (cancelled) return;
        setData(result);
        setError(null);
      })
      .catch((cause) => {
        if (!cancelled) setError(getApiErrorMessage(cause, 'Không tải được danh sách đơn hàng.'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page, size, sorts, status, from, to, min, max, paymentMethod, debouncedKeyword, filtersInvalid, reloadKey]);

  // Số đơn theo từng trạng thái cho các tab (mỗi trạng thái một lần gọi, chỉ lấy tổng).
  const [counts, setCounts] = useState<Partial<Record<OrderStatus, number>>>({});
  useEffect(() => {
    let cancelled = false;
    Promise.all(
      TAB_STATUSES.map((value) =>
        listAdminOrders({ page: 0, size: 10, sorts: DEFAULT_SORTS, status: value })
          .then((result) => [value, result.totalElements] as const)
          .catch(() => [value, undefined] as const),
      ),
    ).then((entries) => {
      if (cancelled) return;
      setCounts(Object.fromEntries(entries.filter(([, count]) => count !== undefined)));
    });
    return () => {
      cancelled = true;
    };
  }, [reloadKey]);

  const changeFilter = <T,>(setter: (value: T) => void) => (value: T) => {
    setter(value);
    setPage(0);
  };

  const reset = () => {
    setStatus('');
    setKeyword('');
    setDebouncedKeyword('');
    setFrom('');
    setTo('');
    setMinTotal('');
    setMaxTotal('');
    setPaymentMethod('');
    setSorts(DEFAULT_SORTS);
    setPage(0);
  };

  const activeCount = [status, debouncedKeyword, from, to, minTotal, maxTotal, paymentMethod]
    .filter((value) => value !== '').length;

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold">Quản lý đơn hàng</h1>

      <StatusTabs value={status} onChange={changeFilter(setStatus)} counts={counts} statuses={TAB_STATUSES} />

      <FilterPanel onReset={reset} activeCount={activeCount}>
        <Input
          label="Tìm theo mã đơn hoặc email"
          value={keyword}
          onChange={(event) => setKeyword(event.target.value)}
          placeholder="Ví dụ: 120 hoặc an@example.com"
        />
        <Select
          label="Thanh toán"
          value={paymentMethod}
          onChange={(event) => changeFilter(setPaymentMethod)(event.target.value)}
        >
          <option value="">Tất cả</option>
          <option value="COD">COD</option>
        </Select>
        <Input
          label="Từ ngày"
          type="date"
          value={from}
          error={dateRangeInvalid ? 'Ngày bắt đầu phải trước ngày kết thúc' : undefined}
          onChange={(event) => changeFilter(setFrom)(event.target.value)}
        />
        <Input
          label="Đến ngày"
          type="date"
          value={to}
          onChange={(event) => changeFilter(setTo)(event.target.value)}
        />
        <Input
          label="Tổng tiền từ (đ)"
          type="number"
          min={0}
          inputMode="numeric"
          value={minTotal}
          error={totalInvalid ? 'Khoảng tiền không hợp lệ' : undefined}
          onChange={(event) => changeFilter(setMinTotal)(event.target.value)}
        />
        <Input
          label="Tổng tiền đến (đ)"
          type="number"
          min={0}
          inputMode="numeric"
          value={maxTotal}
          onChange={(event) => changeFilter(setMaxTotal)(event.target.value)}
        />
      </FilterPanel>

      {error && (
        <div role="alert" className="flex flex-wrap items-center gap-3 text-sm text-red-600">
          {error}
          <Button variant="secondary" onClick={() => setReloadKey((value) => value + 1)}>Thử lại</Button>
        </div>
      )}

      <DataTable
        rows={filtersInvalid ? [] : data?.content ?? []}
        columns={COLUMNS}
        rowKey={(row) => row.id}
        sorts={sorts}
        onSortsChange={(next) => {
          setSorts(next);
          setPage(0);
        }}
        page={page}
        size={size}
        totalElements={filtersInvalid ? 0 : data?.totalElements ?? 0}
        from={filtersInvalid ? 0 : data?.from ?? 0}
        to={filtersInvalid ? 0 : data?.to ?? 0}
        loading={loading && !filtersInvalid}
        onPageChange={setPage}
        onSizeChange={(next) => {
          setSize(next);
          setPage(0);
        }}
        emptyTitle="Không có đơn hàng nào"
        emptyDescription="Thử đổi hoặc đặt lại bộ lọc."
      />
    </div>
  );
}
