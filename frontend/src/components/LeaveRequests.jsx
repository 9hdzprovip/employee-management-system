import { useState } from "react";
import { formatDate, formatDateTime, LEAVE_LABELS, nameSortKey } from "../lib/format.js";
import { Empty } from "./Page.jsx";
import { RequestPanel, RequestState } from "./RequestPanel.jsx";
import { Table } from "./Table.jsx";

export const leaveRange = (r) => (r.fromDate === r.toDate ? formatDate(r.fromDate) : `${formatDate(r.fromDate)} – ${formatDate(r.toDate)}`);

/** Bảng đơn của nhiều người, đơn chờ duyệt đứng đầu */
export function LeaveTable({ requests, year, selected, onOpen }) {
    const [status, setStatus] = useState("");
    if (!requests.length) return <Empty title={`Chưa có đơn nghỉ phép năm ${year}`}>Đơn nhân viên gửi sẽ hiện ở đây để duyệt.</Empty>;
    const rows = requests
        .filter((r) => !status || r.status === status)
        .toSorted((a, b) => (b.status === "PENDING") - (a.status === "PENDING") || b.id - a.id);
    const columns = [
        { label: "Họ tên", cell: (r) => <button type="button" className="row-link" onClick={() => onOpen(r.id)}>{r.employeeName}</button>, sort: status && ((r) => nameSortKey(r.employeeName)) },
        { label: "Ngày nghỉ", cell: leaveRange },
        { label: "Số ngày", num: true, cell: (r) => r.days },
        { label: "Lý do", minor: true, cell: (r) => r.reason },
        { label: "Tình trạng", cell: (r) => <RequestState request={r} /> },
    ];
    return (
        <>
            <div className="filters">
                <select aria-label="Lọc theo tình trạng" value={status} onChange={(e) => setStatus(e.target.value)}>
                    <option value="">Mọi tình trạng</option>
                    {Object.entries(LEAVE_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
                <span>{rows.length} đơn</span>
            </div>
            {rows.length ? (
                <Table key={status} caption={`Đơn nghỉ phép năm ${year}`} columns={columns} rows={rows} selected={selected} />
            ) : (
                <Empty picture={null} title="Không có đơn nào khớp bộ lọc">Chọn tình trạng khác.</Empty>
            )}
        </>
    );
}

export function LeavePanel({ request: r, ...props }) {
    return (
        <RequestPanel
            {...props}
            request={r}
            cancelEffect="Số phép được trả lại. Ngày nào đã ghi nghỉ phép trong chấm công sẽ cần kiểm tra lại, và phải tính lại lương của tháng đó."
        >
            <p><strong>{leaveRange(r)}</strong><br />{r.days} ngày phép, gửi lúc {formatDateTime(r.createdAt)}</p>
        </RequestPanel>
    );
}
