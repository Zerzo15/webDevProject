import { useEffect, useRef, useState, type SyntheticEvent } from "react";
import { useNavigate } from "react-router-dom";
import axiosClient from "../api/axiosClient";
import { getApiErrorMessage } from "../api/errorUtils";
import {
  normalizePhone,
  validateFullNameField,
  validateNewPasswordField,
  validatePhoneField,
} from "../api/validators";
import { useAuth } from "../auth/AuthContext";
import { Badge, Toast } from "../components/ui/Feedback";
import { Button } from "../components/ui/Button";
import { Input } from "../components/ui/FormControls";

export function ProfilePage() {
  const { user, refreshUser, logout } = useAuth();
  const navigate = useNavigate();

  const [fullNameDraft, setFullNameDraft] = useState<string | null>(null);
  const [phoneDraft, setPhoneDraft] = useState<string | null>(null);
  const fullName = fullNameDraft ?? user?.fullName ?? "";
  const phone = phoneDraft ?? user?.phone ?? "";
  const [profileErrors, setProfileErrors] = useState<{
    fullName?: string;
    phone?: string;
  }>({});
  const [profileError, setProfileError] = useState<string | null>(null);
  const [isSavingProfile, setIsSavingProfile] = useState(false);

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmNewPassword, setConfirmNewPassword] = useState("");
  const [pwdErrors, setPwdErrors] = useState<{
    currentPassword?: string;
    newPassword?: string;
    confirmNewPassword?: string;
  }>({});
  const [pwdError, setPwdError] = useState<string | null>(null);
  const [isChangingPwd, setIsChangingPwd] = useState(false);

  const [toast, setToast] = useState<string | null>(null);
  const toastTimerRef = useRef<number | null>(null);

  useEffect(
    () => () => {
      if (toastTimerRef.current !== null) {
        window.clearTimeout(toastTimerRef.current);
      }
    },
    [],
  );

  const showToast = (msg: string) => {
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    setToast(msg);
    toastTimerRef.current = window.setTimeout(() => {
      setToast(null);
      toastTimerRef.current = null;
    }, 3000);
  };

  const handleSaveProfile = async (e: SyntheticEvent) => {
    e.preventDefault();
    setProfileError(null);

    const nameErr = validateFullNameField(fullName);
    const phoneErr = validatePhoneField(phone);
    setProfileErrors({ fullName: nameErr, phone: phoneErr });
    if (nameErr || phoneErr) return;

    setIsSavingProfile(true);
    try {
      await axiosClient.patch("/user/me", {
        fullName: fullName.trim() || null,
        phone: normalizePhone(phone),
      });
      await refreshUser();
      setFullNameDraft(null);
      setPhoneDraft(null);
      showToast("Đã cập nhật hồ sơ cá nhân.");
    } catch (error) {
      setProfileError(getApiErrorMessage(error, "Không thể cập nhật hồ sơ."));
    } finally {
      setIsSavingProfile(false);
    }
  };

  const validatePasswordFields = () => {
    const next: typeof pwdErrors = {};
    if (!currentPassword)
      next.currentPassword = "Vui lòng nhập mật khẩu hiện tại.";
    const newPwdErr = validateNewPasswordField(newPassword);
    if (newPwdErr) next.newPassword = newPwdErr;
    else if (newPassword === currentPassword)
      next.newPassword = "Mật khẩu mới phải khác mật khẩu hiện tại.";
    if (!confirmNewPassword)
      next.confirmNewPassword = "Vui lòng xác nhận mật khẩu mới.";
    else if (confirmNewPassword !== newPassword)
      next.confirmNewPassword = "Mật khẩu xác nhận không khớp.";
    return next;
  };

  const handleChangePassword = async (e: SyntheticEvent) => {
    e.preventDefault();
    setPwdError(null);

    const nextErrors = validatePasswordFields();
    setPwdErrors(nextErrors);
    if (Object.values(nextErrors).some(Boolean)) return;

    setIsChangingPwd(true);
    try {
      await axiosClient.post("/user/me/change-password", {
        currentPassword,
        newPassword,
        confirmNewPassword,
      });
      // Backend revokes all refresh tokens including this browser's; force clean re-login.
      try {
        await logout();
      } catch {
        // AuthProvider clears local access token and user state in finally.
      }
      navigate("/login", {
        replace: true,
        state: {
          message:
            "Đổi mật khẩu thành công. Tất cả phiên đăng nhập đã kết thúc, vui lòng đăng nhập lại.",
        },
      });
    } catch (error) {
      setPwdError(getApiErrorMessage(error, "Không thể đổi mật khẩu."));
    } finally {
      setIsChangingPwd(false);
    }
  };

  if (!user) return null;

  return (
    <div className="mx-auto max-w-3xl px-4 py-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-neutral-200 pb-4">
        <div>
          <h1 className="text-2xl font-bold text-neutral-900">Hồ sơ cá nhân</h1>
          <p className="text-sm text-neutral-600">{user.email}</p>
        </div>
        <div className="flex items-center gap-2">
          <Badge color="gray">{user.role}</Badge>
        </div>
      </div>

      <section className="border border-neutral-200 bg-white p-6">
        <h2 className="text-lg font-semibold text-neutral-900">
          Thông tin tài khoản
        </h2>
        {profileError && (
          <div
            role="alert"
            className="mt-3 border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
          >
            {profileError}
          </div>
        )}
        <form
          onSubmit={handleSaveProfile}
          noValidate
          className="mt-4 space-y-4"
        >
          <Input label="Email" value={user.email} disabled />
          <Input
            label="Họ và tên"
            placeholder="Nguyễn Văn A"
            value={fullName}
            onChange={(e) => {
              const val = e.target.value;
              setFullNameDraft(val);
              if (profileErrors.fullName)
                setProfileErrors((p) => ({
                  ...p,
                  fullName: validateFullNameField(val),
                }));
            }}
            onBlur={() =>
              setProfileErrors((p) => ({
                ...p,
                fullName: validateFullNameField(fullName),
              }))
            }
            error={profileErrors.fullName}
            disabled={isSavingProfile}
          />
          <Input
            label="Số điện thoại"
            type="tel"
            value={phone}
            onChange={(e) => {
              const val = e.target.value;
              setPhoneDraft(val);
              if (profileErrors.phone)
                setProfileErrors((p) => ({
                  ...p,
                  phone: validatePhoneField(val),
                }));
            }}
            onBlur={() =>
              setProfileErrors((p) => ({
                ...p,
                phone: validatePhoneField(phone),
              }))
            }
            error={profileErrors.phone}
            disabled={isSavingProfile}
          />
          <div className="flex justify-end">
            <Button type="submit" isLoading={isSavingProfile}>
              Lưu thay đổi
            </Button>
          </div>
        </form>
      </section>

      <section className="border-2 border-red-500 bg-white p-6">
        <h2 className="text-lg font-semibold text-neutral-900">Đổi mật khẩu</h2>
        <p className="mt-1 text-xs text-neutral-500">
          Sau khi đổi mật khẩu, tất cả phiên đăng nhập (bao gồm phiên hiện tại)
          sẽ kết thúc để bảo mật.
        </p>
        {pwdError && (
          <div
            role="alert"
            className="mt-3 border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
          >
            {pwdError}
          </div>
        )}
        <form
          onSubmit={handleChangePassword}
          noValidate
          className="mt-4 space-y-4"
        >
          <Input
            label="Mật khẩu hiện tại"
            type="password"
            autoComplete="current-password"
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            error={pwdErrors.currentPassword}
            disabled={isChangingPwd}
          />
          <Input
            label="Mật khẩu mới"
            type="password"
            autoComplete="new-password"
            placeholder="Tối thiểu 9 ký tự"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            error={pwdErrors.newPassword}
            disabled={isChangingPwd}
          />
          <Input
            label="Xác nhận mật khẩu mới"
            type="password"
            autoComplete="new-password"
            value={confirmNewPassword}
            onChange={(e) => setConfirmNewPassword(e.target.value)}
            error={pwdErrors.confirmNewPassword}
            disabled={isChangingPwd}
          />
          <div className="flex justify-end">
            <Button type="submit" isLoading={isChangingPwd}>
              Đổi mật khẩu
            </Button>
          </div>
        </form>
      </section>

      <Toast message={toast} />
    </div>
  );
}
