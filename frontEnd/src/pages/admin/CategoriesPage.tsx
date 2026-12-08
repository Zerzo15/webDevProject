import { useCallback, useEffect, useMemo, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';

import {
  createCategory,
  deleteCategory,
  listCategories,
  purgeCategory,
  readApiError,
  restoreCategory,
  updateCategory,
  type Category,
} from '../../api/catalog';
import { useAuth } from '../../auth/AuthContext';
import { DataTable, type DataTableColumn, type SortState } from '../../components/ui/DataTable';
import { FilterPanel } from '../../components/ui/FilterPanel';
import { Button } from '../../components/ui/Button';
import { Checkbox, Input, Select, Textarea } from '../../components/ui/FormControls';
import { Badge, Toast } from '../../components/ui/Feedback';
import { ConfirmDialog, Modal } from '../../components/ui/Modal';
import {
  categorySchema,
  emptyCategoryForm,
  toCategoryFormValues,
  toCategoryPayload,
  type CategoryFormValues,
} from '../../components/forms/categorySchema';
import { applyServerFieldErrors } from '../../components/forms/serverErrors';
import { FormBanner } from '../../components/forms/FormFeedback';

type FilterValues = {
  keyword: string;
  parentId: string;
  active: string;
  hasProducts: string;
  createdFrom: string;
  createdTo: string;
};

const EMPTY_FILTERS: FilterValues = {
  keyword: '',
  parentId: '',
  active: '',
  hasProducts: '',
  createdFrom: '',
  createdTo: '',
};

type ConfirmState = { category: Category; mode: 'delete' | 'purge' | 'restore' };

function formatDateTime(value: string | null): string {
  if (!value) return '—';
  return new Date(value).toLocaleString('vi-VN');
}

export function CategoriesPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const [tab, setTab] = useState<'active' | 'trash'>('active');
  const [filters, setFilters] = useState<FilterValues>(EMPTY_FILTERS);
  const [appliedFilters, setAppliedFilters] = useState<FilterValues>(EMPTY_FILTERS);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [sorts, setSorts] = useState<SortState[]>([{ field: 'createdAt', direction: 'desc' }]);
  const [rows, setRows] = useState<Category[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [from, setFrom] = useState(0);
  const [to, setTo] = useState(0);
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState<string | null>(null);
  const [reloadToken, setReloadToken] = useState(0);
  const [parentOptions, setParentOptions] = useState<Category[]>([]);

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<Category | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);
  const [confirmLoading, setConfirmLoading] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<CategoryFormValues>({
    resolver: zodResolver(categorySchema),
    defaultValues: emptyCategoryForm,
  });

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
        const response = await listCategories({
          page,
          size,
          sorts,
          keyword: appliedFilters.keyword || undefined,
          parentId: appliedFilters.parentId === '' ? undefined : Number(appliedFilters.parentId),
          active: appliedFilters.active === '' ? undefined : appliedFilters.active === 'true',
          hasProducts:
            appliedFilters.hasProducts === '' ? undefined : appliedFilters.hasProducts === 'true',
          createdFrom: appliedFilters.createdFrom
            ? new Date(`${appliedFilters.createdFrom}T00:00:00`).toISOString()
            : undefined,
          createdTo: appliedFilters.createdTo
            ? new Date(`${appliedFilters.createdTo}T23:59:59.999`).toISOString()
            : undefined,
          deletedOnly: tab === 'trash',
        });
        if (cancelled) return;
        setRows(response.content);
        setTotalElements(response.totalElements);
        setFrom(response.from);
        setTo(response.to);
      } catch (error) {
        if (!cancelled) setListError(readApiError(error).message);
      } finally {
        if (!cancelled) setLoading(false);
      }
    };

    void load();
    return () => {
      cancelled = true;
    };
  }, [page, size, sorts, appliedFilters, tab, reloadToken]);

  useEffect(() => {
    let cancelled = false;
    listCategories({ page: 0, size: 100, sorts: [{ field: 'name', direction: 'asc' }] })
      .then((response) => {
        if (!cancelled) setParentOptions(response.content);
      })
      .catch(() => {
        if (!cancelled) setParentOptions([]);
      });
    return () => {
      cancelled = true;
    };
  }, [reloadToken]);

  const activeFilterCount = useMemo(
    () => Object.values(appliedFilters).filter((value) => value !== '').length,
    [appliedFilters],
  );

  const openCreate = useCallback(() => {
    setEditing(null);
    setFormError(null);
    reset(emptyCategoryForm);
    setFormOpen(true);
  }, [reset]);

  const openEdit = useCallback(
    (category: Category) => {
      setEditing(category);
      setFormError(null);
      reset(toCategoryFormValues(category));
      setFormOpen(true);
    },
    [reset],
  );

  const submitForm = handleSubmit(async (values) => {
    setFormError(null);
    const payload = toCategoryPayload(values);
    try {
      if (editing) {
        await updateCategory(editing.id, payload);
        showToast('Đã cập nhật danh mục');
      } else {
        await createCategory(payload);
        showToast('Đã tạo danh mục');
      }
      setFormOpen(false);
      setReloadToken((token) => token + 1);
    } catch (error) {
      const problem = readApiError(error);
      applyServerFieldErrors<CategoryFormValues>(problem.errors, setError);
      setFormError(problem.message);
    }
  });

  const runConfirm = async () => {
    if (!confirm) return;
    setConfirmLoading(true);
    try {
      if (confirm.mode === 'delete') {
        await deleteCategory(confirm.category.id);
        showToast('Đã chuyển danh mục vào thùng rác');
      } else if (confirm.mode === 'restore') {
        await restoreCategory(confirm.category.id);
        showToast('Đã khôi phục danh mục');
      } else {
        await purgeCategory(confirm.category.id);
        showToast('Đã xóa vĩnh viễn danh mục');
      }
      setConfirm(null);
      setReloadToken((token) => token + 1);
    } catch (error) {
      showToast(readApiError(error).message);
    } finally {
      setConfirmLoading(false);
    }
  };

  const columns = useMemo<DataTableColumn<Category>[]>(() => {
    const base: DataTableColumn<Category>[] = [
      {
        id: 'name',
        header: 'Danh mục',
        sortField: 'name',
        render: (row) => (
          <div>
            <p className="font-medium text-neutral-900">{row.name}</p>
            <p className="text-xs text-neutral-500">{row.slug}</p>
          </div>
        ),
      },
      {
        id: 'parent',
        header: 'Danh mục cha',
        render: (row) => row.parentName ?? <span className="text-neutral-400">—</span>,
      },
      {
        id: 'displayOrder',
        header: 'Thứ tự',
        sortField: 'displayOrder',
        render: (row) => row.displayOrder,
      },
      {
        id: 'status',
        header: 'Trạng thái',
        sortField: 'active',
        render: (row) =>
          row.active ? <Badge color="green">Hoạt động</Badge> : <Badge color="gray">Tạm ẩn</Badge>,
      },
      {
        id: 'updatedAt',
        header: 'Cập nhật',
        sortField: 'updatedAt',
        render: (row) => formatDateTime(row.updatedAt ?? row.createdAt),
      },
    ];

    if (tab === 'trash') {
      base.push({
        id: 'deletedAt',
        header: 'Đã xóa lúc',
        sortField: 'deletedAt',
        render: (row) => formatDateTime(row.deletedAt),
      });
      base.push({
        id: 'actions',
        header: 'Thao tác',
        headerClassName: 'text-right',
        className: 'text-right whitespace-nowrap',
        render: (row) => (
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setConfirm({ category: row, mode: 'restore' })}>
              Khôi phục
            </Button>
            {isAdmin && (
              <Button variant="danger" onClick={() => setConfirm({ category: row, mode: 'purge' })}>
                Xóa vĩnh viễn
              </Button>
            )}
          </div>
        ),
      });
      return base;
    }

    base.push({
      id: 'actions',
      header: 'Thao tác',
      headerClassName: 'text-right',
      className: 'text-right whitespace-nowrap',
      render: (row) => (
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={() => openEdit(row)}>
            Sửa
          </Button>
          <Button variant="danger" onClick={() => setConfirm({ category: row, mode: 'delete' })}>
            Xóa
          </Button>
        </div>
      ),
    });
    return base;
  }, [openEdit, tab, isAdmin]);

  const confirmCopy = confirm
    ? {
        delete: {
          title: 'Chuyển vào thùng rác?',
          message: `Danh mục "${confirm.category.name}" sẽ bị ẩn khỏi danh sách cho tới khi được khôi phục.`,
          confirmText: 'Chuyển vào thùng rác',
        },
        restore: {
          title: 'Khôi phục danh mục?',
          message: `Danh mục "${confirm.category.name}" sẽ hiển thị lại trong danh sách.`,
          confirmText: 'Khôi phục',
        },
        purge: {
          title: 'Xóa vĩnh viễn?',
          message: `Danh mục "${confirm.category.name}" sẽ bị xóa hẳn khỏi cơ sở dữ liệu. Không thể hoàn tác.`,
          confirmText: 'Xóa vĩnh viễn',
        },
      }[confirm.mode]
    : null;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold">Danh mục</h1>
          <p className="text-sm text-neutral-600">
            Quản lý danh mục sản phẩm: tạo, sửa, xóa mềm và thùng rác.
          </p>
        </div>
        <Button onClick={openCreate}>Tạo danh mục</Button>
      </div>

      <div className="flex gap-2">
        <button
          type="button"
          onClick={() => {
            setTab('active');
            setPage(0);
          }}
          className={`min-h-[44px] px-4 text-sm font-medium ${
            tab === 'active' ? 'bg-neutral-900 text-white' : 'border border-neutral-300 bg-white'
          }`}
        >
          Đang dùng
        </button>
        <button
          type="button"
          onClick={() => {
            setTab('trash');
            setPage(0);
          }}
          className={`min-h-[44px] px-4 text-sm font-medium ${
            tab === 'trash' ? 'bg-neutral-900 text-white' : 'border border-neutral-300 bg-white'
          }`}
        >
          Thùng rác
        </button>
      </div>

      <FilterPanel
        activeCount={activeFilterCount}
        onReset={() => {
          setFilters(EMPTY_FILTERS);
          setAppliedFilters(EMPTY_FILTERS);
          setPage(0);
        }}
      >
        <Input
          label="Từ khóa"
          placeholder="Tên, slug hoặc mô tả"
          value={filters.keyword}
          onChange={(event) => setFilters({ ...filters, keyword: event.target.value })}
        />
        <Select
          label="Danh mục cha"
          value={filters.parentId}
          onChange={(event) => setFilters({ ...filters, parentId: event.target.value })}
        >
          <option value="">Tất cả</option>
          {parentOptions.map((option) => (
            <option key={option.id} value={option.id}>
              {option.name}
            </option>
          ))}
        </Select>
        <Select
          label="Trạng thái"
          value={filters.active}
          onChange={(event) => setFilters({ ...filters, active: event.target.value })}
        >
          <option value="">Tất cả</option>
          <option value="true">Hoạt động</option>
          <option value="false">Tạm ẩn</option>
        </Select>
        <Select
          label="Có sản phẩm"
          value={filters.hasProducts}
          onChange={(event) => setFilters({ ...filters, hasProducts: event.target.value })}
        >
          <option value="">Tất cả</option>
          <option value="true">Có sản phẩm</option>
          <option value="false">Chưa có sản phẩm</option>
        </Select>
        <Input
          label="Tạo từ ngày"
          type="date"
          value={filters.createdFrom}
          onChange={(event) => setFilters({ ...filters, createdFrom: event.target.value })}
        />
        <Input
          label="Tạo đến ngày"
          type="date"
          value={filters.createdTo}
          onChange={(event) => setFilters({ ...filters, createdTo: event.target.value })}
        />
        <div className="flex items-end">
          <Button
            onClick={() => {
              setAppliedFilters(filters);
              setPage(0);
            }}
          >
            Áp dụng
          </Button>
        </div>
      </FilterPanel>

      {listError && (
        <p role="alert" className="border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
          {listError}
        </p>
      )}

      <DataTable
        rows={rows}
        columns={columns}
        rowKey={(row) => row.id}
        sorts={sorts}
        onSortsChange={(nextSorts) => {
          setSorts(nextSorts);
          setPage(0);
        }}
        page={page}
        size={size}
        totalElements={totalElements}
        from={from}
        to={to}
        loading={loading}
        onPageChange={setPage}
        onSizeChange={(nextSize) => {
          setSize(nextSize);
          setPage(0);
        }}
        emptyTitle={tab === 'trash' ? 'Thùng rác đang trống' : 'Chưa có danh mục nào'}
        emptyDescription={
          tab === 'trash'
            ? 'Các danh mục bị xóa mềm sẽ xuất hiện ở đây để khôi phục.'
            : 'Tạo danh mục đầu tiên hoặc xóa bộ lọc để xem tất cả.'
        }
      />

      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editing ? 'Sửa danh mục' : 'Tạo danh mục'}
      >
        <form onSubmit={submitForm} className="space-y-4" noValidate>
          <FormBanner message={formError} />
          <Input label="Tên danh mục" error={errors.name?.message} {...register('name')} />
          <Input
            label="Slug"
            placeholder="Để trống để tự sinh từ tên"
            error={errors.slug?.message}
            {...register('slug')}
          />
          <Textarea
            label="Mô tả"
            rows={3}
            error={errors.description?.message}
            {...register('description')}
          />
          <Select label="Danh mục cha" error={errors.parentId?.message} {...register('parentId')}>
            <option value="">Không có</option>
            {parentOptions
              .filter((option) => option.id !== editing?.id)
              .map((option) => (
                <option key={option.id} value={option.id}>
                  {option.name}
                </option>
              ))}
          </Select>
          <Input
            label="Thứ tự hiển thị"
            type="number"
            min={0}
            error={errors.displayOrder?.message}
            {...register('displayOrder')}
          />
          <Checkbox label="Đang hoạt động" {...register('active')} />

          <div className="flex justify-end gap-3 pt-2">
            <Button variant="secondary" type="button" onClick={() => setFormOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" isLoading={isSubmitting}>
              {editing ? 'Lưu thay đổi' : 'Tạo danh mục'}
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={confirm !== null}
        onClose={() => setConfirm(null)}
        onConfirm={runConfirm}
        title={confirmCopy?.title ?? ''}
        message={confirmCopy?.message ?? ''}
        confirmText={confirmCopy?.confirmText}
        isLoading={confirmLoading}
      />

      <Toast message={toast} />
    </div>
  );
}
