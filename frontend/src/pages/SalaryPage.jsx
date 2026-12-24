import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Calculator, Coins, Lock, LockOpen } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router";
import { getEmployees } from "../api/employees.js";
import { getPayrollSettingFor } from "../api/payrollSettings.js";
import { calculateSalary, closePayroll, downloadPayroll, downloadPayslip, getEmployerCosts, getPayrollStatus, getSalaryByMonth, reopenPayroll } from "../api/salary.js";
import { BulkPayItemsPanel } from "../components/BulkPayItemsPanel.jsx";
import { DownloadButton } from "../components/DownloadButton.jsx";
import { Dialog, ViewPanel } from "../components/Form.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { companyCost, EmployerCosts, Money, PayLines, sumLines } from "../components/PayLines.jsx";
import { PayItemsDialog } from "../components/PayItemsDialog.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, formatDateTime, formatMoney, formatNumber, monthName, nameSortKey, sum } from "../lib/format.js";
import { useMonth, useUser } from "../lib/session.jsx";

const money = (value) => formatNumber(value, 0);

/** Cách tính của tháng, ghi dưới bảng */
function Formula({ setting, penalty }) {
    const work = `Thực nhận = lương cơ bản ÷ ${formatNumber(setting.standardWorkDays)} × số ngày được trả lương + tăng ca`;
    const allowances = `${formatNumber(setting.travelAllowance)} ₫ phụ cấp đi lại + phụ cấp và thưởng riêng`;
    if (!setting.statutory) {
        return <p className="table-note">{work}{penalty && " − phạt"} + {allowances} − khấu trừ. Tăng ca {formatNumber(setting.overtimeRate)} ₫/giờ. Ngày nghỉ không phép không được trả lương.</p>;
    }
    return (
        <>
            <p className="table-note">
                {work} + {allowances} − bảo hiểm − thuế − khấu trừ. Tăng ca bằng {formatNumber(setting.weekdayOvertimePercent)}% lương giờ vào ngày thường, {formatNumber(setting.restDayOvertimePercent)}% vào
                ngày nghỉ, {formatNumber(setting.holidayOvertimePercent)}% vào ngày lễ. Ngày nghỉ không phép không được trả lương.
            </p>
            <p className="table-note">
                Không trừ bảo hiểm với hợp đồng thử việc riêng, hợp đồng dưới 1 tháng và người nghỉ không lương từ 14 ngày làm việc trong tháng. Hợp đồng thử việc hoặc dưới 3 tháng
                nộp thuế 10% thay cho biểu lũy tiến. Người chưa có hợp đồng trong hệ thống được tính như hợp đồng dài hạn.
            </p>
            <p className="table-note">
                Tổng chi phí công ty gồm thu nhập trước khi trừ bảo hiểm, thuế và khấu trừ, cộng phần công ty đóng: bảo hiểm 21,5% và kinh phí công đoàn 2%.
            </p>
        </>
    );
}

export function SalaryPage() {
    const [month] = useMonth();
    const user = useUser();
    // "recalculate" | "close" | "reopen"
    const [confirming, setConfirming] = useState(null);
    const [pending, setPending] = useState(false);
    // Mã nhân viên đang xem từng khoản; "bulk": thêm khoản cho nhiều người
    const [open, setOpen] = useState(null);
    const [editingItems, setEditingItems] = useState(false);
    const queryClient = useQueryClient();
    const toast = useToast();
    const query = useQuery({ queryKey: ["salary", month], queryFn: () => getSalaryByMonth(month) });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const statusQuery = useQuery({ queryKey: ["salary-status", month], queryFn: () => getPayrollStatus(month), placeholderData: undefined });
    const costsQuery = useQuery({ queryKey: ["salary-employer-costs", month], queryFn: () => getEmployerCosts(month), placeholderData: undefined });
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

    const penalty = sum(rows, "absentPenalty");
    const opened = rows.find((r) => r.employeeId === open);
    const costsOf = (r) => costsQuery.data?.[r.employeeId] ?? [];
    const total = (...kinds) => rows.reduce((all, r) => all + sumLines(r, ...kinds), 0);
    // Cột chỉ hiện khi trong tháng có người có khoản đó
    const optional = [["Bảo hiểm, thuế", "INSURANCE", "TAX"], ["Phạt", "PENALTY"], ["Khấu trừ", "DEDUCTION"]].filter(([, ...kinds]) => total(...kinds));
    const columns = [
        { label: "Mã", minor: true, sort: (r) => r.employeeId, cell: (r) => employeeCode(r.employeeId) },
        { label: "Họ tên", sort: (r) => nameSortKey(name(r)), cell: (r) => <button type="button" className="row-link" onClick={() => setOpen(r.employeeId)}>{name(r)}</button> },
        { label: "Lương cơ bản", num: true, minor: true, sort: (r) => r.baseSalary, cell: (r) => money(r.baseSalary) },
        { label: "Tăng ca", num: true, minor: true, sort: (r) => r.overtimeSalary, cell: (r) => money(r.overtimeSalary) },
        { label: "Phụ cấp, thưởng", num: true, minor: true, sort: (r) => sumLines(r, "ALLOWANCE", "BONUS"), cell: (r) => money(sumLines(r, "ALLOWANCE", "BONUS")) },
        ...optional.map(([label, ...kinds]) => ({ label, num: true, minor: true, sort: (r) => -sumLines(r, ...kinds), cell: (r) => <Money value={sumLines(r, ...kinds)} bad={label === "Phạt"} /> })),
        { label: "Thực nhận (₫)", num: true, sort: (r) => r.finalSalary, cell: (r) => <strong>{money(r.finalSalary)}</strong> },
        { label: "Phiếu", num: true, cell: (r) => <DownloadButton label={`Tải phiếu lương của ${name(r)}`} load={() => downloadPayslip(r.month, r.employeeId)} /> },
    ];

    const bulkButton = <button type="button" className="button" onClick={() => setOpen("bulk")}><Coins aria-hidden />Thưởng, phụ cấp chung</button>;

    return (
        <Page
            title="Bảng lương"
            monthly
            summary={rows.length > 0 && (
                <Figures items={[
                    ["Quỹ lương", formatMoney(sum(rows, "finalSalary"))],
                    ["Số người", formatNumber(rows.length)],
                    ["Tăng ca", formatMoney(sum(rows, "overtimeSalary"))],
                    ...[["Bảo hiểm", "INSURANCE"], ["Thuế TNCN", "TAX"], ["Phạt", "PENALTY", "bad"]].filter(([, kind]) => total(kind)).map(([label, kind, className]) => [label, formatMoney(-total(kind)), className]),
                    ...(rows.some((r) => costsOf(r).length) ? [["Tổng chi phí công ty", formatMoney(rows.reduce((all, r) => all + companyCost(r, costsOf(r)), 0))]] : []),
                ]} />
            )}
            panel={open === "bulk" && status && !status.closed && employeesQuery.data ? (
                // key: đổi tháng thì form bắt đầu lại với tháng mới
                <BulkPayItemsPanel key={month} month={month} employees={employeesQuery.data} calculated={rows.length > 0} onClose={() => setOpen(null)} />
            ) : opened && (
                <ViewPanel key={open} title={name(opened)} onClose={() => setOpen(null)}>
                    <PayLines salary={opened} />
                    <EmployerCosts salary={opened} costs={costsOf(opened)} />
                    <button type="button" className="button" onClick={() => setEditingItems(true)}><Coins aria-hidden />Phụ cấp, thưởng, khấu trừ</button>
                    {status && !status.closed && <p className="muted">Sửa các khoản này xong thì bấm Tính lại lương.</p>}
                </ViewPanel>
            )}
            actions={status && !query.isPlaceholderData && (
                rows.length ? (
                    <>
                        <DownloadButton load={() => downloadPayroll(month)}>Tải Excel</DownloadButton>
                        {!status.closed && bulkButton}
                        {!status.closed && (
                            <>
                                <button type="button" className="button" onClick={() => setConfirming("recalculate")}><Calculator aria-hidden />Tính lại lương</button>
                                <button type="button" className="button button-primary" onClick={() => setConfirming("close")}><Lock aria-hidden />Chốt lương</button>
                            </>
                        )}
                    </>
                ) : !status.closed && (
                    <>
                        {bulkButton}
                        <button type="button" className="button button-primary" disabled={pending || !query.data} onClick={calculateFirstTime}><Calculator aria-hidden />Tính lương</button>
                    </>
                )
            )}
        >
            <Loaded queries={[query, employeesQuery, statusQuery, costsQuery]}>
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
                            selected={open}
                            footer={["", "Tổng cộng", "", money(sum(rows, "overtimeSalary")), money(total("ALLOWANCE", "BONUS")), ...optional.map(([label, ...kinds]) => <Money key={label} value={total(...kinds)} bad={label === "Phạt"} />), money(sum(rows, "finalSalary"))]}
                        />
                        {setting && <Formula setting={setting} penalty={penalty > 0} />}
                    </>
                ) : (
                    <Empty title={`Chưa tính lương ${monthName(month)}`} action={<Link to="/cham-cong">Xem chấm công {monthName(month)}</Link>}>
                        Lương được tính từ chấm công của tháng, lương cơ bản và cấu hình lương áp dụng cho tháng đó.
                    </Empty>
                )}
            </Loaded>
            {editingItems && opened && (
                <PayItemsDialog employee={{ id: opened.employeeId, name: name(opened) }} month={month} onClose={() => setEditingItems(false)} />
            )}
            {confirming === "recalculate" && (
                <Dialog title={`Tính lại lương ${monthName(month)}?`} submitLabel="Tính lại lương" onClose={() => setConfirming(null)} onSubmit={calculate}>
                    <p>Bảng lương hiện có được thay bằng kết quả mới, theo chấm công mới nhất, lương cơ bản, phụ cấp, hợp đồng, người phụ thuộc và cấu hình lương áp dụng cho tháng này.</p>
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
