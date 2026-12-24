import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { useState } from "react";
import { getMyLeave, submitLeave, withdrawLeave } from "../api/leave.js";
import { Dialog, Field, Panel } from "../components/Form.jsx";
import { leaveRange } from "../components/LeaveRequests.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { RequestState } from "../components/RequestPanel.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { YearPicker, yearOf } from "../components/YearPicker.jsx";
import { today } from "../lib/format.js";

function RequestPanel({ onClose, onSent }) {
    const [from, setFrom] = useState("");
    return (
        <Panel
            title="Xin nghỉ phép"
            submitLabel="Gửi đơn"
            pendingLabel="Đang gửi…"
            onClose={onClose}
            onSubmit={async ({ fromDate, toDate, reason }) => onSent(await submitLeave({ fromDate, toDate, reason }))}
        >
            <div className="field-row">
                <Field label="Từ ngày"><input name="fromDate" type="date" required value={from} onChange={(e) => setFrom(e.target.value)} /></Field>
                <Field label="Đến hết ngày"><input name="toDate" type="date" required min={from || undefined} /></Field>
            </div>
            <Field label="Lý do" hint="Trưởng phòng và bộ phận nhân sự đọc được"><input name="reason" maxLength={300} required /></Field>
            <p className="muted">Nghỉ một ngày thì chọn hai ngày giống nhau. Ngày lễ và ngày nghỉ trong tuần không bị trừ phép.</p>
        </Panel>
    );
}

export function MyLeavePage() {
    const [year, setYear] = useState(() => yearOf(today()));
    const [sending, setSending] = useState(false);
    const [withdrawing, setWithdrawing] = useState(null);
    // staleTime 0: đơn có thể vừa được người khác duyệt
    const query = useQuery({ queryKey: ["me", "leave", year], queryFn: () => getMyLeave(year), staleTime: 0 });
    const queryClient = useQueryClient();
    const toast = useToast();
    const balance = query.data?.balance;

    function refresh(message) {
        for (const key of ["me", "team", "leave", "attendance"]) queryClient.invalidateQueries({ queryKey: [key] });
        toast(message);
    }

    // Đơn đã duyệt chỉ tự rút được khi chưa đến ngày nghỉ
    const canWithdraw = (r) => r.status === "PENDING" || (r.status === "APPROVED" && r.fromDate > today());
    const columns = [
        { label: "Ngày nghỉ", cell: leaveRange },
        { label: "Số ngày", num: true, cell: (r) => r.days },
        { label: "Lý do", minor: true, cell: (r) => r.reason },
        { label: "Tình trạng", cell: (r) => <><RequestState request={r} />{r.decisionNote && <span className="muted">: {r.decisionNote}</span>}</> },
        { label: "Rút đơn", cell: (r) => canWithdraw(r) && <button type="button" className="button button-small" aria-label={`Rút đơn nghỉ ${leaveRange(r)}`} onClick={() => setWithdrawing(r)}>Rút đơn</button> },
    ];

    return (
        <Page
            title="Nghỉ phép của tôi"
            picker={<YearPicker year={year} onChange={setYear} />}
            summary={balance && (
                <Figures items={[
                    ["Được hưởng", `${balance.allowance} ngày`],
                    ["Đã dùng", `${balance.used} ngày`],
                    ["Chờ duyệt", `${balance.pending} ngày`],
                    ["Còn lại", `${balance.remaining} ngày`, balance.remaining < 0 ? "bad" : undefined],
                ]} />
            )}
            actions={<button type="button" className="button button-primary" onClick={() => setSending(true)}><Plus aria-hidden />Xin nghỉ phép</button>}
            panel={sending && (
                <RequestPanel
                    onClose={() => setSending(false)}
                    onSent={(sent) => {
                        refresh(`Đã gửi đơn nghỉ ${sent.days} ngày phép`);
                        setSending(false);
                        setYear(yearOf(sent.fromDate));
                    }}
                />
            )}
        >
            <Loaded queries={[query]}>
                {({ requests }) => requests.length ? (
                    <Table caption={`Đơn nghỉ phép năm ${year}`} columns={columns} rows={requests} />
                ) : (
                    <Empty title={`Chưa có đơn nghỉ phép năm ${year}`}>Bấm “Xin nghỉ phép” để gửi đơn cho trưởng phòng.</Empty>
                )}
            </Loaded>
            {withdrawing && (
                <Dialog
                    title={`Rút đơn nghỉ ${leaveRange(withdrawing)}?`}
                    submitLabel="Rút đơn"
                    danger
                    onClose={() => setWithdrawing(null)}
                    onSubmit={async () => {
                        await withdrawLeave(withdrawing.id);
                        refresh("Đã rút đơn");
                    }}
                >
                    <p>{withdrawing.status === "APPROVED" ? "Đơn đã được duyệt. Rút đơn thì số phép được trả lại." : "Muốn nghỉ thì phải gửi đơn mới."}</p>
                </Dialog>
            )}
        </Page>
    );
}
