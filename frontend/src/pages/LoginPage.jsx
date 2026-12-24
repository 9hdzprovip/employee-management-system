import { useEffect } from "react";
import { getCurrentUser, login } from "../api/auth.js";
import { Field, PasswordField } from "../components/Form.jsx";
import { OfficeScene } from "../components/OfficeScene.jsx";
import { useSubmit } from "../lib/useSubmit.js";

export function LoginPage({ notice, onLogin }) {
    const { onSubmit, error, pending } = useSubmit(async ({ username, password }) => {
        await login(username, password);
        onLogin(await getCurrentUser());
    });
    useEffect(() => {
        document.title = "Đăng nhập – Quản lý nhân viên";
    }, []);

    return (
        <main className="login">
            <div className="login-wall"><OfficeScene /></div>
            <form onSubmit={onSubmit}>
                <img src="/logo.svg" alt="" width="56" height="56" />
                <h1>Quản lý nhân viên</h1>
                {notice && !error && <p className="notice" role="status">{notice}</p>}
                <Field label="Tên đăng nhập"><input name="username" autoComplete="username" autoCapitalize="none" required autoFocus /></Field>
                <PasswordField label="Mật khẩu" name="password" autoComplete="current-password" />
                {error && <p className="form-error" role="alert">{error}</p>}
                <button className="button button-primary" disabled={pending}>{pending ? "Đang đăng nhập…" : "Đăng nhập"}</button>
                <small>Quên mật khẩu? Quản trị viên có thể đặt lại cho bạn.</small>
            </form>
        </main>
    );
}
