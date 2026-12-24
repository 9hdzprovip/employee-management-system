import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Calculator } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router";
import { getEmployees } from "../api/employees.js";
import { calculateSalary, getSalaryByMonth } from "../api/salary.js";
import { Dialog } from "../components/Form.jsx";
import { Empty, Figures, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, formatMoney, formatNumber, monthName, nameSortKey, sum } from "../lib/format.js";
import { useMonth } from "../lib/session.jsx";

const money = (value) => formatNumber(value, 0);
const Penalty = ({ value }) => (value ? <span className="bad">−{money(value)}</span> : "0");

export function SalaryPage() {
    const [month] = useMonth();
    const [confirming, setConfirming] = useState(false);
    const [pending, setPending] = useState(false);
    const queryClient = useQueryClient();
    const toast = useToast();
    const query = useQuery({ queryKey: ["salary", month], queryFn: () => getSalaryByMonth(month) });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const rows = query.data ?? [];
    const names = new Map(employeesQuery.data?.map((e) => [e.id, e.name]));
    const name = (r) => names.get(r.employeeId) ?? "Không rõ";

    async function calculate() {
        await calculateSalary(month);
        await queryClient.invalidateQueries({ predicate: (q) => String(q.queryKey[0]).startsWith("salary") });
        toast(`Đã tính lương ${monthName(month)}`);
    }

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

    const columns = [
        { label: "Mã", minor: true, sort: (r) => r.employeeId, cell: (r) => employeeCode(r.employeeId) },
        { label: "Họ tên", sort: (r) => nameSortKey(name(r)), cell: (r) => <strong>{name(r)}</strong> },
        { label: "Lương cơ bản", num: true, minor: true, sort: (r) => r.baseSalary, cell: (r) => money(r.baseSalary) },
        { label: "Tăng ca", num: true, minor: true, sort: (r) => r.overtimeSalary, cell: (r) => money(r.overtimeSalary) },
        { label: "Phạt", num: true, sort: (r) => r.absentPenalty, cell: (r) => <Penalty value={r.absentPenalty} /> },
        { label: "Thực nhận (₫)", num: true, sort: (r) => r.finalSalary, cell: (r) => <strong>{money(r.finalSalary)}</strong> },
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
                    ["Phạt", formatMoney(-sum(rows, "absentPenalty")), sum(rows, "absentPenalty") ? "bad" : undefined],
                ]} />
            )}
            actions={
                <button type="button" className="button button-primary" disabled={pending || !query.data} onClick={() => (rows.length ? setConfirming(true) : calculateFirstTime())}>
                    <Calculator aria-hidden />{rows.length ? "Tính lại lương" : "Tính lương"}
                </button>
            }
        >
            <Loaded queries={[query, employeesQuery]}>
                {() => rows.length ? (
                    <>
                        <Table
                            caption={`Bảng lương ${monthName(month)}`}
                            columns={columns}
                            rows={rows}
                            footer={["", "Tổng cộng", "", money(sum(rows, "overtimeSalary")), <Penalty value={sum(rows, "absentPenalty")} />, money(sum(rows, "finalSalary"))]}
                        />
                        <p className="table-note">Thực nhận = lương cơ bản ÷ 26 × (ngày làm + nghỉ có phép) + tăng ca − phạt + 500.000 ₫ phụ cấp đi lại. Tăng ca 50.000 ₫/giờ, phạt 100.000 ₫/ngày nghỉ không phép.</p>
                    </>
                ) : (
                    <Empty title={`Chưa tính lương ${monthName(month)}`} action={<Link to="/cham-cong">Xem chấm công {monthName(month)}</Link>}>
                        Lương được tính từ chấm công của tháng và lương cơ bản hiện tại của từng người.
                    </Empty>
                )}
            </Loaded>
            {confirming && (
                <Dialog title={`Tính lại lương ${monthName(month)}?`} submitLabel="Tính lại lương" onClose={() => setConfirming(false)} onSubmit={calculate}>
                    <p>Bảng lương hiện có được thay bằng kết quả mới, theo chấm công và lương cơ bản hiện tại. Nếu lương cơ bản đã đổi sau tháng này, số tiền sẽ khác.</p>
                </Dialog>
            )}
        </Page>
    );
}
