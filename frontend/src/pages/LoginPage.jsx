import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, Route, Routes, useSearchParams } from "react-router";
import { getCurrentUser, isMailEnabled, login, requestPasswordReset, resetPassword } from "../api/auth.js";
import { Field, PasswordField } from "../components/Form.jsx";
import { OfficeScene } from "../components/OfficeScene.jsx";
import { APP_NAME, APP_TAGLINE, usePageTitle } from "../lib/app.js";
import { useSubmit } from "../lib/useSubmit.js";

export const RESET_PATH = "/dat-lai-mat-khau";
const FORGOT_PATH = "/quen-mat-khau";

/** Các trang dùng khi chưa đăng nhập. Tranh nằm ngoài Routes để không chạy lại khi chuyển trang. */
export function LoginPage({ notice, onLogin, onReset }) {
    return (
        <main className="login">
            <div className="login-wall"><OfficeScene /></div>
            <Routes>
                <Route path={FORGOT_PATH} element={<ForgotForm />} />
                <Route path={RESET_PATH} element={<ResetForm onReset={onReset} />} />
                <Route path="*" element={<LoginForm notice={notice} onLogin={onLogin} />} />
            </Routes>
        </main>
    );
}

const Logo = () => <img src="/logo.svg" alt="" width="56" height="56" />;

function LoginForm({ notice, onLogin }) {
    const { data: mailEnabled } = useQuery({ queryKey: ["mail-enabled"], queryFn: isMailEnabled });
    const { onSubmit, error, pending } = useSubmit(async ({ username, password }) => {
        await login(username, password);
        onLogin(await getCurrentUser());
    });
    usePageTitle("Đăng nhập");

    return (
        <form onSubmit={onSubmit}>
            <Logo />
            <div>
                <h1>{APP_NAME}</h1>
                <p className="muted">{APP_TAGLINE}</p>
            </div>
            {notice && !error && <p className="notice" role="status">{notice}</p>}
            <Field label="Tên đăng nhập"><input name="username" autoComplete="username" autoCapitalize="none" required autoFocus /></Field>
            <PasswordField label="Mật khẩu" name="password" autoComplete="current-password" />
            {error && <p className="form-error" role="alert">{error}</p>}
            <button className="button button-primary" disabled={pending}>{pending ? "Đang đăng nhập…" : "Đăng nhập"}</button>
            {mailEnabled ? <Link to={FORGOT_PATH}>Quên mật khẩu?</Link> : <small>Quên mật khẩu? Quản trị viên có thể đặt lại cho bạn.</small>}
        </form>
    );
}

function ForgotForm() {
    const [sent, setSent] = useState(false);
    const { onSubmit, error, pending } = useSubmit(async ({ username }) => {
        await requestPasswordReset(username);
        setSent(true);
    });
    usePageTitle("Quên mật khẩu");

    return (
        <form onSubmit={onSubmit}>
            <Logo />
            <h1>Quên mật khẩu</h1>
            {sent ? (
                <>
                    <p className="notice" role="status">Nếu tài khoản này có email, link đặt lại mật khẩu sẽ tới trong vài phút. Link dùng được trong 30 phút.</p>
                    <p>Không thấy thư? Xem thử hộp thư rác. Tài khoản chưa có email thì nhờ quản trị viên đặt lại mật khẩu.</p>
                </>
            ) : (
                <>
                    <Field label="Tên đăng nhập" hint="Link đặt lại mật khẩu sẽ được gửi tới email của tài khoản"><input name="username" autoComplete="username" autoCapitalize="none" maxLength={50} required autoFocus /></Field>
                    {error && <p className="form-error" role="alert">{error}</p>}
                    <button className="button button-primary" disabled={pending}>{pending ? "Đang gửi…" : "Gửi link"}</button>
                </>
            )}
            <Link to="/">Về trang đăng nhập</Link>
        </form>
    );
}

function ResetForm({ onReset }) {
    const token = useSearchParams()[0].get("token");
    const { onSubmit, error, pending } = useSubmit(async ({ next, repeat }) => {
        if (next !== repeat) throw new Error("Hai lần nhập mật khẩu mới không giống nhau");
        await resetPassword(token, next);
        await onReset();
    });
    usePageTitle("Đặt lại mật khẩu");

    return (
        <form onSubmit={onSubmit}>
            <Logo />
            <h1>Đặt lại mật khẩu</h1>
            {token ? (
                <>
                    <PasswordField label="Mật khẩu mới" hint="Ít nhất 8 ký tự" name="next" autoComplete="new-password" minLength={8} autoFocus />
                    <PasswordField label="Nhập lại mật khẩu mới" name="repeat" autoComplete="new-password" minLength={8} />
                    {error && <p className="form-error" role="alert">{error}</p>}
                    <button className="button button-primary" disabled={pending}>{pending ? "Đang lưu…" : "Đặt lại mật khẩu"}</button>
                </>
            ) : <p className="form-error" role="alert">Link bị thiếu một phần. Hãy mở lại từ email, hoặc chép nguyên cả link.</p>}
            {(error || !token) && <Link to={FORGOT_PATH}>Yêu cầu link mới</Link>}
            <Link to="/">Về trang đăng nhập</Link>
        </form>
    );
}
