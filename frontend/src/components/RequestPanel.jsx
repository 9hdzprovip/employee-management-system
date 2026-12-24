import { useState } from "react";
import { formatDateTime, LEAVE_LABELS } from "../lib/format.js";
import { Dialog, Field, Panel, ViewPanel } from "./Form.jsx";

export const RequestState = ({ request }) => (request.status === "PENDING" ? <strong>{LEAVE_LABELS.PENDING}</strong> : LEAVE_LABELS[request.status]);

function Details({ request: r, children }) {
    return (
        <>
            {children}
            <p>Lý do: {r.reason}</p>
            {r.decidedBy && <p className="muted">{LEAVE_LABELS[r.status]} bởi {r.decidedBy} lúc {formatDateTime(r.decidedAt)}.{r.decisionNote && ` Ghi chú: ${r.decisionNote}`}</p>}
        </>
    );
}

/**
 * Xem và xử lý một đơn nghỉ phép hoặc tăng ca. children: nội dung riêng của loại đơn.
 * own: đơn của chính người đang xem nên không tự duyệt được.
 * onCancel: có thì thu hồi được đơn đã duyệt, cancelEffect nói điều gì sẽ xảy ra.
 */
export function RequestPanel({ request, own = false, onDecide, onCancel, cancelEffect, onClose, children }) {
    const [approve, setApprove] = useState("yes");
    const [cancelling, setCancelling] = useState(false);
    const details = <Details request={request}>{children}</Details>;

    if (request.status !== "PENDING" || own) {
        return (
            <>
                <ViewPanel title={request.employeeName} onClose={onClose}>
                    {details}
                    {own && request.status === "PENDING" && <p className="notice">Đây là đơn của bạn, cần người khác duyệt.</p>}
                    {onCancel && request.status === "APPROVED" && <p><button type="button" className="button" onClick={() => setCancelling(true)}>Thu hồi đơn đã duyệt</button></p>}
                </ViewPanel>
                {/* Nằm ngoài khung bên để phím Escape chỉ đóng hộp thoại */}
                {cancelling && (
                    <Dialog title="Thu hồi đơn đã duyệt?" submitLabel="Thu hồi đơn" danger onClose={() => setCancelling(false)} onSubmit={({ note }) => onCancel(note)}>
                        <p>{cancelEffect}</p>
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
            {details}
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
