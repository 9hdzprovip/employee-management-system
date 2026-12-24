// src/pages/MyPage.js - hồ sơ, chấm công và lương của chính người đăng nhập
import { getMyAttendance, getMyProfile, getMySalary } from "../api/me.js";
import { avatar, dataTable, emptyState, loader, pageShell } from "../ui/components.js";
import { employeeCode, formatDate, formatMoney, formatMonth, formatNumber } from "../utils/format.js";
import { html } from "../utils/html.js";

export function MyPage() {
    const { el, content } = pageShell("Hồ sơ của tôi", "Thông tin cá nhân, ngày công và lương của bạn");

    const reload = loader(
        content,
        () => Promise.all([getMyProfile(), getMyAttendance(), getMySalary()]),
        ([me, attendance, salary]) => {
            const info = [
                ["Giới tính", me.gender ?? "—"],
                ["Ngày sinh", formatDate(me.birthDate)],
                ["Điện thoại", me.phone ?? "—"],
                ["Ngày vào làm", formatDate(me.hireDate)],
                ["Lương cơ bản", formatMoney(me.baseSalary)],
            ];
            content.innerHTML = html`
                <div class="card profile">
                    <div class="profile-head">${avatar(me.name)}<div><h2>${me.name}</h2><p>${me.position} · ${employeeCode(me.id)}</p></div></div>
                    <dl>${info.map(([label, value]) => html`<div><dt>${label}</dt><dd>${value}</dd></div>`)}</dl>
                </div>
                <div class="grid-2">
                    <div class="card">
                        <header class="card-header"><h2>Lương</h2></header>
                        ${salary.length
                            ? dataTable(
                                [
                                    { label: "Tháng", cell: (r) => formatMonth(r.month) },
                                    { label: "Tăng ca", num: true, cell: (r) => formatMoney(r.overtimeSalary) },
                                    { label: "Phạt", num: true, cell: (r) => formatMoney(r.absentPenalty) },
                                    { label: "Thực nhận", num: true, cell: (r) => html`<strong>${formatMoney(r.finalSalary)}</strong>` },
                                ],
                                salary,
                            )
                            : emptyState("wallet", "Chưa có bảng lương", "Lương hiện ở đây sau khi bộ phận nhân sự tính xong.")}
                    </div>
                    <div class="card">
                        <header class="card-header"><h2>Chấm công</h2></header>
                        ${attendance.length
                            ? dataTable(
                                [
                                    { label: "Tháng", cell: (r) => formatMonth(r.month) },
                                    { label: "Ngày làm", num: true, cell: (r) => formatNumber(r.workDays) },
                                    { label: "Có phép", num: true, cell: (r) => formatNumber(r.leaveDays) },
                                    { label: "Không phép", num: true, cell: (r) => formatNumber(r.absentDays) },
                                    { label: "Tăng ca (giờ)", num: true, cell: (r) => formatNumber(r.overtimeHours) },
                                ],
                                attendance,
                            )
                            : emptyState("calendar", "Chưa có chấm công", "Ngày công hiện ở đây sau khi được nhập.")}
                    </div>
                </div>
            `;
        },
    );

    reload();
    return el;
}
