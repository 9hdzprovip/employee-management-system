import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { getTeamAttendance, getTeamAttendanceDays, getTeamMembers } from "../api/team.js";
import { DayCalendar } from "../components/DayCalendar.jsx";
import { ViewPanel } from "../components/Form.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { employeeCode, formatNumber, isWorking, monthName, nameSortKey, sum } from "../lib/format.js";
import { useMonth } from "../lib/session.jsx";

/** Mỗi người một dòng: có chấm công trong tháng, hoặc có làm việc trong tháng đó mà chưa được chấm công */
function rowsOf(members, attendance, month) {
    const byEmployee = new Map(attendance.map((a) => [a.employeeId, a]));
    return members
        .map((m) => ({ ...m, attendance: byEmployee.get(m.id) }))
        .filter((m) => m.attendance || (m.hireDate.slice(0, 7) <= month && (!m.lastWorkDate || m.lastWorkDate.slice(0, 7) >= month)));
}

const columns = (onOpen, manyDepartments) => [
    { label: "Mã", minor: true, sort: (r) => r.id, cell: (r) => employeeCode(r.id) },
    {
        label: "Họ tên",
        sort: (r) => nameSortKey(r.name),
        // Chưa có chấm công thì không có gì để mở
        cell: (r) => r.attendance ? <button type="button" className="row-link" onClick={() => onOpen(r.id)}>{r.name}</button> : <strong>{r.name}</strong>,
    },
    ...(manyDepartments ? [{ label: "Phòng ban", minor: true, sort: (r) => r.departmentName, cell: (r) => r.departmentName }] : []),
    { label: "Chức vụ", minor: true, sort: (r) => r.position, cell: (r) => isWorking(r) ? r.position : `${r.position} (đã nghỉ việc)` },
    { label: "Đi làm", num: true, sort: (r) => r.attendance?.workDays, cell: (r) => r.attendance?.workDays ?? "—" },
    { label: "Có phép", num: true, sort: (r) => r.attendance?.leaveDays, cell: (r) => r.attendance?.leaveDays ?? "—" },
    { label: "Không phép", num: true, sort: (r) => r.attendance?.absentDays, cell: (r) => <span className={r.attendance?.absentDays ? "bad" : undefined}>{r.attendance?.absentDays ?? "—"}</span> },
    { label: "Tăng ca (giờ)", num: true, sort: (r) => r.attendance?.overtimeHours, cell: (r) => r.attendance ? formatNumber(r.attendance.overtimeHours) : "—" },
];

/** Trang của trưởng phòng: ngày công của người trong các phòng mình quản lý */
export function TeamPage() {
    const [month] = useMonth();
    // Mã nhân viên đang xem từng ngày
    const [open, setOpen] = useState(null);
    // staleTime 0: nhân sự có thể vừa đổi chấm công hoặc phòng ban ở trang khác, mở trang là tải lại
    const membersQuery = useQuery({ queryKey: ["team", "members"], queryFn: getTeamMembers, staleTime: 0 });
    const attendanceQuery = useQuery({ queryKey: ["team", "attendance", month], queryFn: () => getTeamAttendance(month), staleTime: 0 });
    const attendance = attendanceQuery.data ?? [];
    const viewing = attendance.some((a) => a.employeeId === open) && membersQuery.data?.find((m) => m.id === open);
    // Tháng mới không có người này thì đóng hẳn, để khung không tự bật lại ở tháng sau nữa
    const gone = open !== null && membersQuery.data && attendanceQuery.data && !attendanceQuery.isPlaceholderData && !viewing;

    useEffect(() => {
        if (gone) setOpen(null);
    }, [gone]);

    // Vừa thôi làm trưởng phòng: bỏ cả dữ liệu đã tải trước đó, thay vì để Loaded hiện tiếp
    if ([membersQuery, attendanceQuery].some((q) => q.error?.status === 403)) {
        return (
            <Page title="Phòng tôi quản lý">
                <Empty title="Bạn không quản lý phòng ban nào">Trưởng phòng do bộ phận nhân sự chọn ở trang Phòng ban.</Empty>
            </Page>
        );
    }
    return (
        <Page
            title="Phòng tôi quản lý"
            monthly
            summary={attendance.length > 0 && (
                <Figures items={[
                    ["Đi làm", `${formatNumber(sum(attendance, "workDays"))} ngày`],
                    ["Có phép", `${formatNumber(sum(attendance, "leaveDays"))} ngày`],
                    ["Không phép", `${formatNumber(sum(attendance, "absentDays"))} ngày`, sum(attendance, "absentDays") ? "bad" : undefined],
                    ["Tăng ca", `${formatNumber(sum(attendance, "overtimeHours"))} giờ`],
                ]} />
            )}
            panel={viewing && (
                <ViewPanel key={open} title={viewing.name} onClose={() => setOpen(null)}>
                    <DayCalendar month={month} queryKey={["team", "attendance", month, open]} load={() => getTeamAttendanceDays(open, month)} />
                </ViewPanel>
            )}
        >
            <Loaded queries={[membersQuery, attendanceQuery]}>
                {(members) => {
                    const rows = rowsOf(members, attendance, month);
                    if (!members.length) return <Empty title="Phòng chưa có ai">Bộ phận nhân sự chọn phòng ban cho từng người trong hồ sơ của họ.</Empty>;
                    if (!rows.length) return <Empty title={`Không có ai làm việc trong ${monthName(month)}`}>Chọn tháng khác để xem.</Empty>;
                    return (
                        <>
                            <Table
                                caption={`Ngày công ${monthName(month)} của phòng`}
                                columns={columns(setOpen, new Set(members.map((m) => m.departmentId)).size > 1)}
                                rows={rows}
                                selected={open}
                            />
                            <p className="table-note">
                                {attendance.length ? "Bấm vào tên để xem từng ngày." : `Bộ phận nhân sự chưa nhập chấm công ${monthName(month)}.`}
                            </p>
                        </>
                    );
                }}
            </Loaded>
        </Page>
    );
}
