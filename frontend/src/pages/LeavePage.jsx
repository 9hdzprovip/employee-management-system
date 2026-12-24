import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { getEmployees } from "../api/employees.js";
import { cancelLeave, decideLeave, getLeave, getLeaveBalances, setLeaveAllowance } from "../api/leave.js";
import { Field, Panel } from "../components/Form.jsx";
import { LeavePanel, LeaveTable } from "../components/LeaveRequests.jsx";
import { OtherYears } from "../components/OtherYears.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { YearPicker, yearOf } from "../components/YearPicker.jsx";
import { employeeCode, nameSortKey, today } from "../lib/format.js";
import { useUser } from "../lib/session.jsx";
import { WAITING } from "../lib/waiting.js";

function AllowancePanel({ balance, name, onClose, onSaved }) {
    return (
        <Panel
            title={name}
            submitLabel="Lưu số phép"
            onClose={onClose}
            onSubmit={async ({ days }) => {
                await setLeaveAllowance({ employeeId: balance.employeeId, year: balance.year, days: days === "" ? null : Number(days) });
                onSaved(`Đã lưu số phép năm ${balance.year} của ${name}`);
            }}
        >
            <Field label={`Số ngày phép năm ${balance.year}`} hint="Để trống thì hệ thống tự tính theo số tháng làm việc và thâm niên">
                <input name="days" type="number" min="0" max="60" step="1" defaultValue={balance.custom ? balance.allowance : ""} placeholder={balance.custom ? undefined : `Tự tính: ${balance.allowance}`} />
            </Field>
            <p className="muted">Đặt riêng khi công việc nặng nhọc được 14 hoặc 16 ngày, hoặc khi công ty cho chuyển phép năm trước sang.</p>
        </Panel>
    );
}

export function LeavePage() {
    const user = useUser();
    const [year, setYear] = useState(() => yearOf(today()));
    const [showBalances, setShowBalances] = useState(false);
    // Mã đơn, hoặc mã nhân viên khi đang xem số phép
    const [open, setOpen] = useState(null);
    // staleTime 0: trưởng phòng có thể vừa duyệt, và xác nhận chấm công cũng làm đổi số phép
    const requestsQuery = useQuery({ queryKey: ["leave", year], queryFn: () => getLeave(year), staleTime: 0 });
    const balancesQuery = useQuery({ queryKey: ["leave", "balances", year], queryFn: () => getLeaveBalances(year), staleTime: 0, enabled: showBalances });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const queryClient = useQueryClient();
    const toast = useToast();
    const names = new Map(employeesQuery.data?.map((e) => [e.id, e.name]));
    const nameOf = (b) => names.get(b.employeeId) ?? "Không rõ";
    const request = !showBalances && requestsQuery.data?.find((r) => r.id === open);
    const balance = showBalances && balancesQuery.data?.find((b) => b.employeeId === open);

    function finish(message) {
        for (const key of ["leave", "team", "me", "attendance"]) queryClient.invalidateQueries({ queryKey: [key] });
        toast(message);
        setOpen(null);
    }

    const balanceColumns = [
        { label: "Mã", minor: true, sort: (b) => b.employeeId, cell: (b) => employeeCode(b.employeeId) },
        { label: "Họ tên", sort: (b) => nameSortKey(nameOf(b)), cell: (b) => <button type="button" className="row-link" onClick={() => setOpen(b.employeeId)}>{nameOf(b)}</button> },
        { label: "Được hưởng", num: true, sort: (b) => b.allowance, cell: (b) => <>{b.allowance}{b.custom && <span className="muted"> (đặt riêng)</span>}</> },
        { label: "Đã dùng", num: true, sort: (b) => b.used, cell: (b) => b.used },
        { label: "Chờ duyệt", num: true, minor: true, sort: (b) => b.pending, cell: (b) => b.pending },
        { label: "Còn lại", num: true, sort: (b) => b.remaining, cell: (b) => <strong className={b.remaining < 0 ? "bad" : undefined}>{b.remaining}</strong> },
    ];

    return (
        <Page
            title="Nghỉ phép"
            picker={<YearPicker year={year} onChange={(next) => { setOpen(null); setYear(next); }} />}
            actions={<button type="button" className="button" onClick={() => { setOpen(null); setShowBalances(!showBalances); }}>{showBalances ? "Xem các đơn" : "Xem số phép từng người"}</button>}
            panel={request ? (
                <LeavePanel
                    key={`request-${open}`}
                    request={request}
                    own={request.employeeId === user.employeeId}
                    onClose={() => setOpen(null)}
                    onDecide={async (decision) => {
                        await decideLeave(open, decision);
                        finish(`${decision.approve ? "Đã duyệt" : "Đã từ chối"} đơn của ${request.employeeName}`);
                    }}
                    onCancel={async (note) => {
                        await cancelLeave(open, note);
                        finish(`Đã thu hồi đơn của ${request.employeeName}`);
                    }}
                />
            ) : balance && (
                <AllowancePanel key={`balance-${open}`} balance={balance} name={nameOf(balance)} onClose={() => setOpen(null)} onSaved={finish} />
            )}
        >
            {showBalances ? (
                <Loaded queries={[balancesQuery, employeesQuery]}>
                    {(balances) => balances.length ? (
                        <>
                            <Table caption={`Số phép năm ${year}`} columns={balanceColumns} rows={balances} rowKey={(b) => b.employeeId} selected={open} />
                            <p className="table-note">Một năm 12 ngày, cứ đủ 5 năm làm việc thêm một ngày, làm chưa đủ năm thì tính theo số tháng. Bấm vào tên để đặt số khác.</p>
                        </>
                    ) : <Empty title={`Không có ai làm việc trong năm ${year}`}>Chọn năm khác để xem.</Empty>}
                </Loaded>
            ) : (
                <>
                    <OtherYears waiting={WAITING.leave} year={year} onChange={(next) => { setOpen(null); setYear(next); }} />
                    <Loaded queries={[requestsQuery]}>
                        {(requests) => <LeaveTable requests={requests} year={year} selected={open} onOpen={setOpen} />}
                    </Loaded>
                </>
            )}
        </Page>
    );
}
