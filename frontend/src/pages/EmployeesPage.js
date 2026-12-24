// src/pages/EmployeesPage.js
import { createEmployee, deleteEmployee, getEmployees, updateEmployee } from "../api/employees.js";
import { button, dataTable, emptyState, field, loader, pageShell, personCell } from "../ui/components.js";
import { confirmAction, openForm } from "../ui/dialog.js";
import { icon } from "../ui/icons.js";
import { toast } from "../ui/toast.js";
import { employeeCode, formatDate, formatMoney, searchable } from "../utils/format.js";
import { element, html } from "../utils/html.js";

const POSITIONS = ["Nhân viên", "Trưởng nhóm", "Quản lý", "Phó giám đốc", "Giám đốc"];
const PAGE_SIZE = 10;

function openEmployeeForm(employee, onSaved) {
    // Giữ lại chức vụ cũ nếu nó không nằm trong danh sách
    const positions = employee && !POSITIONS.includes(employee.position) ? [employee.position, ...POSITIONS] : POSITIONS;
    const today = new Date().toLocaleDateString("sv-SE");
    const option = (value, selected) => html`<option value="${value}" ${selected ? "selected" : ""}>${value}</option>`;

    openForm({
        title: employee ? `Sửa ${employee.name}` : "Thêm nhân viên",
        submitLabel: employee ? "Lưu thay đổi" : "Thêm nhân viên",
        body: html`
            <div class="form-grid">
                <div class="span-2">${field("Họ tên", html`<input class="input" name="name" maxlength="100" required value="${employee?.name}" />`)}</div>
                ${field("Giới tính", html`<select class="input" name="gender" required>
                    <option value="">Chọn giới tính</option>${["Nam", "Nữ"].map((g) => option(g, employee?.gender === g))}
                </select>`)}
                ${field("Ngày sinh", html`<input class="input" name="birthDate" type="date" max="${today}" required value="${employee?.birthDate}" />`)}
                ${field("Số điện thoại", html`<input class="input" name="phone" type="tel" pattern="[0-9]{9,12}" title="9–12 chữ số" required value="${employee?.phone}" />`)}
                ${field("Chức vụ", html`<select class="input" name="position" required>
                    <option value="">Chọn chức vụ</option>${positions.map((p) => option(p, employee?.position === p))}
                </select>`)}
                ${field("Lương cơ bản (₫/tháng)", html`<input class="input" name="baseSalary" type="number" min="1" step="any" required value="${employee?.baseSalary}" />`)}
                ${field("Ngày vào làm", html`<input class="input" name="hireDate" type="date" required value="${employee?.hireDate}" />`)}
            </div>
        `,
        async onSubmit(data) {
            const dto = { ...data, name: data.name.trim(), baseSalary: Number(data.baseSalary) };
            if (employee) {
                if (Object.keys(dto).every((key) => dto[key] === employee[key])) return;
                await updateEmployee(employee.id, dto);
            } else {
                await createEmployee(dto);
            }
            toast(employee ? "Đã lưu thay đổi" : "Đã thêm nhân viên");
            onSaved();
        },
    });
}

export function EmployeesPage() {
    const { el, content } = pageShell(
        "Nhân viên",
        "Hồ sơ, chức vụ và lương cơ bản",
        button("Thêm nhân viên", "plus", () => openEmployeeForm(null, () => reload())),
    );
    let employees = [];
    let page = 1;

    const toolbar = element(html`
        <div class="toolbar">
            <label class="search">${icon("search")}<input class="input" type="search" placeholder="Tìm theo tên, mã hoặc số điện thoại" aria-label="Tìm nhân viên" /></label>
            <select class="input" aria-label="Lọc theo chức vụ"></select>
            <span class="toolbar-count"></span>
        </div>
    `);
    const list = element(html`<div></div>`);
    const card = element(html`<div class="card"></div>`);
    card.append(toolbar, list);
    const search = toolbar.querySelector("input");
    const position = toolbar.querySelector("select");

    function renderList() {
        const query = searchable(search.value.trim());
        const found = employees.filter(
            (e) =>
                (!position.value || e.position === position.value) &&
                [e.name, employeeCode(e.id), e.phone].some((text) => searchable(text).includes(query)),
        );
        const pages = Math.max(1, Math.ceil(found.length / PAGE_SIZE));
        page = Math.min(page, pages);
        toolbar.querySelector(".toolbar-count").textContent = `${found.length} nhân viên`;

        if (!found.length) {
            list.innerHTML = employees.length
                ? emptyState("search", "Không tìm thấy nhân viên", "Thử từ khóa khác hoặc bỏ bộ lọc chức vụ.")
                : emptyState("users", "Chưa có nhân viên", "Bấm “Thêm nhân viên” để tạo hồ sơ đầu tiên.");
            return;
        }
        list.innerHTML = html`
            ${dataTable(
                [
                    { label: "Nhân viên", cell: (e) => personCell(e.name, employeeCode(e.id)) },
                    { label: "Chức vụ", cell: (e) => html`<span class="badge">${e.position}</span>` },
                    { label: "Giới tính", cell: (e) => e.gender ?? "—" },
                    { label: "Ngày sinh", cell: (e) => formatDate(e.birthDate) },
                    { label: "Điện thoại", cell: (e) => e.phone ?? "—" },
                    { label: "Ngày vào làm", cell: (e) => formatDate(e.hireDate) },
                    { label: "Lương cơ bản", num: true, cell: (e) => formatMoney(e.baseSalary) },
                    {
                        label: "",
                        num: true,
                        cell: (e) => html`<div class="row-actions">
                            <button type="button" class="icon-btn" data-edit="${e.id}" title="Sửa" aria-label="Sửa ${e.name}">${icon("edit")}</button>
                            <button type="button" class="icon-btn icon-btn-danger" data-delete="${e.id}" title="Xóa" aria-label="Xóa ${e.name}">${icon("trash")}</button>
                        </div>`,
                    },
                ],
                found.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE),
            )}
            ${pages > 1 && html`
                <nav class="pagination" aria-label="Phân trang">
                    <button type="button" class="icon-btn" data-page="${page - 1}" ${page === 1 ? "disabled" : ""} aria-label="Trang trước">${icon("left")}</button>
                    <span>Trang ${page} / ${pages}</span>
                    <button type="button" class="icon-btn" data-page="${page + 1}" ${page === pages ? "disabled" : ""} aria-label="Trang sau">${icon("right")}</button>
                </nav>`}
        `;
    }

    list.addEventListener("click", (event) => {
        const target = event.target.closest("button");
        if (!target) return;
        const byId = (id) => employees.find((e) => e.id === Number(id));
        if (target.dataset.page) {
            page = Number(target.dataset.page);
            renderList();
        } else if (target.dataset.edit) {
            openEmployeeForm(byId(target.dataset.edit), reload);
        } else if (target.dataset.delete) {
            const employee = byId(target.dataset.delete);
            confirmAction({
                title: "Xóa nhân viên",
                message: `Xóa ${employee.name} cùng toàn bộ dữ liệu chấm công, lương và tài khoản nhân viên? Không thể hoàn tác.`,
                submitLabel: "Xóa nhân viên",
                async onConfirm() {
                    await deleteEmployee(employee.id);
                    toast("Đã xóa nhân viên");
                    reload();
                },
            });
        }
    });
    const filter = () => {
        page = 1;
        renderList();
    };
    search.addEventListener("input", filter);
    position.addEventListener("change", filter);

    const reload = loader(content, getEmployees, (data) => {
        employees = data;
        const selected = position.value;
        const used = [...new Set([...POSITIONS, ...employees.map((e) => e.position)])];
        position.innerHTML = html`<option value="">Tất cả chức vụ</option>${used.map((p) => html`<option>${p}</option>`)}`;
        position.value = selected;
        content.replaceChildren(card);
        renderList();
    });

    reload();
    return el;
}
