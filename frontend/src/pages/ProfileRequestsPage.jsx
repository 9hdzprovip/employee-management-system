import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { decideProfileRequest, getProfileRequests } from "../api/profileRequests.js";
import { Field, Panel, ViewPanel } from "../components/Form.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { RequestTag } from "../components/Tag.jsx";
import { useToast } from "../components/Toast.jsx";
import { formatDateTime, PROFILE_FIELD_LABELS, profileValue, REQUEST_LABELS } from "../lib/format.js";
import { useUser } from "../lib/session.jsx";

function Details({ request: r }) {
    const pending = r.status === "PENDING";
    return (
        <>
            <p>Gửi lúc {formatDateTime(r.createdAt)}</p>
            <dl className="changes">
                {r.changes.map((c) => (
                    <div key={c.field}>
                        <dt>{PROFILE_FIELD_LABELS[c.field]}</dt>
                        <dd>
                            {pending && <span className="muted">Hiện tại: {profileValue(c.field, c.current) ?? "chưa có"}</span>}
                            <strong>{profileValue(c.field, c.requested)}</strong>
                        </dd>
                    </div>
                ))}
            </dl>
            {r.note && <p>Lời nhắn: {r.note}</p>}
            {r.decidedBy && <p className="muted">{REQUEST_LABELS[r.status]} bởi {r.decidedBy} lúc {formatDateTime(r.decidedAt)}.{r.decisionNote && ` Ghi chú: ${r.decisionNote}`}</p>}
        </>
    );
}

function RequestPanel({ request, own, onDecide, onClose }) {
    const [approve, setApprove] = useState("yes");
    if (request.status !== "PENDING" || own) {
        return (
            <ViewPanel title={request.employeeName} onClose={onClose}>
                <Details request={request} />
                {own && request.status === "PENDING" && <p className="notice">Đây là yêu cầu của bạn, cần người khác duyệt.</p>}
            </ViewPanel>
        );
    }
    const approving = approve === "yes";
    return (
        <Panel title={request.employeeName} submitLabel={approving ? "Duyệt và sửa hồ sơ" : "Từ chối yêu cầu"} onClose={onClose} onSubmit={({ note }) => onDecide({ approve: approving, note })}>
            <Details request={request} />
            <Field label="Quyết định">
                <select value={approve} onChange={(e) => setApprove(e.target.value)}>
                    <option value="yes">Duyệt</option>
                    <option value="no">Từ chối</option>
                </select>
            </Field>
            <Field label={approving ? "Ghi chú (không bắt buộc)" : "Lý do từ chối"} hint="Người gửi sẽ thấy nội dung này">
                <input name="note" maxLength={300} required={!approving} />
            </Field>
        </Panel>
    );
}

export function ProfileRequestsPage() {
    const user = useUser();
    const [open, setOpen] = useState(null);
    // Có đủ số giấy tờ của yêu cầu đang chờ, nên không giữ lại sau khi rời trang
    const query = useQuery({ queryKey: ["profile-requests"], queryFn: getProfileRequests, staleTime: 0, gcTime: 0 });
    const queryClient = useQueryClient();
    const toast = useToast();
    const request = query.data?.find((r) => r.id === open);

    const columns = [
        { label: "Họ tên", cell: (r) => <button type="button" className="row-link" onClick={() => setOpen(r.id)}>{r.employeeName}</button> },
        { label: "Thông tin cần sửa", cell: (r) => r.changes.map((c) => PROFILE_FIELD_LABELS[c.field]).join(", ") },
        { label: "Gửi lúc", minor: true, cell: (r) => formatDateTime(r.createdAt) },
        { label: "Tình trạng", cell: (r) => <RequestTag status={r.status} labels={REQUEST_LABELS} /> },
    ];

    return (
        <Page
            title="Yêu cầu sửa hồ sơ"
            panel={request && (
                <RequestPanel
                    key={open}
                    request={request}
                    own={request.employeeId === user.employeeId}
                    onClose={() => setOpen(null)}
                    onDecide={async (decision) => {
                        await decideProfileRequest(open, decision);
                        for (const key of ["profile-requests", "employees", "employee-profile", "me", "team"]) queryClient.invalidateQueries({ queryKey: [key] });
                        toast(decision.approve ? `Đã duyệt và sửa hồ sơ của ${request.employeeName}` : `Đã từ chối yêu cầu của ${request.employeeName}`);
                        setOpen(null);
                    }}
                />
            )}
        >
            <Loaded queries={[query]}>
                {(requests) => requests.length ? (
                    <>
                        <Table caption="Yêu cầu sửa thông tin cá nhân" columns={columns} rows={requests} selected={open} />
                        <p className="table-note">Bấm vào tên để xem và xử lý. Yêu cầu đã xử lý chỉ còn 4 số cuối của giấy tờ và tài khoản.</p>
                    </>
                ) : <Empty title="Chưa có yêu cầu nào">Yêu cầu sửa thông tin nhân viên gửi sẽ hiện ở đây để duyệt.</Empty>}
            </Loaded>
        </Page>
    );
}
