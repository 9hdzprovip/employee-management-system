// src/ui/components.js
import { element, html } from "../utils/html.js";
import { currentMonth, employeeCode, initials, shiftMonth } from "../utils/format.js";
import { icon } from "./icons.js";

export const avatar = (name) => html`<span class="avatar" aria-hidden="true">${initials(name)}</span>`;

export const personCell = (name, sub) => html`
    <div class="person">
        ${avatar(name)}
        <div><div class="person-name">${name}</div><div class="person-sub">${sub}</div></div>
    </div>
`;

// Bản ghi chấm công và lương chỉ có employeeId, nên cần tra tên từ danh sách nhân viên
export function employeeCells(employees) {
    const names = new Map(employees.map((e) => [e.id, e.name]));
    return (id) => personCell(names.get(id) ?? "Không rõ", employeeCode(id));
}

export const statTile = (label, value, iconName, note = "") => html`
    <div class="card stat">
        <div class="stat-label">${icon(iconName)}${label}</div>
        <div class="stat-value">${value}</div>
        ${note && html`<div class="stat-note">${note}</div>`}
    </div>
`;

export const emptyState = (iconName, title, message) => html`
    <div class="empty">${icon(iconName)}<h3>${title}</h3><p>${message}</p></div>
`;

export const field = (label, control, hint = "") => html`
    <label class="field"><span>${label}</span>${control}${hint && html`<small>${hint}</small>`}</label>
`;

/** columns: [{ label, num, cell: (row) => nội dung }] */
export const dataTable = (columns, rows, footer = "") => html`
    <div class="table-wrap">
        <table class="table">
            <thead><tr>${columns.map((c) => html`<th class="${c.num ? "num" : ""}">${c.label}</th>`)}</tr></thead>
            <tbody>
                ${rows.map((row) => html`
                    <tr>${columns.map((c) => html`<td class="${c.num ? "num" : ""}">${c.cell(row)}</td>`)}</tr>
                `)}
            </tbody>
            ${footer}
        </table>
    </div>
`;

const MONTH_KEY = "selected_month";
const isMonth = (value) => /^\d{4}-(0[1-9]|1[0-2])$/.test(value);

// Tháng đang chọn dùng chung cho mọi trang trong phiên làm việc
export const getSelectedMonth = () => sessionStorage.getItem(MONTH_KEY) || currentMonth();
export const setSelectedMonth = (month) => sessionStorage.setItem(MONTH_KEY, month);

export function monthPicker(onChange) {
    const el = element(html`
        <div class="month-picker">
            <button type="button" class="icon-btn" aria-label="Tháng trước">${icon("left")}</button>
            <input type="month" aria-label="Tháng" value="${getSelectedMonth()}" />
            <button type="button" class="icon-btn" aria-label="Tháng sau">${icon("right")}</button>
        </div>
    `);
    const input = el.querySelector("input");
    const [prev, next] = el.querySelectorAll("button");
    const set = (month) => {
        input.value = month;
        setSelectedMonth(month);
        onChange(month);
    };
    input.addEventListener("change", () => set(isMonth(input.value) ? input.value : getSelectedMonth()));
    prev.addEventListener("click", () => set(shiftMonth(getSelectedMonth(), -1)));
    next.addEventListener("click", () => set(shiftMonth(getSelectedMonth(), 1)));
    el.setMonth = set;
    return el;
}

/** Khung trang: tiêu đề, mô tả, vùng nút bấm và nội dung */
export function pageShell(title, description, ...actions) {
    const el = element(html`
        <section class="page">
            <header class="page-header">
                <div><h1>${title}</h1><p>${description}</p></div>
                <div class="page-actions"></div>
            </header>
            <div class="page-content"></div>
        </section>
    `);
    el.querySelector(".page-actions").append(...actions);
    return { el, content: el.querySelector(".page-content") };
}

export function button(label, iconName, onClick, className = "btn-primary") {
    const el = element(html`<button type="button" class="btn ${className}">${icon(iconName)}${label}</button>`);
    el.addEventListener("click", onClick);
    return el;
}

/**
 * Chạy load() rồi render(kết quả) vào content. Giữ nội dung cũ (làm mờ) khi tải lại,
 * và bỏ qua kết quả nếu đã có lần tải mới hơn.
 */
export function loader(content, load, render) {
    let latest = 0;
    return async function reload() {
        const run = ++latest;
        content.classList.add("is-loading");
        try {
            const data = await load();
            if (run === latest) render(data);
        } catch (e) {
            if (run === latest) content.innerHTML = html`<div class="card">${emptyState("alert", "Không tải được dữ liệu", e.message)}</div>`;
        } finally {
            if (run === latest) content.classList.remove("is-loading");
        }
    };
}
