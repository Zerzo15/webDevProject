import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { listMyOrders, type OrderPage, type OrderStatus, type OrderSummary } from '../api/orderApi';
import { getApiErrorMessage } from '../api/errorUtils';
import { Button } from '../components/ui/Button';
import { DataTable, type DataTableColumn, type SortState } from '../components/ui/DataTable';
import { Badge } from '../components/ui/Feedback';
import { FilterPanel } from '../components/ui/FilterPanel';
import { Select } from '../components/ui/FormControls';
import { ALL_STATUSES, STATUS_COLOR, STATUS_LABEL, formatDateTime } from '../components/order/orderText';
import { money } from '../components/voucher/voucherText';

const DEFAULT_SORTS: SortState[] = [{ field: 'createdAt', direction: 'desc' }];

const COLUMNS: DataTableColumn<OrderSummary>[] = [
  {
    id: 'id',
    header: 'Mã đơn',
    sortField: 'id',
    render: (row) => (
      <Link to={`/orders/${row.id}`} className="font-semibold underline">#{row.id}</Link>
    ),
  },
  { id: 'createdAt', header: 'Ngày đặt', sortField: 'createdAt', render: (row) => formatDateTime(row.createdAt) },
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
    id: 'status',
    header: 'Trạng thái',
    render: (row) => <Badge color={STATUS_COLOR[row.status]}>{STATUS_LABEL[row.status]}</Badge>,
  },
];

export function MyOrdersPage() {
  const [status, setStatus] = useState<OrderStatus | ''>('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [sorts, setSorts] = useState<SortState[]>(DEFAULT_SORTS);
  const [data, setData] = useState<OrderPage<OrderSummary> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let cancelled = false;
    // eslint-disable-next-line react-hooks/set-state-in-effect -- bắt đầu tải: bật trạng thái chờ
    setLoading(true);
    listMyOrders({ page, size, sorts, status: status || undefined })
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
  }, [page, size, sorts, status, reloadKey]);

  const reset = () => {
    setStatus('');
    setSorts(DEFAULT_SORTS);
    setPage(0);
  };

  return (
    <div className="mx-auto max-w-5xl space-y-4 p-4 sm:p-6">
      <h1 className="text-2xl font-bold">Đơn hàng của tôi</h1>

      <FilterPanel onReset={reset} activeCount={status ? 1 : 0}>
        <Select
          label="Trạng thái"
          value={status}
          onChange={(event) => {
            setStatus(event.target.value as OrderStatus | '');
            setPage(0);
          }}
        >
          <option value="">Tất cả</option>
          {ALL_STATUSES.map((value) => (
            <option key={value} value={value}>{STATUS_LABEL[value]}</option>
          ))}
        </Select>
      </FilterPanel>

      {error && (
        <div role="alert" className="flex flex-wrap items-center gap-3 text-sm text-red-600">
          {error}
          <Button variant="secondary" onClick={() => setReloadKey((value) => value + 1)}>Thử lại</Button>
        </div>
      )}

      <DataTable
        rows={data?.content ?? []}
        columns={COLUMNS}
        rowKey={(row) => row.id}
        sorts={sorts}
        onSortsChange={(next) => {
          setSorts(next);
          setPage(0);
        }}
        page={page}
        size={size}
        totalElements={data?.totalElements ?? 0}
        from={data?.from ?? 0}
        to={data?.to ?? 0}
        loading={loading}
        onPageChange={setPage}
        onSizeChange={(next) => {
          setSize(next);
          setPage(0);
        }}
        emptyTitle="Chưa có đơn hàng nào"
        emptyDescription={status ? 'Không có đơn nào ở trạng thái này. Thử chọn trạng thái khác.' : 'Đơn bạn đặt sẽ hiện ở đây.'}
      />
    </div>
  );
}
