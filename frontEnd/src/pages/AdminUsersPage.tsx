import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type FormEvent,
} from "react";
import axios from "axios";
import axiosClient from "../api/axiosClient";
import { getApiErrorMessage } from "../api/errorUtils";
import {
  normalizeEmail,
  normalizePhone,
  validateEmailField,
  validateFullNameField,
  validateNewPasswordField,
  validatePhoneField,
} from "../api/validators";
import { useAuth, type UserRole } from "../auth/AuthContext";
import { Badge, EmptyState, Skeleton } from "../components/ui/Feedback";
import { Button } from "../components/ui/Button";
import { Input, Select } from "../components/ui/FormControls";
import { ConfirmDialog, Modal } from "../components/ui/Modal";

type AccountStatus = "ACTIVE" | "LOCKED";

type AdminUser = {
  id: number;
  email: string;
  phone: string;
  fullName: string | null;
  role: UserRole;
  accountStatus: AccountStatus;
  emailVerified: boolean;
  createdAt: string;
  updatedAt: string | null;
  createdBy: string | null;
  updatedBy: string | null;
  deletedAt: string | null;
  deletedBy: string | null;
};

type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  from: number;
  to: number;
};

const PAGE_SIZES = [10, 20, 50, 100] as const;

export function AdminUsersPage() {
  const { user: currentUser } = useAuth();

  const [users, setUsers] = useState<AdminUser[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [fromIdx, setFromIdx] = useState(0);
  const [toIdx, setToIdx] = useState(0);

  const [tab, setTab] = useState<"active" | "trash">("active");
  const [page, setPage] = useState(0);
  const [size, setSize] = useState<number>(10);
  const [sort, setSort] = useState("createdAt,desc");

  // 5+ filters (FR-3.2)
  const [keyword, setKeyword] = useState("");
  const [debouncedKeyword, setDebouncedKeyword] = useState("");
  const [roleFilter, setRoleFilter] = useState<string>("");
  const [statusFilter, setStatusFilter] = useState<string>("");
  const [verifiedFilter, setVerifiedFilter] = useState<string>("");
  const [createdFrom, setCreatedFrom] = useState("");
  const [createdTo, setCreatedTo] = useState("");
  const [filtersOpen, setFiltersOpen] = useState(true);

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionBusyId, setActionBusyId] = useState<number | null>(null);

  // Create modal
  const [createOpen, setCreateOpen] = useState(false);
  const [createForm, setCreateForm] = useState({
    email: "",
    phone: "",
    fullName: "",
    password: "",
    role: "CUSTOMER" as UserRole,
  });
  const [createErrors, setCreateErrors] = useState<
    Record<string, string | undefined>
  >({});
  const [createServerError, setCreateServerError] = useState<string | null>(
    null,
  );
  const [creating, setCreating] = useState(false);

  // Edit modal
  const [editingUser, setEditingUser] = useState<AdminUser | null>(null);
  const [editRole, setEditRole] = useState<UserRole>("CUSTOMER");
  const [editStatus, setEditStatus] = useState<AccountStatus>("ACTIVE");
  const [editServerError, setEditServerError] = useState<string | null>(null);
  const [savingEdit, setSavingEdit] = useState(false);

  // Confirm dialogs
  const [confirmSoftDelete, setConfirmSoftDelete] = useState<AdminUser | null>(
    null,
  );
  const [confirmHardDelete, setConfirmHardDelete] = useState<AdminUser | null>(
    null,
  );
  const [confirmSelfEditOpen, setConfirmSelfEditOpen] = useState(false);

  // Toast with optional Undo (FR-2.7) or error feedback
  const [toast, setToast] = useState<{
    message: string;
    undoUserId?: number;
    isError?: boolean;
  } | null>(null);
  const toastTimerRef = useRef<number | null>(null);
  const requestSeqRef = useRef(0);
  const abortControllerRef = useRef<AbortController | null>(null);

  const dateRangeInvalid = Boolean(
    createdFrom && createdTo && createdFrom > createdTo,
  );

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedKeyword(keyword);
      setPage(0);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [keyword]);

  useEffect(
    () => () => {
      if (toastTimerRef.current !== null) {
        window.clearTimeout(toastTimerRef.current);
      }
      abortControllerRef.current?.abort();
    },
    [],
  );

  const showToast = useCallback(
    (message: string, options?: { undoUserId?: number; isError?: boolean }) => {
      if (toastTimerRef.current !== null) {
        window.clearTimeout(toastTimerRef.current);
      }
      setToast({
        message,
        undoUserId: options?.undoUserId,
        isError: options?.isError,
      });
      toastTimerRef.current = window.setTimeout(() => {
        setToast(null);
        toastTimerRef.current = null;
      }, 6000);
    },
    [],
  );

  const fetchUsers = useCallback(async () => {
    if (dateRangeInvalid) {
      abortControllerRef.current?.abort();
      ++requestSeqRef.current;
      setUsers([]);
      setTotalElements(0);
      setFromIdx(0);
      setToIdx(0);
      setLoadError(null);
      setLoading(false);
      return;
    }

    abortControllerRef.current?.abort();
    const controller = new AbortController();
    abortControllerRef.current = controller;
    const seq = ++requestSeqRef.current;

    setLoading(true);
    setLoadError(null);
    try {
      const params = new URLSearchParams();
      params.set("page", String(page));
      params.set("size", String(size));
      params.set("sort", sort);
      params.set("deletedOnly", String(tab === "trash"));
      if (debouncedKeyword.trim())
        params.set("keyword", debouncedKeyword.trim());
      if (roleFilter) params.set("role", roleFilter);
      if (statusFilter) params.set("accountStatus", statusFilter);
      if (verifiedFilter) params.set("emailVerified", verifiedFilter);
      if (createdFrom)
        params.set(
          "createdFrom",
          new Date(`${createdFrom}T00:00:00`).toISOString(),
        );
      if (createdTo)
        params.set(
          "createdTo",
          new Date(`${createdTo}T23:59:59.999`).toISOString(),
        );

      const res = await axiosClient.get<PageResponse<AdminUser>>(
        `/admin/users?${params.toString()}`,
        {
          signal: controller.signal,
        },
      );

      if (seq !== requestSeqRef.current) return;

      setUsers(res.data.content);
      setTotalElements(res.data.totalElements);
      setFromIdx(res.data.from);
      setToIdx(res.data.to);

      // Clamp out-of-range page after deletions (including when totalElements drops to 0)
      if (res.data.totalElements === 0 && page > 0) {
        setPage(0);
      } else if (
        res.data.content.length === 0 &&
        page > 0 &&
        res.data.totalElements > 0
      ) {
        const lastValidPage = Math.max(
          0,
          Math.ceil(res.data.totalElements / size) - 1,
        );
        if (lastValidPage !== page) {
          setPage(lastValidPage);
        }
      }
    } catch (error) {
      if (axios.isCancel(error) || seq !== requestSeqRef.current) return;
      setLoadError(
        getApiErrorMessage(error, "Không thể tải danh sách người dùng."),
      );
    } finally {
      if (seq === requestSeqRef.current) {
        setLoading(false);
      }
    }
  }, [
    createdFrom,
    createdTo,
    dateRangeInvalid,
    debouncedKeyword,
    page,
    roleFilter,
    size,
    sort,
    statusFilter,
    tab,
    verifiedFilter,
  ]);

  useEffect(() => {
    void Promise.resolve().then(fetchUsers);
  }, [fetchUsers]);

  const resetFilters = () => {
    setKeyword("");
    setDebouncedKeyword("");
    setRoleFilter("");
    setStatusFilter("");
    setVerifiedFilter("");
    setCreatedFrom("");
    setCreatedTo("");
    setPage(0);
  };

  const handleCreateSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setCreateServerError(null);

    const nextErr: Record<string, string | undefined> = {
      email: validateEmailField(createForm.email),
      phone: validatePhoneField(createForm.phone),
      password: validateNewPasswordField(createForm.password),
      fullName: validateFullNameField(createForm.fullName),
    };

    setCreateErrors(nextErr);
    if (Object.values(nextErr).some(Boolean)) return;

    setCreating(true);
    try {
      await axiosClient.post("/admin/users", {
        email: normalizeEmail(createForm.email),
        phone: normalizePhone(createForm.phone),
        fullName: createForm.fullName.trim() || null,
        password: createForm.password,
        role: createForm.role,
      });
      setCreateOpen(false);
      setCreateForm({
        email: "",
        phone: "",
        fullName: "",
        password: "",
        role: "CUSTOMER",
      });
      showToast("Đã tạo người dùng mới.");
      void fetchUsers();
    } catch (error) {
      setCreateServerError(
        getApiErrorMessage(error, "Không thể tạo người dùng."),
      );
    } finally {
      setCreating(false);
    }
  };

  const openEdit = (u: AdminUser) => {
    setEditingUser(u);
    setEditRole(u.role);
    setEditStatus(u.accountStatus);
    setEditServerError(null);
  };

  const performEditSave = async () => {
    if (!editingUser) return;
    setEditServerError(null);
    setSavingEdit(true);
    try {
      await axiosClient.patch(`/admin/users/${editingUser.id}`, {
        role: editRole,
        accountStatus: editStatus,
      });
      setConfirmSelfEditOpen(false);
      setEditingUser(null);
      showToast("Đã cập nhật vai trò/trạng thái người dùng.");
      void fetchUsers();
    } catch (error) {
      setConfirmSelfEditOpen(false);
      setEditServerError(
        getApiErrorMessage(error, "Không thể cập nhật người dùng."),
      );
    } finally {
      setSavingEdit(false);
    }
  };

  const handleEditSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!editingUser) return;
    if (selfDowngradeOrLock) {
      setConfirmSelfEditOpen(true);
      return;
    }
    await performEditSave();
  };

  const handleSoftDelete = async () => {
    if (!confirmSoftDelete) return;
    const target = confirmSoftDelete;
    setActionBusyId(target.id);
    try {
      await axiosClient.delete(`/admin/users/${target.id}`);
      setConfirmSoftDelete(null);
      showToast(`Đã chuyển ${target.email} vào thùng rác.`, {
        undoUserId: target.id,
      });
      void fetchUsers();
    } catch (error) {
      setConfirmSoftDelete(null);
      showToast(getApiErrorMessage(error, "Không thể xóa người dùng."), {
        isError: true,
      });
    } finally {
      setActionBusyId(null);
    }
  };

  const handleRestore = async (id: number) => {
    setActionBusyId(id);
    try {
      await axiosClient.post(`/admin/users/${id}/restore`);
      showToast("Đã khôi phục người dùng.");
      void fetchUsers();
    } catch (error) {
      showToast(getApiErrorMessage(error, "Không thể khôi phục người dùng."), {
        isError: true,
      });
    } finally {
      setActionBusyId(null);
    }
  };

  const handleHardDelete = async () => {
    if (!confirmHardDelete) return;
    const target = confirmHardDelete;
    setActionBusyId(target.id);
    try {
      await axiosClient.delete(`/admin/users/${target.id}/permanent`);
      setConfirmHardDelete(null);
      showToast(`Đã xóa vĩnh viễn ${target.email}.`);
      void fetchUsers();
    } catch (error) {
      setConfirmHardDelete(null);
      showToast(
        getApiErrorMessage(error, "Không thể xóa vĩnh viễn người dùng."),
        { isError: true },
      );
    } finally {
      setActionBusyId(null);
    }
  };

  const totalPages = Math.max(1, Math.ceil(totalElements / size));
  const isEditingSelf =
    editingUser !== null && editingUser.id === currentUser?.id;
  const selfDowngradeOrLock =
    isEditingSelf && (editRole !== "ADMIN" || editStatus !== "ACTIVE");

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-neutral-900">
            Quản lý người dùng
          </h1>
          <p className="text-sm text-neutral-600">
            Tạo tài khoản, phân quyền (Admin/Staff/Customer), khóa/mở khóa và
            khôi phục từ thùng rác.
          </p>
        </div>
        <Button
          onClick={() => {
            setCreateErrors({});
            setCreateServerError(null);
            setCreateOpen(true);
          }}
        >
          + Tạo người dùng
        </Button>
      </div>

      {/* Tabs: Active (non-deleted) vs Trash */}
      <div className="flex items-center justify-between border-b border-neutral-200">
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => {
              setTab("active");
              setPage(0);
            }}
            className={`px-4 py-2.5 text-sm font-semibold border-b-2 ${
              tab === "active"
                ? "border-[#e60012] text-[#e60012]"
                : "border-transparent text-neutral-600 hover:text-neutral-900"
            }`}
          >
            Tài khoản
          </button>
          <button
            type="button"
            onClick={() => {
              setTab("trash");
              setPage(0);
            }}
            className={`px-4 py-2.5 text-sm font-semibold border-b-2 ${
              tab === "trash"
                ? "border-[#e60012] text-[#e60012]"
                : "border-transparent text-neutral-600 hover:text-neutral-900"
            }`}
          >
            Thùng rác
          </button>
        </div>
        <button
          type="button"
          onClick={() => setFiltersOpen((v) => !v)}
          className="text-xs font-medium text-neutral-600 hover:text-neutral-900 px-2 py-2"
        >
          {filtersOpen ? "Ẩn bộ lọc" : "Hiện bộ lọc"}
        </button>
      </div>

      {/* Filter Panel (5+ options) */}
      {filtersOpen && (
        <section className="border border-neutral-200 bg-neutral-50 p-4 space-y-3">
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            <Input
              label="Từ khóa"
              placeholder="Email, SĐT, họ tên..."
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
            />
            <Select
              label="Vai trò"
              value={roleFilter}
              onChange={(e) => {
                setRoleFilter(e.target.value);
                setPage(0);
              }}
            >
              <option value="">Tất cả vai trò</option>
              <option value="ADMIN">ADMIN</option>
              <option value="STAFF">STAFF</option>
              <option value="CUSTOMER">CUSTOMER</option>
            </Select>
            <Select
              label="Trạng thái"
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value);
                setPage(0);
              }}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="LOCKED">LOCKED</option>
            </Select>
            <Select
              label="Xác thực email"
              value={verifiedFilter}
              onChange={(e) => {
                setVerifiedFilter(e.target.value);
                setPage(0);
              }}
            >
              <option value="">Tất cả</option>
              <option value="true">Đã xác thực</option>
              <option value="false">Chưa xác thực</option>
            </Select>
            <Input
              label="Tạo từ ngày"
              type="date"
              value={createdFrom}
              onChange={(e) => {
                setCreatedFrom(e.target.value);
                setPage(0);
              }}
              error={
                dateRangeInvalid
                  ? "Ngày bắt đầu phải trước hoặc bằng ngày kết thúc."
                  : undefined
              }
            />
            <Input
              label="Tạo đến ngày"
              type="date"
              value={createdTo}
              onChange={(e) => {
                setCreatedTo(e.target.value);
                setPage(0);
              }}
            />
          </div>
          <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
            <div className="flex items-center gap-2">
              <label
                htmlFor="user-sort"
                className="text-xs font-medium text-neutral-600"
              >
                Sắp xếp:
              </label>
              <select
                id="user-sort"
                value={sort}
                onChange={(e) => {
                  setSort(e.target.value);
                  setPage(0);
                }}
                className="min-h-[36px] border border-neutral-300 bg-white px-2 text-xs"
              >
                <option value="createdAt,desc">Mới nhất</option>
                <option value="createdAt,asc">Cũ nhất</option>
                <option value="email,asc">Email A–Z</option>
                <option value="role,asc">Vai trò</option>
              </select>
            </div>
            <Button variant="secondary" onClick={resetFilters}>
              Xóa bộ lọc
            </Button>
          </div>
        </section>
      )}

      {loadError && (
        <div
          role="alert"
          className="flex items-center justify-between border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
        >
          <span>{loadError}</span>
          <Button variant="secondary" onClick={() => void fetchUsers()}>
            Thử lại
          </Button>
        </div>
      )}

      {/* Stats + Page Size */}
      <div className="flex flex-wrap items-center justify-between gap-3 text-sm text-neutral-600">
        <span>
          Đang hiển thị{" "}
          <strong>
            {fromIdx}–{toIdx}
          </strong>{" "}
          trong tổng số <strong>{totalElements}</strong> kết quả
        </span>
        <div className="flex items-center gap-2">
          <label htmlFor="user-page-size" className="text-xs">
            Hiển thị:
          </label>
          <select
            id="user-page-size"
            value={size}
            onChange={(e) => {
              setSize(Number(e.target.value));
              setPage(0);
            }}
            className="min-h-[36px] border border-neutral-300 bg-white px-2 text-xs"
          >
            {PAGE_SIZES.map((s) => (
              <option key={s} value={s}>
                {s} / trang
              </option>
            ))}
          </select>
        </div>
      </div>

      {/* Table */}
      {loading ? (
        <div className="space-y-2">
          <Skeleton className="h-12 w-full" />
          <Skeleton className="h-12 w-full" />
          <Skeleton className="h-12 w-full" />
        </div>
      ) : users.length === 0 ? (
        <EmptyState
          title={
            tab === "trash" ? "Thùng rác trống" : "Không tìm thấy người dùng"
          }
          description={
            tab === "trash"
              ? "Chưa có tài khoản nào bị xóa mềm."
              : "Thử thay đổi bộ lọc hoặc tạo người dùng mới."
          }
          actionLabel={tab === "active" ? "Xóa bộ lọc" : undefined}
          onAction={tab === "active" ? resetFilters : undefined}
        />
      ) : (
        <div className="overflow-x-auto border border-neutral-200 bg-white">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-neutral-200 bg-neutral-50 text-xs uppercase text-neutral-600">
              <tr>
                <th className="px-4 py-3">Người dùng</th>
                <th className="px-4 py-3">Vai trò</th>
                <th className="px-4 py-3">Trạng thái</th>
                <th className="px-4 py-3">Kiểm toán</th>
                <th className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-neutral-200">
              {users.map((u) => {
                const isSelf = u.id === currentUser?.id;
                const isOtherAdmin = u.role === "ADMIN" && !isSelf;
                const deleteBlocked = isSelf || isOtherAdmin;
                const deleteBlockedReason = isSelf
                  ? "Không thể xóa tài khoản đang đăng nhập"
                  : isOtherAdmin
                    ? "Không thể xóa tài khoản admin khác"
                    : undefined;
                return (
                  <tr key={u.id} className="hover:bg-neutral-50">
                    <td className="px-4 py-3">
                      <div className="font-medium text-neutral-900">
                        {u.fullName || "—"}
                        {isSelf && (
                          <span className="ml-2 text-xs font-normal text-neutral-500">
                            (Bạn)
                          </span>
                        )}
                      </div>
                      <div className="text-xs text-neutral-600">{u.email}</div>
                      <div className="text-xs text-neutral-500">{u.phone}</div>
                    </td>
                    <td className="px-4 py-3">
                      <Badge color={u.role === "ADMIN" ? "amber" : "gray"}>
                        {u.role}
                      </Badge>
                    </td>
                    <td className="px-4 py-3 space-y-1">
                      <div>
                        <Badge
                          color={u.accountStatus === "ACTIVE" ? "green" : "red"}
                        >
                          {u.accountStatus}
                        </Badge>
                      </div>
                      <div className="text-xs text-neutral-500">
                        {u.emailVerified
                          ? "Email đã xác thực"
                          : "Chưa xác thực"}
                      </div>
                    </td>
                    <td className="px-4 py-3 text-xs text-neutral-500">
                      <div>
                        Tạo: {new Date(u.createdAt).toLocaleDateString("vi-VN")}
                      </div>
                      {u.createdBy && <div>Bởi: {u.createdBy}</div>}
                      {u.updatedBy && <div>Sửa: {u.updatedBy}</div>}
                      {u.deletedBy && (
                        <div className="text-red-600">Xóa: {u.deletedBy}</div>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right">
                      {tab === "active" ? (
                        <div className="inline-flex flex-wrap justify-end gap-2">
                          <Button
                            variant="secondary"
                            onClick={() => openEdit(u)}
                          >
                            Sửa
                          </Button>
                          <Button
                            variant="danger"
                            disabled={actionBusyId === u.id || deleteBlocked}
                            title={deleteBlockedReason}
                            onClick={() => setConfirmSoftDelete(u)}
                          >
                            Xóa
                          </Button>
                        </div>
                      ) : (
                        <div className="inline-flex flex-wrap justify-end gap-2">
                          <Button
                            variant="secondary"
                            isLoading={actionBusyId === u.id}
                            onClick={() => void handleRestore(u.id)}
                          >
                            Khôi phục
                          </Button>
                          <Button
                            variant="danger"
                            disabled={actionBusyId === u.id || deleteBlocked}
                            title={deleteBlockedReason}
                            onClick={() => setConfirmHardDelete(u)}
                          >
                            Xóa vĩnh viễn
                          </Button>
                        </div>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-end gap-2">
          <Button
            variant="secondary"
            disabled={page === 0}
            onClick={() => setPage((p) => p - 1)}
          >
            Trước
          </Button>
          <span className="text-sm text-neutral-600">
            Trang {page + 1} / {totalPages}
          </span>
          <Button
            variant="secondary"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
          >
            Sau
          </Button>
        </div>
      )}

      {/* Create Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Tạo người dùng mới"
      >
        {createServerError && (
          <div
            role="alert"
            className="mb-3 border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
          >
            {createServerError}
          </div>
        )}
        <form onSubmit={handleCreateSubmit} noValidate className="space-y-3">
          <Input
            label="Email"
            type="email"
            value={createForm.email}
            onChange={(e) =>
              setCreateForm((p) => ({ ...p, email: e.target.value }))
            }
            error={createErrors.email}
            disabled={creating}
          />
          <Input
            label="Số điện thoại"
            type="tel"
            value={createForm.phone}
            onChange={(e) =>
              setCreateForm((p) => ({ ...p, phone: e.target.value }))
            }
            error={createErrors.phone}
            disabled={creating}
          />
          <Input
            label="Họ và tên"
            value={createForm.fullName}
            onChange={(e) =>
              setCreateForm((p) => ({ ...p, fullName: e.target.value }))
            }
            error={createErrors.fullName}
            disabled={creating}
          />
          <Input
            label="Mật khẩu"
            type="password"
            placeholder="Tối thiểu 9 ký tự"
            value={createForm.password}
            onChange={(e) =>
              setCreateForm((p) => ({ ...p, password: e.target.value }))
            }
            error={createErrors.password}
            disabled={creating}
          />
          <Select
            label="Vai trò"
            value={createForm.role}
            onChange={(e) =>
              setCreateForm((p) => ({ ...p, role: e.target.value as UserRole }))
            }
            disabled={creating}
          >
            <option value="CUSTOMER">CUSTOMER</option>
            <option value="STAFF">STAFF</option>
            <option value="ADMIN">ADMIN</option>
          </Select>
          <div className="flex justify-end gap-2 pt-2">
            <Button
              type="button"
              variant="secondary"
              onClick={() => setCreateOpen(false)}
              disabled={creating}
            >
              Hủy
            </Button>
            <Button type="submit" isLoading={creating}>
              Tạo tài khoản
            </Button>
          </div>
        </form>
      </Modal>

      {/* Edit Modal */}
      <Modal
        open={editingUser !== null}
        onClose={() => setEditingUser(null)}
        title="Cập nhật người dùng"
      >
        {editingUser && (
          <form onSubmit={handleEditSubmit} className="space-y-4">
            <p className="text-sm text-neutral-600">{editingUser.email}</p>
            {selfDowngradeOrLock && (
              <div
                role="alert"
                className="border border-amber-300 bg-amber-50 px-3 py-2 text-xs text-amber-900"
              >
                Cảnh báo: bạn đang thay đổi vai trò hoặc khóa chính tài khoản
                của mình. Bạn sẽ mất quyền quản trị ngay lập tức.
              </div>
            )}
            {editServerError && (
              <div
                role="alert"
                className="border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
              >
                {editServerError}
              </div>
            )}
            <Select
              label="Vai trò"
              value={editRole}
              onChange={(e) => setEditRole(e.target.value as UserRole)}
              disabled={savingEdit}
            >
              <option value="CUSTOMER">CUSTOMER</option>
              <option value="STAFF">STAFF</option>
              <option value="ADMIN">ADMIN</option>
            </Select>
            <Select
              label="Trạng thái"
              value={editStatus}
              onChange={(e) => setEditStatus(e.target.value as AccountStatus)}
              disabled={savingEdit}
            >
              <option value="ACTIVE">ACTIVE</option>
              <option value="LOCKED">LOCKED</option>
            </Select>
            <div className="flex justify-end gap-2 pt-2">
              <Button
                type="button"
                variant="secondary"
                onClick={() => setEditingUser(null)}
                disabled={savingEdit}
              >
                Hủy
              </Button>
              <Button type="submit" isLoading={savingEdit}>
                Lưu thay đổi
              </Button>
            </div>
          </form>
        )}
      </Modal>

      {/* Soft Delete Confirm */}
      <ConfirmDialog
        open={confirmSoftDelete !== null}
        onClose={() => setConfirmSoftDelete(null)}
        onConfirm={() => void handleSoftDelete()}
        title="Chuyển vào thùng rác?"
        message={`Tài khoản ${confirmSoftDelete?.email ?? ""} sẽ bị khóa và chuyển vào thùng rác. Bạn có thể khôi phục lại sau.`}
        confirmText="Xóa"
        isLoading={actionBusyId === confirmSoftDelete?.id}
      />

      {/* Hard Delete Confirm */}
      <ConfirmDialog
        open={confirmHardDelete !== null}
        onClose={() => setConfirmHardDelete(null)}
        onConfirm={() => void handleHardDelete()}
        title="Xóa vĩnh viễn người dùng?"
        message={`Cảnh báo: xóa vĩnh viễn ${confirmHardDelete?.email ?? ""} sẽ xóa toàn bộ hồ sơ, giỏ hàng, token và đơn hàng liên quan. Hành động này không thể hoàn tác.`}
        confirmText="Xóa vĩnh viễn"
        isLoading={actionBusyId === confirmHardDelete?.id}
      />

      {/* Self-Downgrade / Self-Lock Confirm */}
      <ConfirmDialog
        open={confirmSelfEditOpen}
        onClose={() => setConfirmSelfEditOpen(false)}
        onConfirm={() => void performEditSave()}
        title="Xác nhận thay đổi tài khoản của chính bạn?"
        message="Bạn đang hạ vai trò hoặc khóa tài khoản đang đăng nhập. Sau khi lưu, bạn sẽ mất quyền quản trị ngay lập tức."
        confirmText="Xác nhận lưu"
        isLoading={savingEdit}
      />

      {/* Undo-capable / Action Toast */}
      {toast && (
        <div
          role={toast.isError ? "alert" : "status"}
          className={`fixed bottom-6 left-1/2 -translate-x-1/2 z-50 flex items-center gap-3 px-5 py-3 text-sm text-white shadow-lg ${
            toast.isError ? "bg-red-700" : "bg-neutral-900"
          }`}
        >
          <span>{toast.message}</span>
          {toast.undoUserId !== undefined && (
            <button
              type="button"
              onClick={() => void handleRestore(toast.undoUserId!)}
              className="font-semibold text-amber-300 underline hover:text-amber-200"
            >
              Hoàn tác
            </button>
          )}
        </div>
      )}
    </div>
  );
}
