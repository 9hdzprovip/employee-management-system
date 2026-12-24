import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { downloadMyPayslip, getMyAttendance, getMyAttendanceDays, getMyProfile, getMySalary } from "../api/me.js";
import { DayCalendar } from "../components/DayCalendar.jsx";
import { DownloadButton } from "../components/DownloadButton.jsx";
import { ViewPanel } from "../components/Form.jsx";
import { MyPersonalInfo } from "../components/MyPersonalInfo.jsx";
import { ProfileRequestPanel } from "../components/MyProfileRequests.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { Money, PayLines, sumLines } from "../components/PayLines.jsx";
import { Table } from "../components/Table.jsx";
import { employeeCode, formatDate, formatMoney, formatNumber, monthName } from "../lib/format.js";

const money = (value) => (value == null ? "—" : formatNumber(value, 0));

const shortMonth = (month) => `${Number(month.slice(5))}/${month.slice(0, 4)}`;

/** Gộp chấm công và lương thành một dòng cho mỗi tháng */
function byMonth(attendance, salary) {
    const months = new Map();
    for (const row of [...attendance, ...salary]) months.set(row.month, { ...months.get(row.month), ...row });
    return [...months.values()].sort((a, b) => b.month.localeCompare(a.month));
}

const columns = (onOpen, hadPenalty, hasDeductions) => [
    {
        label: "Tháng",
        // Tháng chỉ có lương, không có chấm công, thì không có gì để mở
        cell: (r) => r.workDays == null ? <strong>{shortMonth(r.month)}</strong> : (
            <button type="button" className="row-link" aria-label={`Xem lương và từng ngày của ${monthName(r.month)}`} onClick={() => onOpen(r.month)}>{shortMonth(r.month)}</button>
        ),
    },
    { label: "Đi làm", num: true, cell: (r) => r.workDays ?? "—" },
    { label: "Có phép", num: true, minor: true, cell: (r) => r.leaveDays ?? "—" },
    { label: "Không phép", num: true, minor: true, cell: (r) => <span className={r.absentDays ? "bad" : undefined}>{r.absentDays ?? "—"}</span> },
    { label: "Tăng ca (giờ)", num: true, minor: true, cell: (r) => (r.overtimeHours == null ? "—" : formatNumber(r.overtimeHours)) },
    { label: "Tiền tăng ca", num: true, minor: true, cell: (r) => money(r.overtimeSalary) },
    // Chỉ các tháng cũ còn tiền phạt
    ...(hadPenalty ? [{ label: "Phạt", num: true, cell: (r) => (r.absentPenalty ? <span className="bad">−{money(r.absentPenalty)}</span> : money(r.absentPenalty)) }] : []),
    ...(hasDeductions ? [{ label: "Bảo hiểm, thuế", num: true, minor: true, cell: (r) => (r.lines ? <Money value={sumLines(r, "INSURANCE", "TAX")} /> : "—") }] : []),
    { label: "Thực nhận (₫)", num: true, cell: (r) => <strong>{r.finalSalary == null ? "Chưa tính" : money(r.finalSalary)}</strong> },
    { label: "Phiếu", num: true, cell: (r) => r.finalSalary != null && <DownloadButton label={`Tải phiếu lương ${monthName(r.month)}`} load={() => downloadMyPayslip(r.month)} /> },
];

export function MyPage() {
    const profileQuery = useQuery({ queryKey: ["me", "profile"], queryFn: getMyProfile });
    const attendanceQuery = useQuery({ queryKey: ["me", "attendance"], queryFn: getMyAttendance });
    const salaryQuery = useQuery({ queryKey: ["me", "salary"], queryFn: getMySalary });
    const [openMonth, setOpenMonth] = useState(null);
    const openSalary = salaryQuery.data?.find((s) => s.month === openMonth);
    const [requesting, setRequesting] = useState(false);
    // Tháng có lương gần nhất là điều người ta mở trang này để xem
    const latest = salaryQuery.data?.toSorted((a, b) => b.month.localeCompare(a.month))[0];
    const latestDays = attendanceQuery.data?.find((a) => a.month === latest?.month);
    const latestDeducted = latest && sumLines(latest, "INSURANCE", "TAX");

    function show(month) {
        setRequesting(false);
        setOpenMonth(month);
    }

    return (
        <Page
            title="Lương của tôi"
            summary={latest && (
                <Figures lead items={[
                    [`Thực nhận ${monthName(latest.month)}`, formatMoney(latest.finalSalary)],
                    ...(latestDays ? [["Đi làm", `${formatNumber(latestDays.workDays)} ngày`]] : []),
                    ...(latest.overtimeSalary > 0 ? [["Tiền tăng ca", formatMoney(latest.overtimeSalary)]] : []),
                    ...(latestDeducted ? [["Bảo hiểm, thuế", <Money key="deducted" value={latestDeducted} />]] : []),
                ]} />
            )}
            actions={latest && (
                <>
                    <DownloadButton load={() => downloadMyPayslip(latest.month)}>Tải phiếu lương</DownloadButton>
                    {latestDays && <button type="button" className="button button-primary" onClick={() => show(latest.month)}>Xem từng khoản</button>}
                </>
            )}
            panel={requesting ? <ProfileRequestPanel onClose={() => setRequesting(false)} /> : openMonth && (
                <ViewPanel key={openMonth} title={openSalary ? `Lương và ngày công ${monthName(openMonth)}` : `Ngày công ${monthName(openMonth)}`} onClose={() => setOpenMonth(null)}>
                    {openSalary && <PayLines salary={openSalary} />}
                    <DayCalendar month={openMonth} queryKey={["me", "attendance", openMonth]} load={() => getMyAttendanceDays(openMonth)} />
                </ViewPanel>
            )}
        >
            <Loaded queries={[profileQuery, attendanceQuery, salaryQuery]}>
                {(me, attendance, salary) => {
                    const rows = byMonth(attendance, salary);
                    return (
                        <>
                            {rows.length ? (
                                <>
                                    <Table caption="Ngày công và lương theo tháng" columns={columns(show, salary.some((s) => s.absentPenalty > 0), salary.some((s) => sumLines(s, "INSURANCE", "TAX")))} rows={rows} rowKey={(r) => r.month} selected={openMonth} />
                                    <p className="table-note">Bấm vào tháng để xem từng khoản lương và từng ngày công. Ngày công hoặc lương chưa đúng thì báo bộ phận nhân sự.</p>
                                </>
                            ) : <Empty title="Chưa có ngày công nào">Ngày công và lương hiện ở đây sau khi bộ phận nhân sự nhập và tính xong.</Empty>}
                            <section className="my-profile">
                                <h2>Hồ sơ của tôi</h2>
                                <Figures items={[
                                    ["Họ tên", me.name],
                                    ["Mã nhân viên", employeeCode(me.id)],
                                    ["Chức vụ", me.position],
                                    ["Vào làm", formatDate(me.hireDate)],
                                    ["Ngày sinh", formatDate(me.birthDate)],
                                    ["Điện thoại", me.phone ?? "—"],
                                    ["Lương cơ bản", formatMoney(me.baseSalary)],
                                ]} />
                            </section>
                        </>
                    );
                }}
            </Loaded>
            <MyPersonalInfo onRequest={() => { setOpenMonth(null); setRequesting(true); }} />
        </Page>
    );
}
