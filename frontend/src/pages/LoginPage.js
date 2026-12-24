// src/pages/LoginPage.js
import { getCurrentUser, login } from "../api/auth.js";
import { field } from "../ui/components.js";
import { element, html } from "../utils/html.js";

export function LoginPage({ message = "", onLogin }) {
    const root = element(html`
        <main class="login">
            <form class="card login-card">
                <img src="/logo.png" alt="" class="login-logo" />
                <h1>Đăng nhập</h1>
                <p>Hệ thống quản lý nhân viên</p>
                ${message && html`<p class="notice">${message}</p>`}
                ${field("Tên đăng nhập", html`<input class="input" name="username" autocomplete="username" autocapitalize="none" required autofocus />`)}
                ${field("Mật khẩu", html`<input class="input" name="password" type="password" autocomplete="current-password" required />`)}
                <p class="form-error" role="alert" hidden></p>
                <button class="btn btn-primary btn-block">Đăng nhập</button>
                <small>Quên mật khẩu? Liên hệ quản trị viên để được đặt lại.</small>
            </form>
        </main>
    `);
    const form = root.querySelector("form");
    const error = root.querySelector(".form-error");
    const submit = root.querySelector("button");

    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        error.hidden = true;
        submit.disabled = true;
        try {
            await login(form.username.value, form.password.value);
            onLogin(await getCurrentUser());
        } catch (err) {
            error.textContent = err.message;
            error.hidden = false;
            form.password.select();
        } finally {
            submit.disabled = false;
        }
    });
    return root;
}
