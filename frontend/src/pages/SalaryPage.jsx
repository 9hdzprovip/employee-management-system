import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Calculator, Lock, LockOpen } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router";
import { getEmployees } from "../api/employees.js";
import { getPayrollSettingFor } from "../api/payrollSettings.js";
import { calculateSalary, closePayroll, downloadPayroll, downloadPayslip, getPayrollStatus, getSalaryByMonth, reopenPayroll } from "../api/salary.js";
import { DownloadButton } from "../components/DownloadButton.jsx";
import { Dialog } from "../components/Form.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, formatDateTime, formatMoney, formatNumber, monthName, nameSortKey, sum } from "../lib/format.js";
import { useMonth, useUser } from "../lib/session.jsx";

const money = (value) => formatNumber(value, 0);
const Penalty = ({ value }) => (value ? <span className="bad">−{money(value)}</span> : "0");

export function SalaryPage() {
    const [month] = useMonth();
    const user = useUser();
    // "recalculate" | "close" | "reopen"
    const [confirming, setConfirming] = useState(null);
    const [pending, setPending] = useState(false);
    const queryClient = useQueryClient();
    const toast = useToast();
    const query = useQuery({ queryKey: ["salary", month], queryFn: () => getSalaryByMonth(month) });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const statusQuery = useQuery({ queryKey: ["salary-status", month], queryFn: () => getPayrollStatus(month), placeholderData: undefined });
    const settingQuery = useQuery({ queryKey: ["payroll-settings", month], queryFn: () => getPayrollSettingFor(month), placeholderData: undefined });
    const status = statusQuery.data;
    const setting = settingQuery.data;
    const rows = query.data ?? [];
    const names = new Map(employeesQuery.data?.map((e) => [e.id, e.name]));
    const name = (r) => names.get(r.employeeId) ?? "Không rõ";

    async function run(action, message) {
        try {
            await action(month);
            toast(message);
        } finally {
            // Cả bảng lương, tổng quỹ lương và trạng thái chốt; khi lỗi cũng tải lại vì có thể người khác vừa sửa
            await queryClient.invalidateQueries({ predicate: (q) => String(q.queryKey[0]).startsWith("salary") });
        }
    }

    const calculate = () => run(calculateSalary, `Đã tính lương ${monthName(month)}`);

    async function calculateFirstTime() {
        setPending(true);
        try {
            await calculate();
        } catch (e) {
            toast(e.message, "error");
        } finally {
            setPending(false);
        }
    }

    // Chỉ các tháng cũ còn tiền phạt
    const penalty = sum(rows, "absentPenalty");
    const columns = [
        { label: "Mã", minor: true, sort: (r) => r.employeeId, cell: (r) => employeeCode(r.employeeId) },
        { label: "Họ tên", sort: (r) => nameSortKey(name(r)), cell: (r) => <strong>{name(r)}</strong> },
        { label: "Lương cơ bản", num: true, minor: true, sort: (r) => r.baseSalary, cell: (r) => money(r.baseSalary) },
        { label: "Tăng ca", num: true, minor: true, sort: (r) => r.overtimeSalary, cell: (r) => money(r.overtimeSalary) },
        ...(penalty ? [{ label: "Phạt", num: true, sort: (r) => r.absentPenalty, cell: (r) => <Penalty value={r.absentPenalty} /> }] : []),
        { label: "Thực nhận (₫)", num: true, sort: (r) => r.finalSalary, cell: (r) => <strong>{money(r.finalSalary)}</strong> },
        { label: "Phiếu", num: true, cell: (r) => <DownloadButton label={`Tải phiếu lương của ${name(r)}`} load={() => downloadPayslip(r.month, r.employeeId)} /> },
    ];

    return (
        <Page
            title="Bảng lương"
            monthly
            summary={rows.length > 0 && (
                <Figures items={[
                    ["Quỹ lương", formatMoney(sum(rows, "finalSalary"))],
                    ["Số người", formatNumber(rows.length)],
                    ["Tăng ca", formatMoney(sum(rows, "overtimeSalary"))],
                    ...(penalty ? [["Phạt", formatMoney(-penalty), "bad"]] : []),
                ]} />
            )}
            actions={status && !query.isPlaceholderData && (
                rows.length ? (
                    <>
                        <DownloadButton load={() => downloadPayroll(month)}>Tải Excel</DownloadButton>
                        {!status.closed && (
                            <>
                                <button type="button" className="button" onClick={() => setConfirming("recalculate")}><Calculator aria-hidden />Tính lại lương</button>
                                <button type="button" className="button button-primary" onClick={() => setConfirming("close")}><Lock aria-hidden />Chốt lương</button>
                            </>
                        )}
                    </>
                ) : !status.closed && (
                    <button type="button" className="button button-primary" disabled={pending || !query.data} onClick={calculateFirstTime}><Calculator aria-hidden />Tính lương</button>
                )
            )}
        >
            <Loaded queries={[query, employeesQuery, statusQuery]}>
                {() => rows.length ? (
                    <>
                        {status?.closed && (
                            <div className="notice closed">
                                <Lock aria-hidden />
                                <span>Đã chốt bởi <strong>{status.closedBy}</strong> lúc {formatDateTime(status.closedAt)}. Chấm công và lương của tháng này không đổi được nữa.</span>
                                {user.role === "ADMIN" && <button type="button" className="button button-text" onClick={() => setConfirming("reopen")}><LockOpen aria-hidden />Mở lại</button>}
                            </div>
                        )}
                        <Table
                            caption={`Bảng lương ${monthName(month)}`}
                            columns={columns}
                            rows={rows}
                            footer={["", "Tổng cộng", "", money(sum(rows, "overtimeSalary")), ...(penalty ? [<Penalty key="penalty" value={penalty} />] : []), money(sum(rows, "finalSalary"))]}
                        />
                        {setting && <p className="table-note">Thực nhận = lương cơ bản ÷ {formatNumber(setting.standardWorkDays)} × (ngày làm + nghỉ có phép) + tăng ca{penalty > 0 && " − phạt"} + {formatNumber(setting.travelAllowance)} ₫ phụ cấp đi lại. Tăng ca {formatNumber(setting.overtimeRate)} ₫/giờ. Ngày nghỉ không phép không được trả lương.</p>}
                    </>
                ) : (
                    <Empty title={`Chưa tính lương ${monthName(month)}`} action={<Link to="/cham-cong">Xem chấm công {monthName(month)}</Link>}>
                        Lương được tính từ chấm công của tháng, lương cơ bản và cấu hình lương áp dụng cho tháng đó.
                    </Empty>
                )}
            </Loaded>
            {confirming === "recalculate" && (
                <Dialog title={`Tính lại lương ${monthName(month)}?`} submitLabel="Tính lại lương" onClose={() => setConfirming(null)} onSubmit={calculate}>
                    <p>Bảng lương hiện có được thay bằng kết quả mới, theo chấm công mới nhất, lương cơ bản và cấu hình lương áp dụng cho tháng này.</p>
                </Dialog>
            )}
            {confirming === "close" && (
                <Dialog
                    title={`Chốt lương ${monthName(month)}?`}
                    submitLabel="Chốt lương"
                    onClose={() => setConfirming(null)}
                    onSubmit={() => run((m) => closePayroll(m, sum(rows, "finalSalary")), `Đã chốt lương ${monthName(month)}`)}
                >
                    <p>Tổng quỹ lương là <strong>{formatMoney(sum(rows, "finalSalary"))}</strong> cho {rows.length} người.</p>
                    <p>Sau khi chốt, không tính lại lương hay nhập lại chấm công của tháng này được nữa. Chỉ quản trị viên mở lại được.</p>
                </Dialog>
            )}
            {confirming === "reopen" && (
                <Dialog
                    title={`Mở lại bảng lương ${monthName(month)}?`}
                    submitLabel="Mở lại"
                    danger
                    onClose={() => setConfirming(null)}
                    onSubmit={() => run(reopenPayroll, `Đã mở lại bảng lương ${monthName(month)}`)}
                >
                    <p>Chấm công và lương của tháng này sẽ sửa được, dù có thể đã trả lương. Nhớ chốt lại sau khi sửa xong.</p>
                </Dialog>
            )}
        </Page>
    );
}
