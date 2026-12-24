import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { getMyProfileRequests, submitProfileRequest, withdrawProfileRequest } from "../api/profileRequests.js";
import { formatDateTime, PROFILE_FIELD_LABELS, profileValue, REQUEST_LABELS, today } from "../lib/format.js";
import { Dialog, Field, Panel } from "./Form.jsx";
import { Loaded } from "./Page.jsx";
import { Table } from "./Table.jsx";
import { RequestTag } from "./Tag.jsx";
import { useToast } from "./Toast.jsx";

const BASIC_FIELDS = ["name", "birthDate", "phone"];

/** Mọi ô đều trống lúc mở: giấy tờ ở đây chỉ có 4 số cuối nên không điền sẵn được, và ô trống nghĩa là giữ nguyên. */
export function ProfileRequestPanel({ onClose }) {
    const queryClient = useQueryClient();
    const toast = useToast();

    return (
        <Panel
            title="Yêu cầu sửa thông tin"
            submitLabel="Gửi yêu cầu"
            pendingLabel="Đang gửi…"
            onClose={onClose}
            onSubmit={async ({ note, ...data }) => {
                const filled = Object.entries(data).filter(([, value]) => value.trim());
                if (!filled.length) throw new Error("Điền ít nhất một thông tin cần sửa");
                await submitProfileRequest({
                    ...Object.fromEntries(filled.filter(([key]) => BASIC_FIELDS.includes(key))),
                    profile: Object.fromEntries(filled.filter(([key]) => !BASIC_FIELDS.includes(key))),
                    note,
                });
                queryClient.invalidateQueries({ queryKey: ["me", "profile-requests"] });
                toast("Đã gửi yêu cầu cho bộ phận nhân sự");
                onClose();
            }}
        >
            <p className="muted">Chỉ điền thông tin cần sửa, ô để trống thì giữ nguyên.</p>
            <Field label="Họ tên"><input name="name" maxLength={100} autoComplete="off" /></Field>
            <div className="field-row">
                <Field label="Ngày sinh"><input name="birthDate" type="date" max={today()} /></Field>
                <Field label="Số điện thoại"><input name="phone" inputMode="tel" pattern="[0-9]{9,12}" title="9–12 chữ số, không có khoảng trắng" autoComplete="off" /></Field>
            </div>
            <Field label="Email"><input name="email" type="email" maxLength={100} autoComplete="off" /></Field>
            <div className="field-row">
                <Field label="Số CCCD"><input name="citizenId" inputMode="numeric" pattern="[0-9]{12}" title="12 chữ số, không có khoảng trắng" autoComplete="off" /></Field>
                <Field label="Ngày cấp"><input name="citizenIdIssueDate" type="date" max={today()} /></Field>
            </div>
            <Field label="Nơi cấp"><input name="citizenIdIssuePlace" maxLength={100} autoComplete="off" /></Field>
            <Field label="Mã số thuế" hint="10 chữ số, hoặc chính là số CCCD nếu đã dùng số định danh.">
                <input name="taxCode" inputMode="numeric" pattern="[0-9]{10}|[0-9]{12}" title="10 hoặc 12 chữ số, không có khoảng trắng" autoComplete="off" />
            </Field>
            <div className="field-row">
                <Field label="Ngân hàng"><input name="bankName" maxLength={100} autoComplete="off" /></Field>
                <Field label="Số tài khoản"><input name="bankAccountNumber" pattern="[0-9A-Za-z]{3,30}" title="3–30 chữ số hoặc chữ cái, không có khoảng trắng" autoComplete="off" /></Field>
            </div>
            <Field label="Tên chủ tài khoản"><input name="bankAccountHolder" maxLength={100} autoComplete="off" /></Field>
            <Field label="Lời nhắn (không bắt buộc)" hint="Thông tin khác cần sửa, như người phụ thuộc, thì ghi ở đây"><input name="note" maxLength={300} /></Field>
        </Panel>
    );
}

/** Các yêu cầu đã gửi. Không có yêu cầu nào thì không hiện gì. */
export function MyProfileRequests() {
    // staleTime 0: nhân sự có thể vừa duyệt
    const query = useQuery({ queryKey: ["me", "profile-requests"], queryFn: getMyProfileRequests, staleTime: 0 });
    const [withdrawing, setWithdrawing] = useState(null);
    const queryClient = useQueryClient();
    const toast = useToast();
    if (query.data && !query.data.length) return null;

    const columns = [
        { label: "Gửi lúc", minor: true, cell: (r) => formatDateTime(r.createdAt) },
        { label: "Thông tin mới", cell: (r) => r.changes.map((c) => <div key={c.field}>{PROFILE_FIELD_LABELS[c.field]}: <strong>{profileValue(c.field, c.requested)}</strong></div>) },
        { label: "Tình trạng", cell: (r) => <><RequestTag status={r.status} labels={REQUEST_LABELS} />{r.decisionNote && <span className="muted"> {r.decisionNote}</span>}</> },
        { label: "Rút lại", cell: (r) => r.status === "PENDING" && <button type="button" className="button button-small" onClick={() => setWithdrawing(r)}>Rút yêu cầu</button> },
    ];
    return (
        <section>
            <h2>Yêu cầu sửa thông tin</h2>
            <Loaded queries={[query]}>
                {(requests) => <Table caption="Yêu cầu sửa thông tin đã gửi" columns={columns} rows={requests} />}
            </Loaded>
            {withdrawing && (
                <Dialog
                    title="Rút yêu cầu sửa thông tin?"
                    submitLabel="Rút yêu cầu"
                    danger
                    onClose={() => setWithdrawing(null)}
                    onSubmit={async () => {
                        await withdrawProfileRequest(withdrawing.id);
                        queryClient.invalidateQueries({ queryKey: ["me", "profile-requests"] });
                        toast("Đã rút yêu cầu");
                    }}
                >
                    <p>Hồ sơ giữ nguyên. Muốn sửa thì phải gửi yêu cầu mới.</p>
                </Dialog>
            )}
        </section>
    );
}
