import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useFieldArray, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';

import {
  createProduct,
  deleteProduct,
  deleteProductImage,
  listCategories,
  listProductImages,
  listProducts,
  listTags,
  purgeProduct,
  readApiError,
  restoreProduct,
  setPrimaryProductImage,
  updateProduct,
  uploadProductImage,
  type Category,
  type Product,
  type ProductImage,
  type Tag,
} from '../../api/catalog';
import { useAuth } from '../../auth/AuthContext';
import { DataTable, type DataTableColumn, type SortState } from '../../components/ui/DataTable';
import { FilterPanel } from '../../components/ui/FilterPanel';
import { Button } from '../../components/ui/Button';
import { Checkbox, Input, Select, Textarea } from '../../components/ui/FormControls';
import { Badge, Toast } from '../../components/ui/Feedback';
import { ConfirmDialog, Modal } from '../../components/ui/Modal';
import {
  emptyProductForm,
  productSchema,
  toProductFormValues,
  toProductPayload,
  type ProductFormValues,
} from '../../components/forms/productSchema';
import { applyServerFieldErrors } from '../../components/forms/serverErrors';
import { FormBanner } from '../../components/forms/FormFeedback';

type FilterValues = {
  keyword: string;
  categoryId: string;
  tagId: string;
  minPrice: string;
  maxPrice: string;
  variantSize: string;
  color: string;
  inStock: string;
  active: string;
};

const EMPTY_FILTERS: FilterValues = {
  keyword: '',
  categoryId: '',
  tagId: '',
  minPrice: '',
  maxPrice: '',
  variantSize: '',
  color: '',
  inStock: '',
  active: '',
};

type ConfirmState = { product: Product; mode: 'delete' | 'purge' | 'restore' };

/** Backend cũng chặn 2 MB; kiểm tra trước để báo lỗi ngay tại ô chọn ảnh. */
const MAX_IMAGE_BYTES = 2 * 1024 * 1024;

const priceFormatter = new Intl.NumberFormat('vi-VN', {
  style: 'currency',
  currency: 'VND',
  maximumFractionDigits: 0,
});

function formatDateTime(value: string | null): string {
  if (!value) return '—';
  return new Date(value).toLocaleString('vi-VN');
}

function freshProductForm(): ProductFormValues {
  return {
    ...emptyProductForm,
    variants: [{ variantId: null, size: '', color: '', stockQuantity: '0' }],
  };
}

export function ProductsPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const [tab, setTab] = useState<'active' | 'trash'>('active');
  const [filters, setFilters] = useState<FilterValues>(EMPTY_FILTERS);
  const [appliedFilters, setAppliedFilters] = useState<FilterValues>(EMPTY_FILTERS);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [sorts, setSorts] = useState<SortState[]>([{ field: 'createdAt', direction: 'desc' }]);
  const [rows, setRows] = useState<Product[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [from, setFrom] = useState(0);
  const [to, setTo] = useState(0);
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState<string | null>(null);
  const [reloadToken, setReloadToken] = useState(0);

  const [categoryOptions, setCategoryOptions] = useState<Category[]>([]);
  const [tagOptions, setTagOptions] = useState<Tag[]>([]);

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<Product | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [images, setImages] = useState<ProductImage[]>([]);
  const [imageBusy, setImageBusy] = useState(false);
  const [imageError, setImageError] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);
  const [confirmLoading, setConfirmLoading] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const {
    register,
    control,
    handleSubmit,
    reset,
    setError,
    setValue,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<ProductFormValues>({
    resolver: zodResolver(productSchema),
    defaultValues: freshProductForm(),
  });
  const { fields, append, remove } = useFieldArray({ control, name: 'variants' });
  const selectedTagIds = watch('tagIds');
  const watchedVariants = watch('variants');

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
        const response = await listProducts({
          page,
          size,
          sorts,
          keyword: appliedFilters.keyword || undefined,
          categoryId:
            appliedFilters.categoryId === '' ? undefined : Number(appliedFilters.categoryId),
          tagId: appliedFilters.tagId === '' ? undefined : Number(appliedFilters.tagId),
          minPrice: appliedFilters.minPrice === '' ? undefined : Number(appliedFilters.minPrice),
          maxPrice: appliedFilters.maxPrice === '' ? undefined : Number(appliedFilters.maxPrice),
          variantSize: appliedFilters.variantSize || undefined,
          color: appliedFilters.color || undefined,
          inStock:
            appliedFilters.inStock === '' ? undefined : appliedFilters.inStock === 'true',
          active: appliedFilters.active === '' ? undefined : appliedFilters.active === 'true',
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
    void Promise.all([
      listCategories({ page: 0, size: 100, sorts: [{ field: 'name', direction: 'asc' }] }),
      listTags(),
    ])
      .then(([categories, tags]) => {
        if (cancelled) return;
        setCategoryOptions(categories.content);
        setTagOptions(tags);
      })
      .catch(() => {
        if (!cancelled) {
          setCategoryOptions([]);
          setTagOptions([]);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [reloadToken]);

  const refreshImages = useCallback(async (productId: number) => {
    try {
      setImages(await listProductImages(productId));
    } catch {
      setImages([]);
    }
  }, []);

  const activeFilterCount = useMemo(
    () => Object.values(appliedFilters).filter((value) => value !== '').length,
    [appliedFilters],
  );

  const openCreate = useCallback(() => {
    setEditing(null);
    setFormError(null);
    setImageError(null);
    setImages([]);
    reset(freshProductForm());
    setFormOpen(true);
  }, [reset]);

  const openEdit = useCallback(
    (product: Product) => {
      setEditing(product);
      setFormError(null);
      setImageError(null);
      setImages([]);
      reset(toProductFormValues(product));
      setFormOpen(true);
      void refreshImages(product.id);
    },
    [refreshImages, reset],
  );

  const submitForm = handleSubmit(async (values) => {
    setFormError(null);
    const payload = toProductPayload(values);
    try {
      if (editing) {
        await updateProduct(editing.id, payload);
        showToast('Đã cập nhật sản phẩm');
        await refreshImages(editing.id);
      } else {
        const created = await createProduct(payload);
        showToast('Đã tạo sản phẩm; bạn có thể tải ảnh lên ngay');
        setEditing(created);
        reset(toProductFormValues(created));
        setImages([]);
        setReloadToken((token) => token + 1);
        return;
      }
      setFormOpen(false);
      setReloadToken((token) => token + 1);
    } catch (error) {
      const problem = readApiError(error);
      const normalized: Record<string, string> = {};
      for (const [field, message] of Object.entries(problem.errors ?? {})) {
        normalized[field.replace(/\[(\d+)\]/g, '.$1')] = message;
      }
      applyServerFieldErrors<ProductFormValues>(normalized, setError);
      setFormError(problem.message);
    }
  });

  const handleUpload = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file || !editing) return;
    setImageError(null);
    if (file.size > MAX_IMAGE_BYTES) {
      setImageError('Ảnh lớn hơn 2 MB. Chọn ảnh nhỏ hơn.');
      return;
    }
    setImageBusy(true);
    try {
      await uploadProductImage(editing.id, file);
      await refreshImages(editing.id);
      setReloadToken((token) => token + 1);
      showToast('Đã tải ảnh lên');
    } catch (error) {
      setImageError(readApiError(error).message);
    } finally {
      setImageBusy(false);
    }
  };

  const handleImageAction = async (action: () => Promise<unknown>, successMessage: string) => {
    if (!editing) return;
    setImageBusy(true);
    try {
      await action();
      await refreshImages(editing.id);
      showToast(successMessage);
      setReloadToken((token) => token + 1);
    } catch (error) {
      setFormError(readApiError(error).message);
    } finally {
      setImageBusy(false);
    }
  };

  const runConfirm = async () => {
    if (!confirm) return;
    setConfirmLoading(true);
    try {
      if (confirm.mode === 'delete') {
        await deleteProduct(confirm.product.id);
        showToast('Đã chuyển sản phẩm vào thùng rác');
      } else if (confirm.mode === 'restore') {
        await restoreProduct(confirm.product.id);
        showToast('Đã khôi phục sản phẩm');
      } else {
        await purgeProduct(confirm.product.id);
        showToast('Đã xóa vĩnh viễn sản phẩm');
      }
      setConfirm(null);
      setReloadToken((token) => token + 1);
    } catch (error) {
      showToast(readApiError(error).message);
    } finally {
      setConfirmLoading(false);
    }
  };

  const columns = useMemo<DataTableColumn<Product>[]>(() => {
    const base: DataTableColumn<Product>[] = [
      {
        id: 'name',
        header: 'Sản phẩm',
        sortField: 'name',
        render: (row) => (
          <div className="flex items-center gap-3">
            {row.primaryImageUrl ? (
              <img
                src={row.primaryImageUrl}
                alt={row.name}
                className="h-10 w-10 shrink-0 border border-neutral-200 object-cover"
              />
            ) : (
              <span className="grid h-10 w-10 shrink-0 place-items-center border border-dashed border-neutral-300 text-xs text-neutral-400">
                —
              </span>
            )}
            <div>
              <p className="font-medium text-neutral-900">{row.name}</p>
              <p className="text-xs text-neutral-500">{row.slug}</p>
            </div>
          </div>
        ),
      },
      {
        id: 'category',
        header: 'Danh mục',
        render: (row) => row.categoryName ?? <span className="text-neutral-400">—</span>,
      },
      {
        id: 'basePrice',
        header: 'Giá',
        sortField: 'basePrice',
        render: (row) => priceFormatter.format(row.basePrice),
      },
      {
        id: 'stock',
        header: 'Biến thể / tồn',
        render: (row) => {
          const stock = row.variants.reduce((sum, variant) => sum + variant.stockQuantity, 0);
          return `${row.variants.length} · ${stock}`;
        },
      },
      {
        id: 'tags',
        header: 'Thẻ',
        render: (row) =>
          row.tags.length === 0 ? (
            <span className="text-neutral-400">—</span>
          ) : (
            <span className="flex flex-wrap gap-1">
              {row.tags.slice(0, 2).map((tag) => (
                <Badge key={tag.id} color="gray">
                  {tag.name}
                </Badge>
              ))}
              {row.tags.length > 2 && <span className="text-xs">+{row.tags.length - 2}</span>}
            </span>
          ),
      },
      {
        id: 'status',
        header: 'Trạng thái',
        sortField: 'active',
        className: 'whitespace-nowrap',
        headerClassName: 'whitespace-nowrap',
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
            <Button variant="secondary" onClick={() => setConfirm({ product: row, mode: 'restore' })}>
              Khôi phục
            </Button>
            {isAdmin && (
              <Button variant="danger" onClick={() => setConfirm({ product: row, mode: 'purge' })}>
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
          <Button variant="danger" onClick={() => setConfirm({ product: row, mode: 'delete' })}>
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
          message: `Sản phẩm "${confirm.product.name}" sẽ bị ẩn khỏi cửa hàng cho tới khi được khôi phục.`,
          confirmText: 'Chuyển vào thùng rác',
        },
        restore: {
          title: 'Khôi phục sản phẩm?',
          message: `Sản phẩm "${confirm.product.name}" sẽ hiển thị lại trong danh sách.`,
          confirmText: 'Khôi phục',
        },
        purge: {
          title: 'Xóa vĩnh viễn?',
          message: `Sản phẩm "${confirm.product.name}" cùng biến thể, ảnh và liên kết thẻ sẽ bị xóa hẳn. Không thể hoàn tác.`,
          confirmText: 'Xóa vĩnh viễn',
        },
      }[confirm.mode]
    : null;

  const toggleTag = (tagId: number) => {
    const next = selectedTagIds.includes(tagId)
      ? selectedTagIds.filter((id) => id !== tagId)
      : [...selectedTagIds, tagId];
    setValue('tagIds', next, { shouldDirty: true });
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold">Sản phẩm</h1>
          <p className="text-sm text-neutral-600">
            Quản lý sản phẩm, biến thể, thẻ và ảnh tải lên.
          </p>
        </div>
        <Button onClick={openCreate}>Tạo sản phẩm</Button>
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
          placeholder="Tên, slug, thương hiệu, chất liệu"
          value={filters.keyword}
          onChange={(event) => setFilters({ ...filters, keyword: event.target.value })}
        />
        <Select
          label="Danh mục"
          value={filters.categoryId}
          onChange={(event) => setFilters({ ...filters, categoryId: event.target.value })}
        >
          <option value="">Tất cả</option>
          {categoryOptions.map((option) => (
            <option key={option.id} value={option.id}>
              {option.name}
            </option>
          ))}
        </Select>
        <Select
          label="Thẻ"
          value={filters.tagId}
          onChange={(event) => setFilters({ ...filters, tagId: event.target.value })}
        >
          <option value="">Tất cả</option>
          {tagOptions.map((option) => (
            <option key={option.id} value={option.id}>
              {option.name}
            </option>
          ))}
        </Select>
        <Input
          label="Giá từ"
          type="number"
          min={0}
          value={filters.minPrice}
          onChange={(event) => setFilters({ ...filters, minPrice: event.target.value })}
        />
        <Input
          label="Giá đến"
          type="number"
          min={0}
          value={filters.maxPrice}
          onChange={(event) => setFilters({ ...filters, maxPrice: event.target.value })}
        />
        <Input
          label="Size"
          placeholder="M, L, XL…"
          value={filters.variantSize}
          onChange={(event) => setFilters({ ...filters, variantSize: event.target.value })}
        />
        <Input
          label="Màu"
          placeholder="Đen, Trắng…"
          value={filters.color}
          onChange={(event) => setFilters({ ...filters, color: event.target.value })}
        />
        <Select
          label="Tồn kho"
          value={filters.inStock}
          onChange={(event) => setFilters({ ...filters, inStock: event.target.value })}
        >
          <option value="">Tất cả</option>
          <option value="true">Còn hàng</option>
          <option value="false">Hết hàng</option>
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
        emptyTitle={tab === 'trash' ? 'Thùng rác đang trống' : 'Chưa có sản phẩm nào'}
        emptyDescription={
          tab === 'trash'
            ? 'Sản phẩm bị xóa mềm sẽ xuất hiện ở đây để khôi phục.'
            : 'Tạo sản phẩm đầu tiên hoặc xóa bộ lọc để xem tất cả.'
        }
      />

      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editing ? 'Sửa sản phẩm' : 'Tạo sản phẩm'}
      >
        <form onSubmit={submitForm} className="space-y-4" noValidate>
          <div className="max-h-[65vh] space-y-4 overflow-y-auto pr-1">
            <FormBanner message={formError} />
            <Input label="Tên sản phẩm" error={errors.name?.message} {...register('name')} />
            <Input
              label="Slug"
              placeholder="Để trống để tự sinh từ tên"
              error={errors.slug?.message}
              {...register('slug')}
            />
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <Input
                label="Giá gốc"
                type="number"
                min={0}
                step="0.01"
                error={errors.basePrice?.message}
                {...register('basePrice')}
              />
              <Input
                label="Khối lượng (gram)"
                type="number"
                min={0}
                error={errors.weightGrams?.message}
                {...register('weightGrams')}
              />
              <Input label="Thương hiệu" error={errors.brand?.message} {...register('brand')} />
              <Input label="Chất liệu" error={errors.material?.message} {...register('material')} />
            </div>
            <Select label="Danh mục" error={errors.categoryId?.message} {...register('categoryId')}>
              <option value="">Không có</option>
              {categoryOptions.map((option) => (
                <option key={option.id} value={option.id}>
                  {option.name}
                </option>
              ))}
            </Select>
            <Textarea
              label="Mô tả"
              rows={3}
              error={errors.description?.message}
              {...register('description')}
            />

            <fieldset className="border border-neutral-200 p-3">
              <legend className="px-1 text-sm font-semibold">Thẻ</legend>
              {tagOptions.length === 0 ? (
                <p className="text-sm text-neutral-500">Chưa có thẻ nào.</p>
              ) : (
                <div className="flex flex-wrap gap-x-4">
                  {tagOptions.map((tag) => (
                    <label key={tag.id} className="inline-flex min-h-[44px] items-center gap-2 text-sm">
                      <input
                        type="checkbox"
                        className="h-5 w-5 accent-[#e60012]"
                        checked={selectedTagIds.includes(tag.id)}
                        onChange={() => toggleTag(tag.id)}
                      />
                      {tag.name}
                    </label>
                  ))}
                </div>
              )}
            </fieldset>

            <fieldset className="border border-neutral-200 p-3">
              <legend className="px-1 text-sm font-semibold">Biến thể</legend>
              <p className="mb-2 text-xs text-neutral-500">
                Tồn kho của biến thể đã có chỉ thay đổi ở màn hình kho của Staff/Admin.
              </p>
              {errors.variants?.message && (
                <p className="mb-2 text-xs text-red-600">{errors.variants.message}</p>
              )}
              <div className="space-y-3">
                {fields.map((field, index) => {
                  const variantErrors = errors.variants?.[index];
                  return (
                    <div key={field.id} className="grid grid-cols-1 gap-2 sm:grid-cols-4">
                      <Input
                        label="Size"
                        error={variantErrors?.size?.message}
                        {...register(`variants.${index}.size`)}
                      />
                      <Input
                        label="Màu"
                        error={variantErrors?.color?.message}
                        {...register(`variants.${index}.color`)}
                      />
                      <Input
                        label="Tồn ban đầu"
                        type="number"
                        min={0}
                        disabled={Boolean(watchedVariants[index]?.variantId)}
                        error={variantErrors?.stockQuantity?.message}
                        {...register(`variants.${index}.stockQuantity`)}
                      />
                      <div className="flex items-end">
                        <Button
                          type="button"
                          variant="secondary"
                          onClick={() => remove(index)}
                          disabled={fields.length <= 1}
                        >
                          Bỏ
                        </Button>
                      </div>
                    </div>
                  );
                })}
              </div>
              <div className="mt-3">
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => append({ variantId: null, size: '', color: '', stockQuantity: '0' })}
                >
                  Thêm biến thể
                </Button>
              </div>
            </fieldset>

            {editing && (
              <fieldset className="border border-neutral-200 p-3">
                <legend className="px-1 text-sm font-semibold">Ảnh sản phẩm</legend>
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  onChange={handleUpload}
                  disabled={imageBusy}
                  className="hidden"
                />
                <Button
                  type="button"
                  variant="secondary"
                  disabled={imageBusy}
                  isLoading={imageBusy}
                  onClick={() => fileInputRef.current?.click()}
                >
                  Chọn ảnh
                </Button>
                <p className="mt-1 text-xs text-neutral-500">
                  JPEG, PNG hoặc WebP, tối đa 2 MB. Ảnh đầu tiên tự động là ảnh chính.
                </p>
                {imageError && (
                  <p role="alert" className="mt-2 border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
                    {imageError}
                  </p>
                )}
                <div className="mt-3 flex flex-wrap gap-3">
                  {images.length === 0 && <p className="text-sm text-neutral-500">Chưa có ảnh.</p>}
                  {images.map((image) => (
                    <div key={image.id} className="w-28 space-y-1">
                      <img
                        src={image.imageUrl}
                        alt={image.originalFilename}
                        className="h-24 w-28 border border-neutral-200 object-cover"
                      />
                      {image.primary ? (
                        <Badge color="green">Ảnh chính</Badge>
                      ) : (
                        <button
                          type="button"
                          className="text-xs underline"
                          disabled={imageBusy}
                          onClick={() =>
                            handleImageAction(
                              () => setPrimaryProductImage(editing.id, image.id),
                              'Đã đặt ảnh chính',
                            )
                          }
                        >
                          Đặt ảnh chính
                        </button>
                      )}
                      <button
                        type="button"
                        className="block text-xs text-red-700 underline"
                        disabled={imageBusy}
                        onClick={() =>
                          handleImageAction(
                            () => deleteProductImage(editing.id, image.id),
                            'Đã xóa ảnh',
                          )
                        }
                      >
                        Xóa ảnh
                      </button>
                    </div>
                  ))}
                </div>
              </fieldset>
            )}

            <Checkbox label="Đang hoạt động" {...register('active')} />
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <Button variant="secondary" type="button" onClick={() => setFormOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" isLoading={isSubmitting}>
              {editing ? 'Lưu thay đổi' : 'Tạo sản phẩm'}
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
