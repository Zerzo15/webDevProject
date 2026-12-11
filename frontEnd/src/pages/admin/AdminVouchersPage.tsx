import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  createAdminVoucher,
  deleteAdminVoucher,
  listAdminVouchers,
  purgeAdminVoucher,
  restoreAdminVoucher,
  updateAdminVoucher,
  type AdminVoucher,
  type AdminVoucherPayload,
} from '../../api/adminVoucherApi';
import { readApiError } from '../../api/catalog';
import type { VoucherType } from '../../api/voucherApi';
import { FormBanner } from '../../components/forms/FormFeedback';
import { Button } from '../../components/ui/Button';
import { DataTable, type DataTableColumn, type SortState } from '../../components/ui/DataTable';
import { Badge, Toast } from '../../components/ui/Feedback';
import { FilterPanel } from '../../components/ui/FilterPanel';
import { Checkbox, Input, Select } from '../../components/ui/FormControls';
import { ConfirmDialog, Modal } from '../../components/ui/Modal';
import { money } from '../../components/voucher/voucherText';

const TYPE_LABELS: Record<VoucherType, string> = {
  PERCENT: 'Giảm theo %',
  FIXED_AMOUNT: 'Giảm số tiền',
  FREESHIP: 'Miễn phí vận chuyển',
};

/** Backend tạo voucher chỉ cho hiệu lực tối đa 2 tháng kể từ lúc tạo. */
const MAX_VALID_DAYS = 60;

type FilterValues = {
  code: string;
  type: string;
  active: string;
  validFrom: string;
  validTo: string;
  minOrderFrom: string;
  minOrderTo: string;
};

const EMPTY_FILTERS: FilterValues = {
  code: '', type: '', active: '', validFrom: '', validTo: '', minOrderFrom: '', minOrderTo: '',
};

type FormValues = {
  code: string;
  type: VoucherType;
  discountValue: string;
  maxDiscountAmount: string;
  minOrderAmount: string;
  startDate: string;
  endDate: string;
  usageLimit: string;
  active: boolean;
};

type FormErrors = Partial<Record<keyof FormValues, string>>;
type ConfirmState = { voucher: AdminVoucher; mode: 'delete' | 'restore' | 'purge' };

/** Giá trị cho <input type="datetime-local"> theo giờ máy người dùng. */
const toLocalInput = (date: Date) => {
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
};

const emptyForm = (): FormValues => {
  const now = new Date();
  const end = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000);
  return {
    code: '', type: 'PERCENT', discountValue: '', maxDiscountAmount: '', minOrderAmount: '0',
    startDate: toLocalInput(now), endDate: toLocalInput(end), usageLimit: '100', active: true,
  };
};

const fromVoucher = (voucher: AdminVoucher): FormValues => ({
  code: voucher.code,
  type: voucher.type,
  discountValue: voucher.type === 'FREESHIP' ? '' : String(voucher.discountValue),
  maxDiscountAmount: voucher.maxDiscountAmount === null ? '' : String(voucher.maxDiscountAmount),
  minOrderAmount: String(voucher.minOrderAmount),
  startDate: toLocalInput(new Date(voucher.startDate)),
  endDate: toLocalInput(new Date(voucher.endDate)),
  usageLimit: String(voucher.usageLimit),
  active: voucher.active,
});

const isPositive = (text: string) => text.trim() !== '' && Number(text) > 0;

/** Kiểm tra tại ô theo cùng quy tắc với backend; server vẫn kiểm tra lại. */
function validate(values: FormValues): FormErrors {
  const errors: FormErrors = {};
  if (!/^[A-Z0-9]{1,30}$/.test(values.code)) {
    errors.code = 'Mã gồm 1-30 ký tự: chữ in hoa và chữ số.';
  }
  if (values.type !== 'FREESHIP') {
    if (!isPositive(values.discountValue)) {
      errors.discountValue = 'Giá trị giảm phải lớn hơn 0.';
    } else if (values.type === 'PERCENT' && Number(values.discountValue) > 100) {
      errors.discountValue = 'Phần trăm tối đa là 100.';
    }
  }
  if (values.type === 'PERCENT' && values.maxDiscountAmount.trim() !== '' && !isPositive(values.maxDiscountAmount)) {
    errors.maxDiscountAmount = 'Mức giảm tối đa phải lớn hơn 0.';
  }
  if (values.minOrderAmount.trim() === '' || Number(values.minOrderAmount) < 0) {
    errors.minOrderAmount = 'Đơn tối thiểu không được âm.';
  }
  const start = new Date(values.startDate);
  const end = new Date(values.endDate);
  if (!values.startDate || Number.isNaN(start.getTime())) {
    errors.startDate = 'Chọn ngày bắt đầu.';
  }
  if (!values.endDate || Number.isNaN(end.getTime())) {
    errors.endDate = 'Chọn ngày kết thúc.';
  } else if (!errors.startDate && end <= start) {
    errors.endDate = 'Ngày kết thúc phải sau ngày bắt đầu.';
  }
  if (!errors.startDate && !errors.endDate
      && (end.getTime() - start.getTime()) / (24 * 60 * 60 * 1000) > MAX_VALID_DAYS) {
    errors.endDate = 'Voucher chỉ có hiệu lực tối đa 2 tháng kể từ lúc tạo.';
  }
  if (!/^\d+$/.test(values.usageLimit) || Number(values.usageLimit) < 1) {
    errors.usageLimit = 'Số lượt dùng tối thiểu là 1.';
  }
  return errors;
}

function toPayload(values: FormValues): AdminVoucherPayload {
  return {
    code: values.code,
    type: values.type,
    discountValue: values.type === 'FREESHIP' ? null : Number(values.discountValue),
    maxDiscountAmount:
      values.type === 'PERCENT' && values.maxDiscountAmount.trim() !== '' ? Number(values.maxDiscountAmount) : null,
    minOrderAmount: Number(values.minOrderAmount),
    startDate: new Date(values.startDate).toISOString(),
    endDate: new Date(values.endDate).toISOString(),
    usageLimit: Number(values.usageLimit),
    active: values.active,
  };
}

/** Lỗi server (tiếng Anh) sang tiếng Việt; không khớp thì giữ nguyên. */
function explainServerError(message: string): string {
  const known: [string, string][] = [
    ['has been claimed', 'Voucher đã có khách nhận hoặc dùng nên không sửa được. Hãy xóa và tạo voucher mới.'],
    ['referenced by orders', 'Voucher đã gắn với đơn hàng nên không thể xóa vĩnh viễn.'],
    ['Start date must not be before', 'Ngày bắt đầu không được trước thời điểm tạo voucher.'],
    ['at most 2 months', 'Voucher chỉ có hiệu lực tối đa 2 tháng kể từ lúc tạo.'],
    ['End date must be after', 'Ngày kết thúc phải sau ngày bắt đầu.'],
    ['Percent must be at most 100', 'Phần trăm tối đa là 100.'],
    ['Code must be', 'Mã gồm 1-30 ký tự: chữ in hoa và chữ số.'],
    ['Usage limit', 'Số lượt dùng tối thiểu là 1.'],
  ];
  return known.find(([needle]) => message.includes(needle))?.[1] ?? message;
}

const formatDate = (value: string | null) => (value ? new Date(value).toLocaleString('vi-VN') : '—');

const discountText = (voucher: AdminVoucher) => {
  if (voucher.type === 'FREESHIP') return 'Miễn phí ship';
  if (voucher.type === 'FIXED_AMOUNT') return money(voucher.discountValue);
  const cap = voucher.maxDiscountAmount === null ? '' : ` (tối đa ${money(voucher.maxDiscountAmount)})`;
  return `${voucher.discountValue}%${cap}`;
};

/** Hết hạn thì hiện riêng, không chỉ dựa vào cờ active. */
function statusBadge(voucher: AdminVoucher) {
  if (!voucher.active) return <Badge color="gray">Tạm tắt</Badge>;
  if (new Date(voucher.endDate) < new Date()) return <Badge color="red">Hết hạn</Badge>;
  if (voucher.usedCount >= voucher.usageLimit) return <Badge color="amber">Hết lượt</Badge>;
  return <Badge color="green">Hoạt động</Badge>;
}

const locked = (voucher: AdminVoucher) => voucher.claimedCount > 0 || voucher.usedCount > 0;

export function AdminVouchersPage() {
  const [tab, setTab] = useState<'active' | 'trash'>('active');
  const [filters, setFilters] = useState<FilterValues>(EMPTY_FILTERS);
  const [applied, setApplied] = useState<FilterValues>(EMPTY_FILTERS);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [sorts, setSorts] = useState<SortState[]>([{ field: 'createdAt', direction: 'desc' }]);
  const [rows, setRows] = useState<AdminVoucher[]>([]);
  const [total, setTotal] = useState(0);
  const [from, setFrom] = useState(0);
  const [to, setTo] = useState(0);
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState<string | null>(null);
  const [reload, setReload] = useState(0);

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<AdminVoucher | null>(null);
  const [values, setValues] = useState<FormValues>(emptyForm);
  const [errors, setErrors] = useState<FormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);
  const [confirmLoading, setConfirmLoading] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const showToast = useCallback((message: string) => {
    setToast(message);
    window.setTimeout(() => setToast(null), 2500);
  }, []);

  useEffect(() => {
    let cancelled = false;
    const load = async () => {
      setLoading(true);
      setListError(null);
      try {
        const response = await listAdminVouchers({
          page,
          size,
          sorts,
          code: applied.code || undefined,
          type: (applied.type || undefined) as VoucherType | undefined,
          active: applied.active === '' ? undefined : applied.active === 'true',
          validFrom: applied.validFrom ? new Date(`${applied.validFrom}T00:00:00`).toISOString() : undefined,
          validTo: applied.validTo ? new Date(`${applied.validTo}T23:59:59.999`).toISOString() : undefined,
          minOrderFrom: applied.minOrderFrom === '' ? undefined : Number(applied.minOrderFrom),
          minOrderTo: applied.minOrderTo === '' ? undefined : Number(applied.minOrderTo),
          deletedOnly: tab === 'trash',
        });
        if (cancelled) return;
        setRows(response.content);
        setTotal(response.totalElements);
        setFrom(response.from);
        setTo(response.to);
      } catch (error) {
        if (!cancelled) setListError(explainServerError(readApiError(error).message));
      } finally {
        if (!cancelled) setLoading(false);
      }
    };
    void load();
    return () => { cancelled = true; };
  }, [page, size, sorts, applied, tab, reload]);

  const openCreate = () => {
    setEditing(null);
    setValues(emptyForm());
    setErrors({});
    setFormError(null);
    setFormOpen(true);
  };

  const openEdit = (voucher: AdminVoucher) => {
    setEditing(voucher);
    setValues(fromVoucher(voucher));
    setErrors({});
    setFormError(null);
    setFormOpen(true);
  };

  const setField = <K extends keyof FormValues>(name: K, value: FormValues[K]) => {
    setValues((current) => ({ ...current, [name]: value }));
    setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (submitting) return;
    const found = validate(values);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    setSubmitting(true);
    setFormError(null);
    try {
      const payload = toPayload(values);
      if (editing) await updateAdminVoucher(editing.id, payload);
      else await createAdminVoucher(payload);
      setFormOpen(false);
      showToast(editing ? 'Đã lưu voucher.' : 'Đã tạo voucher.');
      setReload((value) => value + 1);
    } catch (error) {
      setFormError(explainServerError(readApiError(error).message));
    } finally {
      setSubmitting(false);
    }
  };

  const runConfirm = async () => {
    if (!confirm) return;
    setConfirmLoading(true);
    try {
      if (confirm.mode === 'delete') await deleteAdminVoucher(confirm.voucher.id);
      if (confirm.mode === 'restore') await restoreAdminVoucher(confirm.voucher.id);
      if (confirm.mode === 'purge') await purgeAdminVoucher(confirm.voucher.id);
      showToast({ delete: 'Đã chuyển vào thùng rác.', restore: 'Đã khôi phục voucher.', purge: 'Đã xóa vĩnh viễn.' }[confirm.mode]);
      setConfirm(null);
      setReload((value) => value + 1);
    } catch (error) {
      setConfirm(null);
      setListError(explainServerError(readApiError(error).message));
    } finally {
      setConfirmLoading(false);
    }
  };

  const activeFilterCount = Object.values(applied).filter((value) => value !== '').length;

  const columns = useMemo<DataTableColumn<AdminVoucher>[]>(() => {
    const base: DataTableColumn<AdminVoucher>[] = [
      { id: 'code', header: 'Mã', sortField: 'code', render: (row) => <span className="font-semibold">{row.code}</span> },
      { id: 'type', header: 'Loại', sortField: 'type', render: (row) => TYPE_LABELS[row.type] },
      { id: 'discount', header: 'Mức giảm', sortField: 'discountValue', render: discountText },
      { id: 'min', header: 'Đơn tối thiểu', sortField: 'minOrderAmount', render: (row) => money(row.minOrderAmount) },
      {
        id: 'period', header: 'Hiệu lực', sortField: 'endDate',
        render: (row) => (
          <span className="whitespace-nowrap text-xs">
            {new Date(row.startDate).toLocaleDateString('vi-VN')} – {new Date(row.endDate).toLocaleDateString('vi-VN')}
          </span>
        ),
      },
      {
        id: 'usage', header: 'Đã dùng', sortField: 'usedCount',
        render: (row) => `${row.usedCount}/${row.usageLimit}`,
      },
    ];
    if (tab === 'trash') {
      base.push(
        { id: 'deletedAt', header: 'Đã xóa lúc', render: (row) => formatDate(row.deletedAt) },
        {
          id: 'actions', header: 'Thao tác', headerClassName: 'text-right', className: 'text-right whitespace-nowrap',
          render: (row) => (
            <div className="flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setConfirm({ voucher: row, mode: 'restore' })}>Khôi phục</Button>
              <Button variant="danger" onClick={() => setConfirm({ voucher: row, mode: 'purge' })}>Xóa vĩnh viễn</Button>
            </div>
          ),
        },
      );
      return base;
    }
    base.push(
      { id: 'status', header: 'Trạng thái', className: 'whitespace-nowrap', headerClassName: 'whitespace-nowrap', render: statusBadge },
      {
        id: 'actions', header: 'Thao tác', headerClassName: 'text-right', className: 'text-right whitespace-nowrap',
        render: (row) => (
          <div className="flex justify-end gap-2">
            <Button
              variant="secondary"
              disabled={locked(row)}
              title={locked(row) ? 'Đã có khách nhận hoặc dùng: xóa và tạo voucher mới.' : undefined}
              onClick={() => openEdit(row)}
            >
              Sửa
            </Button>
            <Button variant="danger" onClick={() => setConfirm({ voucher: row, mode: 'delete' })}>Xóa</Button>
          </div>
        ),
      },
    );
    return base;
  }, [tab]);

  const confirmCopy = confirm
    ? {
        delete: {
          title: 'Chuyển vào thùng rác?',
          message: `Voucher "${confirm.voucher.code}" sẽ không còn dùng được cho đến khi được khôi phục.`,
          confirmText: 'Chuyển vào thùng rác',
        },
        restore: {
          title: 'Khôi phục voucher?',
          message: `Voucher "${confirm.voucher.code}" sẽ hiển thị lại trong danh sách.`,
          confirmText: 'Khôi phục',
        },
        purge: {
          title: 'Xóa vĩnh viễn?',
          message: `Voucher "${confirm.voucher.code}" sẽ bị xóa hẳn. Không thể hoàn tác.`,
          confirmText: 'Xóa vĩnh viễn',
        },
      }[confirm.mode]
    : null;

  const tabClass = (name: 'active' | 'trash') =>
    `min-h-[44px] px-4 text-sm font-medium ${tab === name ? 'bg-neutral-900 text-white' : 'border border-neutral-300 bg-white'}`;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold">Voucher</h1>
          <p className="text-sm text-neutral-600">Tạo, sửa, xóa mềm và khôi phục voucher.</p>
        </div>
        <Button onClick={openCreate}>Tạo voucher</Button>
      </div>

      <div className="flex gap-2">
        <button type="button" className={tabClass('active')} onClick={() => { setTab('active'); setPage(0); }}>
          Đang dùng
        </button>
        <button type="button" className={tabClass('trash')} onClick={() => { setTab('trash'); setPage(0); }}>
          Thùng rác
        </button>
      </div>

      <FilterPanel
        activeCount={activeFilterCount}
        onReset={() => { setFilters(EMPTY_FILTERS); setApplied(EMPTY_FILTERS); setPage(0); }}
      >
        <Input label="Mã voucher" placeholder="Một phần của mã" value={filters.code}
          onChange={(event) => setFilters({ ...filters, code: event.target.value })} />
        <Select label="Loại" value={filters.type}
          onChange={(event) => setFilters({ ...filters, type: event.target.value })}>
          <option value="">Tất cả</option>
          {(Object.keys(TYPE_LABELS) as VoucherType[]).map((type) => (
            <option key={type} value={type}>{TYPE_LABELS[type]}</option>
          ))}
        </Select>
        <Select label="Trạng thái" value={filters.active}
          onChange={(event) => setFilters({ ...filters, active: event.target.value })}>
          <option value="">Tất cả</option>
          <option value="true">Đang bật</option>
          <option value="false">Đang tắt</option>
        </Select>
        <Input label="Còn hiệu lực từ ngày" type="date" value={filters.validFrom}
          onChange={(event) => setFilters({ ...filters, validFrom: event.target.value })} />
        <Input label="Bắt đầu đến ngày" type="date" value={filters.validTo}
          onChange={(event) => setFilters({ ...filters, validTo: event.target.value })} />
        <Input label="Đơn tối thiểu từ" type="number" min={0} value={filters.minOrderFrom}
          onChange={(event) => setFilters({ ...filters, minOrderFrom: event.target.value })} />
        <Input label="Đơn tối thiểu đến" type="number" min={0} value={filters.minOrderTo}
          onChange={(event) => setFilters({ ...filters, minOrderTo: event.target.value })} />
        <div className="flex items-end">
          <Button onClick={() => { setApplied(filters); setPage(0); }}>Áp dụng</Button>
        </div>
      </FilterPanel>

      {listError && (
        <div role="alert" className="flex flex-wrap items-center justify-between gap-2 border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
          <span>{listError}</span>
          <Button variant="secondary" onClick={() => setReload((value) => value + 1)}>Thử lại</Button>
        </div>
      )}

      <DataTable
        rows={rows}
        columns={columns}
        rowKey={(row) => row.id}
        sorts={sorts}
        onSortsChange={(next) => { setSorts(next); setPage(0); }}
        page={page}
        size={size}
        totalElements={total}
        from={from}
        to={to}
        loading={loading}
        onPageChange={setPage}
        onSizeChange={(next) => { setSize(next); setPage(0); }}
        emptyTitle={tab === 'trash' ? 'Thùng rác đang trống' : 'Chưa có voucher nào'}
        emptyDescription={
          tab === 'trash'
            ? 'Voucher bị xóa mềm sẽ xuất hiện ở đây để khôi phục.'
            : 'Tạo voucher đầu tiên hoặc xóa bộ lọc để xem tất cả.'
        }
      />

      <Modal open={formOpen} onClose={() => setFormOpen(false)} title={editing ? 'Sửa voucher' : 'Tạo voucher'}>
        <form onSubmit={(event) => void submit(event)} className="space-y-4" noValidate>
          <FormBanner message={formError} />
          <Input label="Mã voucher" value={values.code} maxLength={30} error={errors.code}
            onChange={(event) => setField('code', event.target.value.toUpperCase())} />
          <Select label="Loại" value={values.type}
            onChange={(event) => setField('type', event.target.value as VoucherType)}>
            {(Object.keys(TYPE_LABELS) as VoucherType[]).map((type) => (
              <option key={type} value={type}>{TYPE_LABELS[type]}</option>
            ))}
          </Select>
          {values.type !== 'FREESHIP' && (
            <Input label={values.type === 'PERCENT' ? 'Phần trăm giảm (%)' : 'Số tiền giảm (đ)'}
              type="number" min={0} value={values.discountValue} error={errors.discountValue}
              onChange={(event) => setField('discountValue', event.target.value)} />
          )}
          {values.type === 'PERCENT' && (
            <Input label="Giảm tối đa (đ, không bắt buộc)" type="number" min={0}
              value={values.maxDiscountAmount} error={errors.maxDiscountAmount}
              onChange={(event) => setField('maxDiscountAmount', event.target.value)} />
          )}
          <Input label="Đơn tối thiểu (đ)" type="number" min={0} value={values.minOrderAmount}
            error={errors.minOrderAmount}
            onChange={(event) => setField('minOrderAmount', event.target.value)} />
          <div className="grid gap-4 sm:grid-cols-2">
            <Input label="Bắt đầu" type="datetime-local" value={values.startDate} error={errors.startDate}
              onChange={(event) => setField('startDate', event.target.value)} />
            <Input label="Kết thúc" type="datetime-local" value={values.endDate} error={errors.endDate}
              onChange={(event) => setField('endDate', event.target.value)} />
          </div>
          <Input label="Số lượt dùng tối đa" type="number" min={1} value={values.usageLimit}
            error={errors.usageLimit}
            onChange={(event) => setField('usageLimit', event.target.value)} />
          <Checkbox label="Đang hoạt động" checked={values.active}
            onChange={(event) => setField('active', event.target.checked)} />

          <div className="flex justify-end gap-3 pt-2">
            <Button variant="secondary" type="button" onClick={() => setFormOpen(false)}>Hủy</Button>
            <Button type="submit" isLoading={submitting}>{editing ? 'Lưu thay đổi' : 'Tạo voucher'}</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={confirm !== null}
        onClose={() => setConfirm(null)}
        onConfirm={() => void runConfirm()}
        title={confirmCopy?.title ?? ''}
        message={confirmCopy?.message ?? ''}
        confirmText={confirmCopy?.confirmText}
        isLoading={confirmLoading}
      />

      <Toast message={toast} />
    </div>
  );
}
