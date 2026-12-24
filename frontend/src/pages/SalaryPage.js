// src/pages/SalaryPage.js
import { getEmployees } from "../api/employees.js";
import { calculateSalary, getSalaryByMonth } from "../api/salary.js";
import { button, dataTable, emptyState, employeeCells, getSelectedMonth, loader, monthPicker, pageShell, statTile } from "../ui/components.js";
import { confirmAction } from "../ui/dialog.js";
import { toast, toastError } from "../ui/toast.js";
import { formatMoney, formatMoneyShort, formatMonth, formatNumber } from "../utils/format.js";
import { html } from "../utils/html.js";

const sum = (rows, key) => rows.reduce((total, r) => total + (r[key] ?? 0), 0);

export function SalaryPage() {
    let hasSalary = false;
    const picker = monthPicker(() => reload());

    async function calculate(month) {
        await calculateSalary(month);
        toast(`Đã tính lương tháng ${formatMonth(month)}`);
        reload();
    }

    const { el, content } = pageShell(
        "Bảng lương",
        "Tính từ chấm công và lương cơ bản hiện tại",
        picker,
        button("Tính lương", "calculator", () => {
            const month = getSelectedMonth();
            if (!hasSalary) return calculate(month).catch(toastError);
            confirmAction({
                title: "Tính lại lương",
                message: `Bảng lương tháng ${formatMonth(month)} sẽ được thay bằng kết quả tính từ chấm công và lương cơ bản hiện tại.`,
                submitLabel: "Tính lại",
                danger: false,
                onConfirm: () => calculate(month),
            });
        }),
    );

    const reload = loader(
        content,
        async () => {
            const month = getSelectedMonth();
            return { month, rows: await getSalaryByMonth(month), employees: await getEmployees() };
        },
        ({ month, rows, employees }) => {
            hasSalary = rows.length > 0;
            if (!hasSalary) {
                content.innerHTML = html`<div class="card">${emptyState("wallet", `Chưa có bảng lương tháng ${formatMonth(month)}`, "Nhập chấm công của tháng, sau đó bấm “Tính lương”.")}</div>`;
                return;
            }
            const person = employeeCells(employees);
            content.innerHTML = html`
                <div class="stats">
                    ${statTile("Quỹ lương", `${formatMoneyShort(sum(rows, "finalSalary"))} ₫`, "wallet")}
                    ${statTile("Tiền tăng ca", `${formatMoneyShort(sum(rows, "overtimeSalary"))} ₫`, "clock")}
                    ${statTile("Tiền phạt", `${formatMoneyShort(sum(rows, "absentPenalty"))} ₫`, "absent")}
                    ${statTile("Nhân viên", formatNumber(rows.length), "users")}
                </div>
                <div class="card">
                    ${dataTable(
                        [
                            { label: "Nhân viên", cell: (r) => person(r.employeeId) },
                            { label: "Lương cơ bản", num: true, cell: (r) => formatMoney(r.baseSalary) },
                            { label: "Tăng ca", num: true, cell: (r) => formatMoney(r.overtimeSalary) },
                            { label: "Phạt", num: true, cell: (r) => formatMoney(r.absentPenalty) },
                            { label: "Thực nhận", num: true, cell: (r) => html`<strong>${formatMoney(r.finalSalary)}</strong>` },
                        ],
                        rows.toSorted((a, b) => a.employeeId - b.employeeId),
                        html`<tfoot><tr><td>Tổng cộng</td><td></td>
                            <td class="num">${formatMoney(sum(rows, "overtimeSalary"))}</td>
                            <td class="num">${formatMoney(sum(rows, "absentPenalty"))}</td>
                            <td class="num">${formatMoney(sum(rows, "finalSalary"))}</td></tr></tfoot>`,
                    )}
                    <p class="table-note">Thực nhận = lương cơ bản ÷ 26 × (ngày làm + nghỉ có phép) + tăng ca − phạt + 500.000 ₫ phụ cấp đi lại.</p>
                </div>
            `;
        },
    );

    reload();
    return el;
}
