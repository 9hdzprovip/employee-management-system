import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { useState } from "react";
import { getMyOvertime, submitOvertime, withdrawOvertime } from "../api/overtime.js";
import { Dialog, Field, Panel } from "../components/Form.jsx";
import { countedText, hoursText } from "../components/OvertimeRequests.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { RequestState } from "../components/RequestPanel.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { YearPicker, yearOf } from "../components/YearPicker.jsx";
import { formatDay, formatNumber, sum, today } from "../lib/format.js";

export function MyOvertimePage() {
    const [year, setYear] = useState(() => yearOf(today()));
    const [sending, setSending] = useState(false);
    const [withdrawing, setWithdrawing] = useState(null);
    // staleTime 0: đơn có thể vừa được người khác duyệt
    const query = useQuery({ queryKey: ["me", "overtime", year], queryFn: () => getMyOvertime(year), staleTime: 0 });
    const queryClient = useQueryClient();
    const toast = useToast();
    const hoursOf = (status) => hoursText(sum(query.data.filter((r) => r.status === status), "hours"));

    function refresh(message) {
        for (const key of ["me", "team", "overtime", "attendance"]) queryClient.invalidateQueries({ queryKey: [key] });
        toast(message);
    }

    // Đơn đã duyệt chỉ tự rút được khi chưa đến ngày tăng ca
    const canWithdraw = (r) => r.status === "PENDING" || (r.status === "APPROVED" && r.workDate > today());
    const columns = [
        { label: "Ngày", cell: (r) => formatDay(r.workDate) },
        { label: "Số giờ", num: true, cell: (r) => formatNumber(r.hours) },
        { label: "Được tính", num: true, cell: countedText },
        { label: "Lý do", minor: true, cell: (r) => r.reason },
        { label: "Tình trạng", cell: (r) => <><RequestState request={r} />{r.decisionNote && <span className="muted">: {r.decisionNote}</span>}</> },
        { label: "Rút đơn", cell: (r) => canWithdraw(r) && <button type="button" className="button button-small" aria-label={`Rút đơn tăng ca ${formatDay(r.workDate)}`} onClick={() => setWithdrawing(r)}>Rút đơn</button> },
    ];

    return (
        <Page
            title="Tăng ca của tôi"
            picker={<YearPicker year={year} onChange={setYear} />}
            summary={query.data && <Figures items={[["Đã duyệt", hoursOf("APPROVED")], ["Chờ duyệt", hoursOf("PENDING")]]} />}
            actions={<button type="button" className="button button-primary" onClick={() => setSending(true)}><Plus aria-hidden />Xin tăng ca</button>}
            panel={sending && (
                <Panel
                    title="Xin tăng ca"
                    submitLabel="Gửi đơn"
                    pendingLabel="Đang gửi…"
                    onClose={() => setSending(false)}
                    onSubmit={async ({ workDate, hours, reason }) => {
                        const sent = await submitOvertime({ workDate, hours: Number(hours), reason });
                        refresh(`Đã gửi đơn tăng ca ${hoursText(sent.hours)}`);
                        setSending(false);
                        setYear(yearOf(sent.workDate));
                    }}
                >
                    <div className="field-row">
                        <Field label="Ngày"><input name="workDate" type="date" required defaultValue={today()} /></Field>
                        <Field label="Số giờ"><input name="hours" type="number" min="0.5" max="12" step="0.5" required /></Field>
                    </div>
                    <Field label="Lý do" hint="Trưởng phòng và bộ phận nhân sự đọc được"><input name="reason" maxLength={300} required /></Field>
                    <p className="muted">Chỉ trả tiền cho giờ được duyệt và thực sự có làm: duyệt 3 giờ mà ở lại 2 giờ thì tính 2 giờ. Đơn gửi sau khi đã làm vẫn được, miễn là tháng đó chưa chốt lương.</p>
                </Panel>
            )}
        >
            <Loaded queries={[query]}>
                {(requests) => requests.length ? (
                    <>
                        <Table caption={`Đơn tăng ca năm ${year}`} columns={columns} rows={requests} />
                        <p className="table-note">Cột “Được tính” có số sau khi nhập chấm công và nhân sự kiểm tra xong ngày đó.</p>
                    </>
                ) : (
                    <Empty title={`Chưa có đơn tăng ca năm ${year}`}>Bấm “Xin tăng ca” để gửi đơn cho trưởng phòng.</Empty>
                )}
            </Loaded>
            {withdrawing && (
                <Dialog
                    title={`Rút đơn tăng ca ${formatDay(withdrawing.workDate)}?`}
                    submitLabel="Rút đơn"
                    danger
                    onClose={() => setWithdrawing(null)}
                    onSubmit={async () => {
                        await withdrawOvertime(withdrawing.id);
                        refresh("Đã rút đơn");
                    }}
                >
                    <p>Không có đơn được duyệt thì giờ ở lại ngày này không tự được trả tiền.</p>
                </Dialog>
            )}
        </Page>
    );
}
