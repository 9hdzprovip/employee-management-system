import { useState } from "react";
import { formatDate, formatDateTime, LEAVE_LABELS, nameSortKey } from "../lib/format.js";
import { Dialog, Field, Panel, ViewPanel } from "./Form.jsx";
import { Empty } from "./Page.jsx";
import { Table } from "./Table.jsx";

export const leaveRange = (r) => (r.fromDate === r.toDate ? formatDate(r.fromDate) : `${formatDate(r.fromDate)} – ${formatDate(r.toDate)}`);

export const LeaveState = ({ request }) => (request.status === "PENDING" ? <strong>{LEAVE_LABELS.PENDING}</strong> : LEAVE_LABELS[request.status]);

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
        { label: "Tình trạng", cell: (r) => <LeaveState request={r} /> },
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
                <Empty title="Không có đơn nào khớp bộ lọc">Chọn tình trạng khác.</Empty>
            )}
        </>
    );
}

function Details({ request: r }) {
    return (
        <>
            <p><strong>{leaveRange(r)}</strong><br />{r.days} ngày phép, gửi lúc {formatDateTime(r.createdAt)}</p>
            <p>Lý do: {r.reason}</p>
            {r.decidedBy && <p className="muted">{LEAVE_LABELS[r.status]} bởi {r.decidedBy} lúc {formatDateTime(r.decidedAt)}.{r.decisionNote && ` Ghi chú: ${r.decisionNote}`}</p>}
        </>
    );
}

/**
 * Xem và xử lý một đơn. own: đơn của chính người đang xem nên không tự duyệt được.
 * onCancel: có thì hủy được đơn đã duyệt.
 */
export function LeavePanel({ request, own = false, onDecide, onCancel, onClose }) {
    const [approve, setApprove] = useState("yes");
    const [cancelling, setCancelling] = useState(false);

    if (request.status !== "PENDING" || own) {
        return (
            <>
                <ViewPanel title={request.employeeName} onClose={onClose}>
                    <Details request={request} />
                    {own && request.status === "PENDING" && <p className="notice">Đây là đơn của bạn, cần người khác duyệt.</p>}
                    {onCancel && request.status === "APPROVED" && <p><button type="button" className="button" onClick={() => setCancelling(true)}>Thu hồi đơn đã duyệt</button></p>}
                </ViewPanel>
                {/* Nằm ngoài khung bên để phím Escape chỉ đóng hộp thoại */}
                {cancelling && (
                    <Dialog title="Thu hồi đơn đã duyệt?" submitLabel="Thu hồi đơn" danger onClose={() => setCancelling(false)} onSubmit={({ note }) => onCancel(note)}>
                        <p>Số phép được trả lại. Ngày nào đã ghi nghỉ phép trong chấm công sẽ cần kiểm tra lại, và phải tính lại lương của tháng đó.</p>
                        <Field label="Lý do thu hồi" hint="Người gửi đơn sẽ thấy nội dung này"><input name="note" maxLength={300} required /></Field>
                    </Dialog>
                )}
            </>
        );
    }
    const approving = approve === "yes";
    return (
        <Panel
            title={request.employeeName}
            submitLabel={approving ? "Duyệt đơn" : "Từ chối đơn"}
            onClose={onClose}
            onSubmit={({ note }) => onDecide({ approve: approving, note })}
        >
            <Details request={request} />
            <Field label="Quyết định">
                <select value={approve} onChange={(e) => setApprove(e.target.value)}>
                    <option value="yes">Duyệt</option>
                    <option value="no">Từ chối</option>
                </select>
            </Field>
            <Field label={approving ? "Ghi chú (không bắt buộc)" : "Lý do từ chối"} hint="Người gửi đơn sẽ thấy nội dung này">
                <input name="note" maxLength={300} required={!approving} />
            </Field>
        </Panel>
    );
}
