// src/main.js
import "@fontsource-variable/inter";
import "./style.css";
import { changePassword, getCurrentUser, logout } from "./api/auth.js";
import { AccountsPage } from "./pages/AccountsPage.js";
import { AttendancePage } from "./pages/AttendancePage.js";
import { DashboardPage } from "./pages/DashboardPage.js";
import { EmployeesPage } from "./pages/EmployeesPage.js";
import { LoginPage } from "./pages/LoginPage.js";
import { MyPage } from "./pages/MyPage.js";
import { SalaryPage } from "./pages/SalaryPage.js";
import { avatar, emptyState, field } from "./ui/components.js";
import { openForm } from "./ui/dialog.js";
import { icon } from "./ui/icons.js";
import { toastError } from "./ui/toast.js";
import { ROLE_LABELS } from "./utils/format.js";
import { element, html } from "./utils/html.js";

const isManager = (user) => user.role === "ADMIN" || user.role === "HR";

// Thêm trang mới: thêm một dòng ở đây. Quyền thật sự do backend kiểm tra (SecurityConfig).
const PAGES = [
    { id: "dashboard", label: "Tổng quan", icon: "dashboard", render: DashboardPage, allowed: isManager },
    { id: "employees", label: "Nhân viên", icon: "users", render: EmployeesPage, allowed: isManager },
    { id: "attendance", label: "Chấm công", icon: "calendar", render: AttendancePage, allowed: isManager },
    { id: "salary", label: "Bảng lương", icon: "wallet", render: SalaryPage, allowed: isManager },
    { id: "accounts", label: "Tài khoản", icon: "shield", render: AccountsPage, allowed: (user) => user.role === "ADMIN" },
    { id: "me", label: "Hồ sơ của tôi", icon: "user", render: MyPage, allowed: (user) => user.employeeId != null },
];

const app = document.querySelector("#app");
let user = null;
let pages = [];

function showLogin(message) {
    user = null;
    sessionStorage.clear();
    document.querySelectorAll("dialog").forEach((d) => d.close());
    app.replaceChildren(LoginPage({ message, onLogin: showApp }));
}

function openPasswordForm() {
    const input = (name, autocomplete) =>
        html`<input class="input" name="${name}" type="password" autocomplete="${autocomplete}" required minlength="${name === "current" ? 1 : 8}" />`;
    openForm({
        title: "Đổi mật khẩu",
        submitLabel: "Đổi mật khẩu",
        body: html`
            ${field("Mật khẩu hiện tại", input("current", "current-password"))}
            ${field("Mật khẩu mới", input("next", "new-password"), "Ít nhất 8 ký tự")}
            ${field("Nhập lại mật khẩu mới", input("repeat", "new-password"))}
        `,
        async onSubmit({ current, next, repeat }) {
            if (next !== repeat) throw new Error("Hai lần nhập mật khẩu mới không giống nhau");
            await changePassword(current, next);
            showLogin("Đã đổi mật khẩu. Vui lòng đăng nhập lại.");
        },
    });
}

function showApp(currentUser) {
    user = currentUser;
    pages = PAGES.filter((p) => p.allowed(user));
    const name = user.employeeName ?? user.username;

    const layout = element(html`
        <div class="layout">
            <header class="topbar">
                <button type="button" class="icon-btn" data-menu aria-label="Mở menu" aria-expanded="false">${icon("menu")}</button>
                <strong>Quản lý nhân viên</strong>
            </header>
            <aside class="sidebar">
                <div class="brand"><img src="/logo.png" alt="" /><span>Quản lý nhân viên</span></div>
                <nav aria-label="Menu chính">
                    ${pages.map((p) => html`<a class="nav-link" href="#${p.id}">${icon(p.icon)}${p.label}</a>`)}
                </nav>
                <div class="sidebar-user">
                    <div class="person">${avatar(name)}<div><div class="person-name">${name}</div><div class="person-sub">${ROLE_LABELS[user.role]}</div></div></div>
                    <button type="button" class="nav-link" data-password>${icon("key")}Đổi mật khẩu</button>
                    <button type="button" class="nav-link" data-logout>${icon("logout")}Đăng xuất</button>
                </div>
            </aside>
            <div class="backdrop" data-menu></div>
            <main class="main"></main>
        </div>
    `);
    layout.querySelectorAll("[data-menu]").forEach((b) => b.addEventListener("click", () => toggleMenu()));
    layout.querySelector("[data-password]").addEventListener("click", openPasswordForm);
    layout.querySelector("[data-logout]").addEventListener("click", async () => {
        try {
            await logout();
            showLogin("Bạn đã đăng xuất.");
        } catch (e) {
            toastError(e);
        }
    });
    app.replaceChildren(layout);
    renderPage();
}

function toggleMenu(open) {
    const isOpen = app.querySelector(".layout").classList.toggle("menu-open", open);
    app.querySelector(".topbar [data-menu]").setAttribute("aria-expanded", isOpen);
}

function renderPage() {
    if (!user) return;
    const main = app.querySelector(".main");
    const page = pages.find((p) => p.id === location.hash.slice(1)) ?? pages[0];
    toggleMenu(false);
    if (!page) {
        main.innerHTML = html`<div class="card">${emptyState("user", "Tài khoản chưa gắn với nhân viên", "Liên hệ quản trị viên để được cập nhật.")}</div>`;
        return;
    }
    app.querySelectorAll("a.nav-link").forEach((link) => {
        if (link.hash === `#${page.id}`) link.setAttribute("aria-current", "page");
        else link.removeAttribute("aria-current");
    });
    document.title = `${page.label} – Quản lý nhân viên`;
    main.replaceChildren(page.render({ user }));
    window.scrollTo(0, 0);
}

window.addEventListener("hashchange", renderPage);
window.addEventListener("session-expired", () => {
    if (user) showLogin("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
});

// Phiên bản cũ lưu dữ liệu lương và chấm công trong localStorage; xóa để người dùng sau không đọc được
Object.keys(localStorage)
    .filter((key) => /^(att|salary|stats)_/.test(key))
    .forEach((key) => localStorage.removeItem(key));

try {
    const currentUser = await getCurrentUser();
    if (currentUser) showApp(currentUser);
    else showLogin();
} catch (e) {
    app.innerHTML = html`<main class="login"><div class="card">${emptyState("alert", "Không kết nối được máy chủ", "Kiểm tra backend đang chạy rồi tải lại trang.")}</div></main>`;
}
