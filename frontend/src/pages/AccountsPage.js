// src/pages/AccountsPage.js
import { createAccount, deleteAccount, getAccounts, resetPassword, updateAccount } from "../api/accounts.js";
import { getEmployees } from "../api/employees.js";
import { button, dataTable, field, loader, pageShell, personCell } from "../ui/components.js";
import { confirmAction, openForm } from "../ui/dialog.js";
import { icon } from "../ui/icons.js";
import { toast } from "../ui/toast.js";
import { employeeCode, ROLE_LABELS } from "../utils/format.js";
import { html } from "../utils/html.js";

const passwordField = (label) =>
    field(label, html`<input class="input" name="password" type="password" minlength="8" autocomplete="new-password" required />`, "Ít nhất 8 ký tự");

function accessFields(account, accounts, employees) {
    const linked = new Set(accounts.filter((a) => a.id !== account?.id).map((a) => a.employeeId));
    return html`
        ${field(
            "Quyền",
            html`<select class="input" name="role">
                ${Object.entries(ROLE_LABELS).reverse().map(([role, label]) => html`<option value="${role}" ${account?.role === role ? "selected" : ""}>${label}</option>`)}
            </select>`,
            "Nhân viên chỉ xem được dữ liệu của mình. Nhân sự quản lý hồ sơ, chấm công và lương. Quản trị viên có thêm quyền quản lý tài khoản.",
        )}
        ${field(
            "Gắn với nhân viên",
            html`<select class="input" name="employeeId">
                <option value="">Không gắn</option>
                ${employees.filter((e) => !linked.has(e.id)).map((e) => html`<option value="${e.id}" ${account?.employeeId === e.id ? "selected" : ""}>${employeeCode(e.id)} – ${e.name}</option>`)}
            </select>`,
            "Bắt buộc với quyền Nhân viên",
        )}
    `;
}

const toEmployeeId = (value) => (value ? Number(value) : null);

export function AccountsPage({ user }) {
    let accounts = [];
    let employees = [];

    const { el, content } = pageShell(
        "Tài khoản",
        "Ai được đăng nhập và được làm những gì",
        button("Thêm tài khoản", "plus", () =>
            openForm({
                title: "Thêm tài khoản",
                submitLabel: "Tạo tài khoản",
                body: html`
                    ${field("Tên đăng nhập", html`<input class="input" name="username" pattern="[A-Za-z0-9._\\-]{3,50}" title="3–50 ký tự: chữ không dấu, số, dấu chấm, gạch dưới hoặc gạch ngang" autocomplete="off" autocapitalize="none" required />`)}
                    ${passwordField("Mật khẩu ban đầu")}
                    ${accessFields(null, accounts, employees)}
                `,
                async onSubmit(data) {
                    await createAccount({ ...data, employeeId: toEmployeeId(data.employeeId) });
                    toast("Đã tạo tài khoản");
                    reload();
                },
            }),
        ),
    );

    const actions = {
        edit(account) {
            openForm({
                title: `Sửa tài khoản ${account.username}`,
                submitLabel: "Lưu thay đổi",
                body: html`
                    ${accessFields(account, accounts, employees)}
                    <label class="check"><input type="checkbox" name="enabled" ${account.enabled ? "checked" : ""} /> Cho phép đăng nhập</label>
                `,
                async onSubmit({ role, employeeId, enabled }) {
                    await updateAccount(account.id, { role, employeeId: toEmployeeId(employeeId), enabled: enabled === "on" });
                    toast("Đã lưu thay đổi");
                    reload();
                },
            });
        },
        password(account) {
            openForm({
                title: `Đặt lại mật khẩu cho ${account.username}`,
                submitLabel: "Đặt lại mật khẩu",
                body: html`${passwordField("Mật khẩu mới")}<p class="notice">Tài khoản sẽ bị đăng xuất khỏi mọi thiết bị.</p>`,
                async onSubmit({ password }) {
                    await resetPassword(account.id, password);
                    toast("Đã đặt lại mật khẩu");
                },
            });
        },
        delete(account) {
            confirmAction({
                title: "Xóa tài khoản",
                message: `Xóa tài khoản ${account.username}? Hồ sơ nhân viên vẫn được giữ lại.`,
                submitLabel: "Xóa tài khoản",
                async onConfirm() {
                    await deleteAccount(account.id);
                    toast("Đã xóa tài khoản");
                    reload();
                },
            });
        },
    };

    content.addEventListener("click", (event) => {
        const target = event.target.closest("[data-action]");
        if (target) actions[target.dataset.action](accounts.find((a) => a.id === Number(target.dataset.id)));
    });

    const reload = loader(
        content,
        () => Promise.all([getAccounts(), getEmployees()]),
        (data) => {
            [accounts, employees] = data;
            const action = (a, name, iconName, label, className = "") => html`
                <button type="button" class="icon-btn ${className}" data-action="${name}" data-id="${a.id}" title="${label}" aria-label="${label} ${a.username}">${icon(iconName)}</button>`;
            content.innerHTML = html`<div class="card">${dataTable(
                [
                    { label: "Tài khoản", cell: (a) => personCell(a.username, a.id === user.id ? "Tài khoản của bạn" : (a.employeeName ?? "Chưa gắn nhân viên")) },
                    { label: "Quyền", cell: (a) => html`<span class="badge ${a.role === "ADMIN" ? "badge-accent" : ""}">${ROLE_LABELS[a.role]}</span>` },
                    { label: "Trạng thái", cell: (a) => (a.enabled ? html`<span class="badge badge-good">Hoạt động</span>` : html`<span class="badge badge-warning">Đã khóa</span>`) },
                    {
                        label: "",
                        num: true,
                        cell: (a) => html`<div class="row-actions">
                            ${action(a, "edit", "edit", "Sửa")}
                            ${a.id !== user.id && html`${action(a, "password", "key", "Đặt lại mật khẩu")}${action(a, "delete", "trash", "Xóa", "icon-btn-danger")}`}
                        </div>`,
                    },
                ],
                accounts,
            )}</div>`;
        },
    );

    reload();
    return el;
}
