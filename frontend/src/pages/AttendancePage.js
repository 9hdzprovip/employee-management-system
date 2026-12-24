// src/pages/AttendancePage.js
import { getAttendanceByMonth, uploadAttendanceExcel } from "../api/attendance.js";
import { getEmployees } from "../api/employees.js";
import { button, dataTable, emptyState, employeeCells, field, getSelectedMonth, loader, monthPicker, pageShell, statTile } from "../ui/components.js";
import { openForm } from "../ui/dialog.js";
import { icon } from "../ui/icons.js";
import { toast } from "../ui/toast.js";
import { formatMonth, formatNumber } from "../utils/format.js";
import { html } from "../utils/html.js";

const sum = (rows, key) => rows.reduce((total, r) => total + (r[key] ?? 0), 0);

function openUploadForm(onUploaded) {
    const dialog = openForm({
        title: "Nhập chấm công từ Excel",
        submitLabel: "Tải lên",
        body: html`
            ${field("Tháng", html`<input class="input" name="month" type="month" required pattern="[0-9]{4}-[0-9]{2}" value="${getSelectedMonth()}" />`)}
            <label class="dropzone">
                ${icon("file")}
                <strong>Chọn file hoặc kéo thả vào đây</strong>
                <span>Định dạng .xlsx hoặc .xls</span>
                <input type="file" name="file" accept=".xlsx,.xls" required />
            </label>
            <details class="help">
                <summary>File cần có những cột nào?</summary>
                <p>Dòng đầu là tiêu đề, sau đó mỗi dòng là một ngày công với 4 cột theo thứ tự:</p>
                <ol>
                    <li>Mã nhân viên, chỉ ghi số (NV001 ghi là 1)</li>
                    <li>Ngày, dạng ngày của Excel hoặc 2026-12-31</li>
                    <li>Trạng thái: WORK (đi làm), LEAVE (nghỉ có phép), ABSENT (nghỉ không phép)</li>
                    <li>Số giờ tăng ca</li>
                </ol>
            </details>
            <p class="notice">Dữ liệu chấm công đã có của tháng này sẽ được thay thế.</p>
        `,
        async onSubmit({ month, file }) {
            await uploadAttendanceExcel(file, month);
            toast(`Đã nhập chấm công tháng ${formatMonth(month)}. Hãy tính lại lương của tháng này.`);
            onUploaded(month);
        },
    });

    const zone = dialog.querySelector(".dropzone");
    const input = zone.querySelector("input");
    input.addEventListener("change", () => {
        zone.querySelector("strong").textContent = input.files[0]?.name ?? "Chọn file hoặc kéo thả vào đây";
    });
    ["dragover", "dragleave", "drop"].forEach((type) =>
        zone.addEventListener(type, (e) => {
            e.preventDefault();
            zone.classList.toggle("is-over", type === "dragover");
            if (type === "drop" && e.dataTransfer.files.length) {
                input.files = e.dataTransfer.files;
                input.dispatchEvent(new Event("change"));
            }
        }),
    );
}

export function AttendancePage() {
    const picker = monthPicker(() => reload());
    const { el, content } = pageShell(
        "Chấm công",
        "Tổng hợp ngày công và giờ tăng ca theo tháng",
        picker,
        button("Nhập từ Excel", "upload", () => openUploadForm(picker.setMonth)),
    );

    const reload = loader(
        content,
        async () => {
            const month = getSelectedMonth();
            return { month, rows: await getAttendanceByMonth(month), employees: await getEmployees() };
        },
        ({ month, rows, employees }) => {
            if (!rows.length) {
                content.innerHTML = html`<div class="card">${emptyState("calendar", `Chưa có chấm công tháng ${formatMonth(month)}`, "Bấm “Nhập từ Excel” để tải dữ liệu lên.")}</div>`;
                return;
            }
            const person = employeeCells(employees);
            content.innerHTML = html`
                <div class="stats">
                    ${statTile("Ngày làm việc", formatNumber(sum(rows, "workDays")), "calendar")}
                    ${statTile("Nghỉ có phép", formatNumber(sum(rows, "leaveDays")), "user")}
                    ${statTile("Nghỉ không phép", formatNumber(sum(rows, "absentDays")), "absent")}
                    ${statTile("Giờ tăng ca", formatNumber(sum(rows, "overtimeHours")), "clock")}
                </div>
                <div class="card">
                    ${dataTable(
                        [
                            { label: "Nhân viên", cell: (r) => person(r.employeeId) },
                            { label: "Ngày làm", num: true, cell: (r) => formatNumber(r.workDays) },
                            { label: "Nghỉ có phép", num: true, cell: (r) => formatNumber(r.leaveDays) },
                            { label: "Nghỉ không phép", num: true, cell: (r) => (r.absentDays ? html`<span class="badge badge-warning">${r.absentDays}</span>` : "0") },
                            { label: "Giờ tăng ca", num: true, cell: (r) => formatNumber(r.overtimeHours) },
                        ],
                        rows.toSorted((a, b) => a.employeeId - b.employeeId),
                    )}
                </div>
            `;
        },
    );

    reload();
    return el;
}
