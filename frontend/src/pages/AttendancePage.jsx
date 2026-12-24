import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Clock, FileSpreadsheet, Fingerprint, Lock, TriangleAlert } from "lucide-react";
import { useEffect, useState } from "react";
import { confirmAttendanceDay, getAttendanceByMonth, getAttendanceDays, getAttendanceReview, getSchedule, uploadAttendanceExcel } from "../api/attendance.js";
import { getEmployees } from "../api/employees.js";
import { getPayrollStatus } from "../api/salary.js";
import { DayCalendar } from "../components/DayCalendar.jsx";
import { DayPanel } from "../components/DayPanel.jsx";
import { FileDrop, Panel, ViewPanel } from "../components/Form.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { PunchImportPanel } from "../components/PunchImportPanel.jsx";
import { ScheduleDialog } from "../components/ScheduleDialog.jsx";
import { Count, Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, formatDay, formatNumber, formatTime, isEmployedIn, ISSUES, monthName, nameSortKey, sum } from "../lib/format.js";
import { useMonth } from "../lib/session.jsx";

function UploadPanel({ month, hasData, manualDays, onClose, onUploaded }) {
    return (
        <Panel
            title="Nhập Excel đã tổng hợp"
            submitLabel="Tải lên"
            onClose={onClose}
            onSubmit={async ({ file }) => {
                await uploadAttendanceExcel(file, month);
                await onUploaded();
            }}
        >
            <FileDrop hint=".xlsx hoặc .xls, dưới 5 MB" accept=".xlsx,.xls" />
            {hasData && <p className="notice">Chấm công hiện có của {monthName(month)} sẽ được thay bằng file này.</p>}
            {manualDays > 0 && <p className="form-error">{monthName(month)[0].toUpperCase() + monthName(month).slice(1)} có <strong>{manualDays} ngày đã sửa tay</strong>. Tải file này lên sẽ làm mất các sửa đổi đó.</p>}
            <div className="format">
                <h3>Mỗi dòng là một ngày công</h3>
                <table>
                    <thead><tr><th>Mã</th><th>Ngày</th><th>Trạng thái</th><th>Tăng ca</th></tr></thead>
                    <tbody>
                        <tr><td>1</td><td>{month}-02</td><td>WORK</td><td>2</td></tr>
                        <tr><td>1</td><td>{month}-03</td><td>LEAVE</td><td>0</td></tr>
                        <tr><td>2</td><td>{month}-02</td><td>ABSENT</td><td>0</td></tr>
                    </tbody>
                </table>
                <p>Dòng đầu là tiêu đề. Mã chỉ ghi số, ví dụ NV001 ghi là 1. WORK là đi làm, LEAVE là nghỉ có phép, ABSENT là nghỉ không phép.</p>
                <p>Ngày có đơn nghỉ phép đã duyệt mà file ghi ABSENT hoặc không có dòng nào thì tính theo đơn.</p>
            </div>
        </Panel>
    );
}

/** Thanh chia ngày công: đi làm, có phép, không phép */
function DaysBar({ row }) {
    return (
        <span className="days" aria-hidden>
            <span className="days-work" style={{ flexGrow: row.workDays }} />
            {row.leaveDays > 0 && <span className="days-leave" style={{ flexGrow: row.leaveDays }} />}
            {row.absentDays > 0 && <span className="days-absent" style={{ flexGrow: row.absentDays }} />}
        </span>
    );
}

const reviewColumns = (name, onOpen, onConfirm, pending) => [
    { label: "Họ tên", sort: (d) => nameSortKey(name(d)), cell: (d) => <button type="button" className="row-link" onClick={() => onOpen(d)}>{name(d)}</button> },
    { label: "Ngày", sort: (d) => d.workDate, cell: (d) => formatDay(d.workDate) },
    { label: "Lý do", sort: (d) => ISSUES[d.issue].label, cell: (d) => ISSUES[d.issue].label },
    { label: "Vào", cell: (d) => formatTime(d.checkIn) },
    { label: "Ra", cell: (d) => formatTime(d.checkOut) },
    {
        label: "Xử lý nhanh",
        minor: true,
        cell: (d) => <button type="button" className="button button-small" disabled={pending} aria-label={`${ISSUES[d.issue].confirm}: ${name(d)}, ${formatDay(d.workDate)}`} onClick={() => onConfirm(d)}>{ISSUES[d.issue].confirm}</button>,
    },
];

const dayKey = (d) => `${d.employeeId}|${d.workDate}`;

export function AttendancePage() {
    const [month] = useMonth();
    // null: đóng; "punches", "upload": nhập file; số: mã nhân viên đang xem từng ngày
    const [open, setOpen] = useState(null);
    // Ngày đang sửa: { employeeId, workDate, day }; day rỗng là thêm ngày mới. Mở đè lên khung đang xem.
    const [editing, setEditing] = useState(null);
    // Thay bảng chấm công bằng danh sách các ngày cần kiểm tra
    const [reviewing, setReviewing] = useState(false);
    const [scheduling, setScheduling] = useState(false);
    const [pending, setPending] = useState(false);
    const queryClient = useQueryClient();
    const toast = useToast();
    const query = useQuery({ queryKey: ["attendance", month], queryFn: () => getAttendanceByMonth(month) });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const scheduleQuery = useQuery({ queryKey: ["attendance-schedule"], queryFn: getSchedule });
    const { data: review } = useQuery({ queryKey: ["attendance", month, "review"], queryFn: () => getAttendanceReview(month), placeholderData: undefined });
    const { data: status } = useQuery({ queryKey: ["salary-status", month], queryFn: () => getPayrollStatus(month), placeholderData: undefined });
    const rows = query.data ?? [];
    const names = new Map(employeesQuery.data?.map((e) => [e.id, e.name]));
    const name = (r) => names.get(r.employeeId) ?? "Không rõ";
    const editable = status && !status.closed && review && !review.totalsOnly;

    const issues = (review?.issues ?? []).toSorted((a, b) =>
        nameSortKey(name(a)).localeCompare(nameSortKey(name(b)), "vi") || a.employeeId - b.employeeId || a.workDate.localeCompare(b.workDate));
    const listing = editable && reviewing && issues.length > 0;
    // Người chưa có ngày công nào, ví dụ không dùng máy chấm công: vẫn mở được để nhập từng ngày
    const recorded = new Set(rows.map((r) => r.employeeId));
    const missing = editable && rows.length && !query.isPlaceholderData ? (employeesQuery.data ?? []).filter((e) => isEmployedIn(e, month) && !recorded.has(e.id)) : [];

    const isNew = missing.some((e) => e.id === open);
    const viewing = recorded.has(open) || isNew;
    // Tháng mới không có người này thì đóng hẳn, để khung không tự bật lại ở tháng sau nữa
    const gone = typeof open === "number" && query.data && !query.isPlaceholderData && review && status && !viewing;
    const current = editable && editing?.workDate.startsWith(month) ? editing : null;

    useEffect(() => {
        if (gone) setOpen(null);
    }, [gone]);

    useEffect(() => {
        setEditing(null);
        setReviewing(false);
    }, [month]);

    function show(panel) {
        setEditing(null);
        setOpen(panel);
    }

    function editIssue(day) {
        setOpen(null);
        setEditing({ ...day, day });
    }

    /** Ngày cần kiểm tra đứng sau ngày này trong danh sách, hết thì quay lại đầu */
    function nextIssue(day) {
        const index = issues.findIndex((d) => dayKey(d) === dayKey(day));
        const next = issues[index + 1] ?? issues[0];
        return index >= 0 && dayKey(next) !== dayKey(day) ? next : null;
    }

    function finishDay(day, message) {
        if (editing && dayKey(editing) === dayKey(day)) {
            const next = open === null && nextIssue(day);
            if (next) editIssue(next);
            else setEditing(null);
        }
        toast(message);
        return queryClient.invalidateQueries({ queryKey: ["attendance"] });
    }

    async function confirm(day) {
        setPending(true);
        try {
            await confirmAttendanceDay(day.employeeId, day.workDate);
            await finishDay(day, `Đã xác nhận ${name(day)}, ${formatDay(day.workDate)}`);
        } catch (e) {
            toast(e.message, "error");
        } finally {
            setPending(false);
        }
    }

    function finishImport(message, hasIssues = false) {
        queryClient.invalidateQueries({ queryKey: ["attendance"] });
        toast(message);
        setOpen(null);
        setReviewing(hasIssues);
    }

    const columns = [
        { label: "Mã", minor: true, sort: (r) => r.employeeId, cell: (r) => employeeCode(r.employeeId) },
        { label: "Họ tên", sort: (r) => nameSortKey(name(r)), cell: (r) => <button type="button" className="row-link" onClick={() => show(r.employeeId)}>{name(r)}</button> },
        { label: "Phân bổ ngày công", minor: true, cell: (r) => <DaysBar row={r} /> },
        { label: "Đi làm", num: true, swatch: "key", sort: (r) => r.workDays, cell: (r) => <Count value={r.workDays} /> },
        { label: "Có phép", num: true, swatch: "key key-leave", sort: (r) => r.leaveDays, cell: (r) => <Count value={r.leaveDays} /> },
        { label: "Không phép", num: true, swatch: "key key-absent", sort: (r) => r.absentDays, cell: (r) => <Count value={r.absentDays} bad /> },
        { label: "Tăng ca (giờ)", num: true, sort: (r) => r.overtimeHours, cell: (r) => <Count value={r.overtimeHours} /> },
    ];

    function panel() {
        if (current) {
            const next = current.day?.issue && open === null && nextIssue(current);
            return scheduleQuery.data && (
                <DayPanel
                    key={dayKey(current)}
                    employeeId={current.employeeId}
                    name={name(current)}
                    date={current.workDate}
                    day={current.day}
                    schedule={scheduleQuery.data}
                    onClose={() => setEditing(null)}
                    onDone={(message) => finishDay(current, message)}
                    onSkip={next ? () => editIssue(next) : undefined}
                />
            );
        }
        if (viewing) {
            return (
                <ViewPanel key={open} title={name({ employeeId: open })} onClose={() => setOpen(null)}>
                    <DayCalendar
                        month={month}
                        queryKey={["attendance", month, open]}
                        load={() => getAttendanceDays(open, month)}
                        isNew={isNew}
                        onPick={editable ? (workDate, day) => setEditing({ employeeId: open, workDate, day }) : undefined}
                    />
                </ViewPanel>
            );
        }
        if (status?.closed) return null;
        if (open === "punches") {
            return (
                <PunchImportPanel
                    key={month}
                    month={month}
                    name={name}
                    onClose={() => setOpen(null)}
                    onImported={({ days, review: left }) => finishImport(
                        `Đã nhập ${days} ngày công ${monthName(month)}. ${left.length ? `Còn ${left.length} ngày cần kiểm tra.` : "Nhớ tính lại lương."}`,
                        left.length > 0,
                    )}
                />
            );
        }
        return open === "upload" && (
            <UploadPanel
                key={month}
                month={month}
                hasData={rows.length > 0}
                manualDays={review?.manualDays}
                onClose={() => setOpen(null)}
                onUploaded={async () => {
                    // Các ngày lệch với đơn nghỉ phép hoặc đơn tăng ca
                    const { issues: left } = await getAttendanceReview(month);
                    finishImport(`Đã nhập chấm công ${monthName(month)}. ${left.length ? `Còn ${left.length} ngày cần kiểm tra.` : "Nhớ tính lại lương."}`, left.length > 0);
                }}
            />
        );
    }

    return (
        <Page
            title="Chấm công"
            monthly
            summary={rows.length > 0 && (
                <Figures items={[
                    ["Đi làm", `${formatNumber(sum(rows, "workDays"))} ngày`],
                    ["Có phép", `${formatNumber(sum(rows, "leaveDays"))} ngày`],
                    ["Không phép", `${formatNumber(sum(rows, "absentDays"))} ngày`, sum(rows, "absentDays") ? "bad" : undefined],
                    ["Tăng ca", `${formatNumber(sum(rows, "overtimeHours"))} giờ`],
                ]} />
            )}
            actions={status?.closed ? (
                <span className="closed-note"><Lock aria-hidden />Đã chốt lương</span>
            ) : (
                <>
                    <button type="button" className="button button-text" onClick={() => setScheduling(true)}><Clock aria-hidden />Giờ làm việc</button>
                    <button type="button" className="button" onClick={() => show("upload")}><FileSpreadsheet aria-hidden />Nhập Excel đã tổng hợp</button>
                    <button type="button" className="button button-primary" onClick={() => show("punches")}><Fingerprint aria-hidden />Nhập từ máy chấm công</button>
                </>
            )}
            panel={panel()}
        >
            <Loaded queries={[query, employeesQuery, scheduleQuery]}>
                {() => rows.length ? (
                    <>
                        {editable && issues.length > 0 && (
                            <div className="notice review-bar">
                                <TriangleAlert aria-hidden />
                                <span><strong>{issues.length} ngày cần kiểm tra</strong> trước khi chốt lương.</span>
                                <button type="button" className="button" onClick={() => { show(null); setReviewing(!listing); }}>{listing ? "Về bảng chấm công" : "Xem các ngày này"}</button>
                            </div>
                        )}
                        {listing ? (
                            <Table key="review" caption={`Ngày cần kiểm tra ${monthName(month)}`} columns={reviewColumns(name, editIssue, confirm, pending)} rows={issues} rowKey={dayKey} selected={current ? dayKey(current) : null} />
                        ) : (
                            <Table key="month" caption={`Chấm công ${monthName(month)}`} columns={columns} rows={rows} rowKey={(r) => r.employeeId} selected={open} />
                        )}
                        {!listing && missing.length > 0 && (
                            <div className="table-note">
                                <p>Chưa có chấm công của {missing.length} người. Bấm vào tên để nhập từng ngày cho người không dùng máy chấm công.</p>
                                <p className="missing">{missing.map((e) => <button key={e.id} type="button" className="row-link" onClick={() => show(e.id)}>{e.name}</button>)}</p>
                            </div>
                        )}
                    </>
                ) : (
                    <Empty title={`Chưa có chấm công ${monthName(month)}`}>Xuất file từ máy chấm công rồi bấm “Nhập từ máy chấm công”. Nếu đã tổng hợp sẵn ngày công bằng Excel thì bấm “Nhập Excel đã tổng hợp”.</Empty>
                )}
            </Loaded>
            {scheduling && <ScheduleDialog onClose={() => setScheduling(false)} />}
        </Page>
    );
}
