// src/pages/DashboardPage.js
import { getAttendanceByMonth } from "../api/attendance.js";
import { getEmployees } from "../api/employees.js";
import { getTopOvertime, getTotalSalary } from "../api/stats.js";
import { barChartCard } from "../ui/chartCard.js";
import { getSelectedMonth, loader, monthPicker, pageShell, statTile } from "../ui/components.js";
import { element, html } from "../utils/html.js";
import { formatMoney, formatMoneyShort, formatMonth, formatNumber, shiftMonth } from "../utils/format.js";

const TREND_MONTHS = 6;
const sum = (rows, key) => rows.reduce((total, r) => total + (r[key] ?? 0), 0);

function salaryNote([previous, current]) {
    if (!current.value) return "Chưa tính lương tháng này";
    if (!previous.value) return "";
    const change = ((current.value - previous.value) / previous.value) * 100;
    return `${change >= 0 ? "+" : "−"}${formatNumber(Math.abs(change), 1)}% so với tháng trước`;
}

export function DashboardPage() {
    const picker = monthPicker(() => reload());
    const { el, content } = pageShell("Tổng quan", "Tình hình nhân sự và quỹ lương theo tháng", picker);

    const reload = loader(
        content,
        async () => {
            const month = getSelectedMonth();
            const months = Array.from({ length: TREND_MONTHS }, (_, i) => shiftMonth(month, i - TREND_MONTHS + 1));
            const [employees, attendance, overtime, ...totals] = await Promise.all([
                getEmployees(),
                getAttendanceByMonth(month),
                getTopOvertime(month),
                ...months.map(getTotalSalary),
            ]);
            return { month, employees, attendance, overtime, trend: months.map((m, i) => ({ label: formatMonth(m), value: totals[i] })) };
        },
        ({ month, employees, attendance, overtime, trend }) => {
            const names = new Map(employees.map((e) => [e.id, e.name]));
            const byPosition = Object.entries(Object.groupBy(employees, (e) => e.position))
                .map(([label, list]) => ({ label, value: list.length }))
                .sort((a, b) => b.value - a.value);
            const noAttendance = attendance.length ? "" : "Chưa có dữ liệu chấm công";

            const charts = element(html`<div class="grid-2"></div>`);
            charts.append(
                barChartCard({
                    title: "Quỹ lương",
                    subtitle: `${TREND_MONTHS} tháng gần nhất, đơn vị ₫`,
                    labelName: "Tháng",
                    valueName: "Quỹ lương",
                    rows: trend,
                    format: formatMoney,
                    axisFormat: formatMoneyShort,
                    empty: "Quỹ lương hiện ở đây sau khi tính lương.",
                }),
                barChartCard({
                    title: "Tăng ca nhiều nhất",
                    subtitle: `5 nhân viên đứng đầu tháng ${formatMonth(month)}`,
                    labelName: "Nhân viên",
                    valueName: "Giờ tăng ca",
                    rows: overtime.filter((r) => r.overtimeHours > 0).map((r) => ({ label: names.get(r.employeeId) ?? "Không rõ", value: r.overtimeHours })),
                    format: (v) => `${formatNumber(v)} giờ`,
                    horizontal: true,
                    empty: "Không có giờ tăng ca trong tháng này.",
                }),
                barChartCard({
                    title: "Nhân sự theo chức vụ",
                    subtitle: "Số nhân viên hiện tại",
                    labelName: "Chức vụ",
                    valueName: "Số nhân viên",
                    rows: byPosition,
                    format: (v) => formatNumber(v, 0),
                    horizontal: true,
                    empty: "Thêm nhân viên để xem cơ cấu nhân sự.",
                }),
            );

            content.innerHTML = html`
                <div class="stats">
                    ${statTile("Nhân viên", formatNumber(employees.length), "users")}
                    ${statTile("Quỹ lương", `${formatMoneyShort(trend.at(-1).value)}${trend.at(-1).value ? " ₫" : ""}`, "wallet", salaryNote(trend.slice(-2)))}
                    ${statTile("Giờ tăng ca", formatNumber(sum(attendance, "overtimeHours")), "clock", noAttendance)}
                    ${statTile("Ngày nghỉ không phép", formatNumber(sum(attendance, "absentDays")), "absent", noAttendance)}
                </div>
            `;
            content.append(charts);
        },
    );

    reload();
    return el;
}
