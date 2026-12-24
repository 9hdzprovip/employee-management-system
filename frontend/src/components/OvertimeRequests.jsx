import { useState } from "react";
import { formatDateTime, formatDay, formatNumber, LEAVE_LABELS, nameSortKey } from "../lib/format.js";
import { Empty } from "./Page.jsx";
import { RequestPanel, RequestState } from "./RequestPanel.jsx";
import { Table } from "./Table.jsx";
import { Tag } from "./Tag.jsx";

export const hoursText = (hours) => `${formatNumber(hours)} giờ`;

/** Số giờ đã vào chấm công. Đơn đã duyệt mà chưa có số thì đang chờ chấm công hoặc chờ nhân sự kiểm tra */
export const countedText = (r) => (r.countedHours == null ? "—" : formatNumber(r.countedHours));

/** Bảng đơn của nhiều người. Mặc định chỉ hiện đơn chờ duyệt nếu có, vì cả năm có thể rất nhiều đơn */
export function OvertimeTable({ requests, year, selected, onOpen }) {
    const [status, setStatus] = useState(() => (requests.some((r) => r.status === "PENDING") ? "PENDING" : ""));
    const [month, setMonth] = useState("");
    if (!requests.length) return <Empty title={`Chưa có đơn tăng ca năm ${year}`}>Đơn nhân viên gửi sẽ hiện ở đây để duyệt.</Empty>;
    const rows = requests
        .filter((r) => (!status || r.status === status) && (!month || r.workDate.slice(5, 7) === month))
        .toSorted((a, b) => (b.status === "PENDING") - (a.status === "PENDING") || b.workDate.localeCompare(a.workDate) || b.id - a.id);
    const columns = [
        { label: "Họ tên", sort: (r) => nameSortKey(r.employeeName), cell: (r) => <button type="button" className="row-link" onClick={() => onOpen(r.id)}>{r.employeeName}</button> },
        { label: "Ngày", sort: (r) => r.workDate, cell: (r) => formatDay(r.workDate) },
        { label: "Số giờ", num: true, sort: (r) => r.hours, cell: (r) => formatNumber(r.hours) },
        { label: "Được tính", num: true, minor: true, cell: countedText },
        { label: "Lý do", minor: true, cell: (r) => r.reason },
        { label: "Tình trạng", cell: (r) => <><RequestState request={r} />{r.warnings.length > 0 && <> <Tag tone="bad">Vượt mức</Tag></>}</> },
    ];
    return (
        <>
            <div className="filters">
                <select aria-label="Lọc theo tình trạng" value={status} onChange={(e) => setStatus(e.target.value)}>
                    <option value="">Mọi tình trạng</option>
                    {Object.entries(LEAVE_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
                <select aria-label="Lọc theo tháng" value={month} onChange={(e) => setMonth(e.target.value)}>
                    <option value="">Cả năm</option>
                    {Array.from({ length: 12 }, (_, i) => <option key={i} value={String(i + 1).padStart(2, "0")}>Tháng {i + 1}</option>)}
                </select>
                <span>{rows.length} đơn</span>
            </div>
            {rows.length ? (
                <Table caption={`Đơn tăng ca năm ${year}`} columns={columns} rows={rows} selected={selected} initialSort={null} />
            ) : (
                <Empty picture={null} title="Không có đơn nào khớp bộ lọc">Chọn tình trạng hoặc tháng khác.</Empty>
            )}
        </>
    );
}

export function OvertimePanel({ request: r, ...props }) {
    return (
        <RequestPanel
            {...props}
            request={r}
            cancelEffect="Giờ tăng ca đã tính theo đơn này sẽ phải kiểm tra lại, và phải tính lại lương của tháng đó."
        >
            <p><strong>{formatDay(r.workDate)}, tối đa {hoursText(r.hours)}</strong><br />Gửi lúc {formatDateTime(r.createdAt)}</p>
            {r.countedHours != null && <p>Đã tính {hoursText(r.countedHours)} vào chấm công.</p>}
            {r.warnings.length > 0 && <div className="notice">{r.warnings.map((w) => <p key={w}>{w}.</p>)}</div>}
            {r.status === "PENDING" && <p className="muted">Duyệt xong chỉ trả số giờ thực sự có làm theo chấm công. Đi làm ngày nghỉ trong tuần thì nhân sự kiểm tra thêm.</p>}
        </RequestPanel>
    );
}
