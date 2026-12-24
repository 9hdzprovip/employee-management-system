import { useQuery, useQueryClient } from "@tanstack/react-query";
import { FileSpreadsheet, Lock, Upload } from "lucide-react";
import { useEffect, useState } from "react";
import { getAttendanceByMonth, getAttendanceDays, uploadAttendanceExcel } from "../api/attendance.js";
import { getEmployees } from "../api/employees.js";
import { getPayrollStatus } from "../api/salary.js";
import { DayCalendar } from "../components/DayCalendar.jsx";
import { Panel, ViewPanel } from "../components/Form.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, formatNumber, monthName, nameSortKey, sum } from "../lib/format.js";
import { useMonth } from "../lib/session.jsx";

function UploadPanel({ month, hasData, onClose, onUploaded }) {
    const [name, setName] = useState("");
    const [over, setOver] = useState(false);

    return (
        <Panel
            title={`Nhập chấm công ${monthName(month)}`}
            submitLabel="Tải lên"
            onClose={onClose}
            onSubmit={async ({ file }) => {
                await uploadAttendanceExcel(file, month);
                onUploaded();
            }}
        >
            <label className={over ? "dropzone is-over" : "dropzone"} onDragOver={() => setOver(true)} onDragLeave={() => setOver(false)} onDrop={() => setOver(false)}>
                <FileSpreadsheet aria-hidden />
                <strong>{name || "Chọn hoặc kéo file Excel vào đây"}</strong>
                <span>.xlsx hoặc .xls, dưới 1 MB</span>
                <input type="file" name="file" accept=".xlsx,.xls" required onChange={(e) => setName(e.target.files[0]?.name ?? "")} />
            </label>
            {hasData && <p className="notice">Chấm công hiện có của {monthName(month)} sẽ được thay bằng file này.</p>}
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

export function AttendancePage() {
    const [month] = useMonth();
    // null: đóng; "upload": tải file; số: mã nhân viên đang xem từng ngày
    const [open, setOpen] = useState(null);
    const queryClient = useQueryClient();
    const toast = useToast();
    const query = useQuery({ queryKey: ["attendance", month], queryFn: () => getAttendanceByMonth(month) });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const { data: status } = useQuery({ queryKey: ["salary-status", month], queryFn: () => getPayrollStatus(month), placeholderData: undefined });
    const rows = query.data ?? [];
    const names = new Map(employeesQuery.data?.map((e) => [e.id, e.name]));
    const name = (r) => names.get(r.employeeId) ?? "Không rõ";

    const viewing = rows.find((r) => r.employeeId === open);
    // Tháng mới không có người này thì đóng hẳn, để khung không tự bật lại ở tháng sau nữa
    const gone = typeof open === "number" && query.data && !query.isPlaceholderData && !viewing;

    useEffect(() => {
        if (gone) setOpen(null);
    }, [gone]);

    const columns = [
        { label: "Mã", minor: true, sort: (r) => r.employeeId, cell: (r) => employeeCode(r.employeeId) },
        { label: "Họ tên", sort: (r) => nameSortKey(name(r)), cell: (r) => <button type="button" className="row-link" onClick={() => setOpen(r.employeeId)}>{name(r)}</button> },
        { label: "Phân bổ ngày công", minor: true, cell: (r) => <DaysBar row={r} /> },
        { label: "Đi làm", num: true, swatch: "key", sort: (r) => r.workDays, cell: (r) => r.workDays },
        { label: "Có phép", num: true, swatch: "key key-leave", sort: (r) => r.leaveDays, cell: (r) => r.leaveDays },
        { label: "Không phép", num: true, swatch: "key key-absent", sort: (r) => r.absentDays, cell: (r) => <span className={r.absentDays ? "bad" : undefined}>{r.absentDays}</span> },
        { label: "Tăng ca (giờ)", num: true, sort: (r) => r.overtimeHours, cell: (r) => formatNumber(r.overtimeHours) },
    ];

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
                <button type="button" className="button button-primary" onClick={() => setOpen("upload")}><Upload aria-hidden />Nhập từ Excel</button>
            )}
            panel={viewing ? (
                <ViewPanel key={open} title={name(viewing)} onClose={() => setOpen(null)}>
                    <DayCalendar month={month} queryKey={["attendance", month, open]} load={() => getAttendanceDays(open, month)} />
                </ViewPanel>
            ) : open === "upload" && !status?.closed && (
                <UploadPanel
                    key={month}
                    month={month}
                    hasData={rows.length > 0}
                    onClose={() => setOpen(null)}
                    onUploaded={() => {
                        queryClient.invalidateQueries({ queryKey: ["attendance"] });
                        toast(`Đã nhập chấm công ${monthName(month)}. Nhớ tính lại lương.`);
                        setOpen(null);
                    }}
                />
            )}
        >
            <Loaded queries={[query, employeesQuery]}>
                {() => rows.length ? (
                    <Table caption={`Chấm công ${monthName(month)}`} columns={columns} rows={rows} rowKey={(r) => r.employeeId} selected={open} />
                ) : (
                    <Empty title={`Chưa có chấm công ${monthName(month)}`}>Tải lên file Excel ghi ngày công của từng người. Mẫu file hiện ra khi bấm “Nhập từ Excel”.</Empty>
                )}
            </Loaded>
        </Page>
    );
}
