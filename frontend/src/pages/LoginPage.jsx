import { useEffect } from "react";
import { getCurrentUser, login } from "../api/auth.js";
import { Field } from "../components/Form.jsx";
import { useSubmit } from "../lib/useSubmit.js";

const WEEKDAYS = ["Chủ nhật", "Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy"];

/** Tờ lịch bloc của ngày hôm nay; Chủ nhật in đỏ như lịch giấy */
function TodayLeaf() {
    const now = new Date();
    return (
        <div className={now.getDay() === 0 ? "bloc is-sunday" : "bloc"}>
            <span className="bloc-month">Tháng {now.getMonth() + 1} năm {now.getFullYear()}</span>
            <span className="bloc-day">{now.getDate()}</span>
            <span className="bloc-weekday">{WEEKDAYS[now.getDay()]}</span>
        </div>
    );
}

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
            <div className="login-wall"><TodayLeaf /></div>
            <form onSubmit={onSubmit}>
                <h1>Quản lý nhân viên</h1>
                <p>Đăng nhập để xem chấm công và bảng lương.</p>
                {notice && !error && <p className="notice" role="status">{notice}</p>}
                <Field label="Tên đăng nhập"><input name="username" autoComplete="username" autoCapitalize="none" required autoFocus /></Field>
                <Field label="Mật khẩu"><input name="password" type="password" autoComplete="current-password" required /></Field>
                {error && <p className="form-error" role="alert">{error}</p>}
                <button className="button button-primary" disabled={pending}>{pending ? "Đang đăng nhập…" : "Đăng nhập"}</button>
                <small>Quên mật khẩu? Quản trị viên có thể đặt lại cho bạn.</small>
            </form>
        </main>
    );
}
