import { useQueries, useQuery } from "@tanstack/react-query";
import { CircleCheck, CircleDashed, TriangleAlert } from "lucide-react";
import { Link } from "react-router";
import { getAttendanceByMonth, getAttendanceReview } from "../api/attendance.js";
import { getExpiringContracts, getTerminatedContracts } from "../api/contracts.js";
import { getEmployees } from "../api/employees.js";
import { getLeave } from "../api/leave.js";
import { getOvertime } from "../api/overtime.js";
import { getWaitingProfileRequests } from "../api/profileRequests.js";
import { getPayrollStatus, getSalaryByMonth } from "../api/salary.js";
import { getTotalSalary } from "../api/stats.js";
import { Figures, Loaded, Page } from "../components/Page.jsx";
import { daysUntil, formatDateTime, formatMoney, formatMoneyShort, formatNumber, isEmployedIn, isWorking, monthName, shiftMonth, sum, today, toMonth } from "../lib/format.js";
import { useMonth } from "../lib/session.jsx";

const STATE_ICONS = { done: CircleCheck, todo: CircleDashed, warning: TriangleAlert, overdue: TriangleAlert };

const listNames = (people) => people.slice(0, 3).map((e) => e.name).join(", ") + (people.length > 3 ? ` và ${people.length - 3} người khác` : "");

function Step({ state, title, children, to, action }) {
    const Icon = STATE_ICONS[state];
    return (
        <li className={`step step-${state}`}>
            <Icon aria-hidden />
            <div><strong>{title}</strong><p>{children}</p></div>
            {to && <Link to={to}>{action}</Link>}
        </li>
    );
}

/** Ba việc phải xong mỗi tháng, theo thứ tự: nhập chấm công, tính lương, chốt lương */
function MonthlySteps({ month, employees, attendance, review, salary, status }) {
    const recorded = new Set(attendance.map((r) => r.employeeId));
    const paid = new Set(salary.map((r) => r.employeeId));
    const missing = employees.filter((e) => isEmployedIn(e, month) && !recorded.has(e.id));
    const outdated = salary.length > 0 && (recorded.size !== paid.size || [...recorded].some((id) => !paid.has(id)));
    const issues = review.issues.length;

    return (
        <ol className="progress" aria-label={`Việc của ${monthName(month)}`}>
            {!attendance.length ? (
                <Step state="todo" title="Chưa nhập chấm công" to="/cham-cong" action="Nhập chấm công">Nhập file {monthName(month)} của máy chấm công hoặc file Excel để bắt đầu.</Step>
            ) : issues ? (
                <Step state="warning" title={`${issues} ngày công cần kiểm tra`} to="/cham-cong" action="Kiểm tra">Phải xử lý xong thì mới chốt được lương.{missing.length > 0 && ` Còn thiếu chấm công của ${missing.length} người.`}</Step>
            ) : missing.length ? (
                <Step state="warning" title={`Thiếu chấm công của ${missing.length} người`} to="/cham-cong" action="Xem chấm công">{listNames(missing)}.</Step>
            ) : (
                <Step state="done" title="Đã nhập chấm công" to="/cham-cong" action="Xem chấm công">Đủ {attendance.length} người.</Step>
            )}
            {!salary.length ? (
                <Step state="todo" title="Chưa tính lương" to={attendance.length > 0 && "/luong"} action="Tính lương">{attendance.length ? "Chấm công đã có, có thể tính lương." : "Cần có chấm công trước."}</Step>
            ) : outdated ? (
                <Step state="warning" title="Bảng lương đã cũ" to="/luong" action="Tính lại lương">Danh sách chấm công đã thay đổi sau lần tính lương gần nhất.</Step>
            ) : (
                <Step state="done" title="Đã tính lương" to="/luong" action="Xem bảng lương">Cho {salary.length} người.</Step>
            )}
            {status.closed ? (
                <Step state="done" title="Đã chốt lương">{status.closedBy} chốt lúc {formatDateTime(status.closedAt)}.</Step>
            ) : (
                <Step state="todo" title="Chưa chốt lương" to={salary.length > 0 && !outdated && !issues && "/luong"} action="Chốt lương">Chốt sau khi kiểm tra xong, để số liệu không bị đổi nữa.</Step>
            )}
        </ol>
    );
}

/** Người đang làm cần ký hợp đồng mới. Không phụ thuộc tháng đang xem. */
function contractTask(expiring, terminated, names) {
    const contracts = [...expiring, ...terminated];
    const overdue = expiring.filter((c) => daysUntil(c.endDate) < 0).length;
    const soon = expiring.length - overdue;
    const uncovered = terminated.some((c) => daysUntil(c.terminatedOn) < 0);
    return {
        title: [overdue && `${overdue} hợp đồng đã quá hạn`, soon && `${soon} hợp đồng sắp hết hạn`, terminated.length && `${terminated.length} hợp đồng chấm dứt mà chưa ký mới`].filter(Boolean).join(", "),
        state: overdue || uncovered ? "overdue" : "warning",
        to: "/hop-dong?loc=can-ky",
        action: "Xem hợp đồng",
        people: contracts.map((c) => names.get(c.employeeId) ?? "Không rõ"),
    };
}

/** Đơn chờ duyệt trong năm nay. kind: "nghỉ phép" hoặc "tăng ca" */
function requestTask(kind, requests, to) {
    const pending = requests.filter((r) => r.status === "PENDING");
    return { title: `${pending.length} đơn ${kind} chờ duyệt`, to, action: "Xem đơn", people: pending.map((r) => r.employeeName) };
}

/** Việc cần xử lý ngoài ba bước của tháng. Không có việc nào thì không hiện gì. */
function Tasks({ tasks }) {
    const open = tasks.filter((t) => t.people.length);
    if (!open.length) return null;
    return (
        <section>
            <h2>Cần xử lý</h2>
            <ul className="steps">
                {open.map((t) => (
                    <Step key={t.to} state={t.state ?? "warning"} title={t.title} to={t.to} action={t.action}>
                        {listNames([...new Set(t.people)].map((name) => ({ name })))}.
                    </Step>
                ))}
            </ul>
        </section>
    );
}

/** "Tăng 12,4 tr (3,2%)". Tăng hay giảm quỹ lương không phải là tốt hay xấu, nên không tô màu */
function changeText(total, previous) {
    const change = total - previous;
    if (!change) return "Không đổi";
    return `${change > 0 ? "Tăng" : "Giảm"} ${formatMoneyShort(Math.abs(change))} (${formatNumber((Math.abs(change) / previous) * 100, 1)}%)`;
}

/** Quỹ lương cả năm; bấm vào một tháng để chuyển sang tháng đó */
function YearStrip({ month }) {
    const [, setMonth] = useMonth();
    const year = month.slice(0, 4);
    const months = Array.from({ length: 12 }, (_, i) => toMonth(year, i + 1));
    const totals = useQueries({ queries: months.map((m) => ({ queryKey: ["salary-total", m], queryFn: () => getTotalSalary(m), placeholderData: undefined })) });
    const max = Math.max(1, ...totals.map((t) => t.data ?? 0));

    return (
        <section className="year">
            <h2>Quỹ lương năm {year}</h2>
            <div className="year-strip">
                {months.map((m, i) => {
                    const total = totals[i].data ?? 0;
                    return (
                        <button
                            key={m}
                            type="button"
                            title={total ? formatMoney(total) : "Chưa tính lương"}
                            aria-label={`Tháng ${i + 1}: ${total ? formatMoney(total) : "chưa tính lương"}`}
                            aria-pressed={m === month}
                            onClick={() => setMonth(m)}
                        >
                            <span className="year-plot" style={{ "--share": total / max }}>
                                {total > 0 && <span className="year-value">{formatMoneyShort(total)}</span>}
                                <span className="year-bar" />
                            </span>
                            <span className="year-month">{i + 1}</span>
                        </button>
                    );
                })}
            </div>
        </section>
    );
}

const MAX_RANKED = 5;

/** Danh sách xếp hạng có thanh độ dài. rows: [{ key, label, value, text }], đã sắp giảm dần */
function Ranking({ title, rows, empty, tone, hiddenLabel = "người" }) {
    const hidden = rows.length - MAX_RANKED;
    const max = Math.max(1, ...rows.map((r) => r.value));
    return (
        <section>
            <h2>{title}</h2>
            {rows.length ? (
                <ol className={tone ? `ranking ranking-${tone}` : "ranking"}>
                    {rows.slice(0, MAX_RANKED).map((r) => (
                        <li key={r.key}>
                            <span>{r.label}</span>
                            <span className="ranking-track"><span style={{ width: `${(r.value / max) * 100}%` }} /></span>
                            <span className="num">{r.text}</span>
                        </li>
                    ))}
                </ol>
            ) : <p className="muted">{empty}</p>}
            {hidden > 0 && <p className="muted">và {hidden} {hiddenLabel} khác</p>}
        </section>
    );
}

export function OverviewPage() {
    const [month] = useMonth();
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const attendanceQuery = useQuery({ queryKey: ["attendance", month], queryFn: () => getAttendanceByMonth(month) });
    const reviewQuery = useQuery({ queryKey: ["attendance", month, "review"], queryFn: () => getAttendanceReview(month) });
    const salaryQuery = useQuery({ queryKey: ["salary", month], queryFn: () => getSalaryByMonth(month) });

    const statusQuery = useQuery({ queryKey: ["salary-status", month], queryFn: () => getPayrollStatus(month) });
    const contractsQuery = useQuery({ queryKey: ["contracts", "expiring"], queryFn: getExpiringContracts });
    const terminatedQuery = useQuery({ queryKey: ["contracts", "terminated"], queryFn: getTerminatedContracts });

    const previousMonth = shiftMonth(month, -1);
    const { data: previousTotal } = useQuery({ queryKey: ["salary-total", previousMonth], queryFn: () => getTotalSalary(previousMonth), placeholderData: undefined });

    const thisYear = Number(today().slice(0, 4));
    const leaveQuery = useQuery({ queryKey: ["leave", thisYear], queryFn: () => getLeave(thisYear), staleTime: 0 });
    const overtimeQuery = useQuery({ queryKey: ["overtime", thisYear], queryFn: () => getOvertime(thisYear), staleTime: 0 });
    const profileRequestsQuery = useQuery({ queryKey: ["profile-requests", "waiting"], queryFn: getWaitingProfileRequests, staleTime: 0 });

    const salary = salaryQuery.data ?? [];
    const attendance = attendanceQuery.data ?? [];
    const total = sum(salary, "finalSalary");
    const absent = sum(attendance, "absentDays");

    return (
        <Page
            title="Tổng quan"
            monthly
            summary={salaryQuery.data && attendanceQuery.data && employeesQuery.data && (
                <Figures lead items={[
                    [`Quỹ lương ${monthName(month)}`, salary.length ? formatMoney(total) : "Chưa tính", salary.length ? undefined : "muted"],
                    ...(salary.length && previousTotal > 0 && !salaryQuery.isPlaceholderData ? [[`So với ${monthName(previousMonth)}`, changeText(total, previousTotal)]] : []),
                    ["Đang làm việc", `${employeesQuery.data.filter(isWorking).length} người`],
                    ...(attendance.length ? [
                        ["Nghỉ không phép", `${formatNumber(absent)} ngày`, absent ? "bad" : undefined],
                        ["Tăng ca", `${formatNumber(sum(attendance, "overtimeHours"))} giờ`],
                    ] : []),
                ]} />
            )}
        >
            <Loaded queries={[employeesQuery, attendanceQuery, reviewQuery, salaryQuery, statusQuery, contractsQuery, terminatedQuery, leaveQuery, overtimeQuery, profileRequestsQuery]}>
                {(employees, attendance, review, salary, status, expiring, terminated, leave, overtime, waiting) => {
                    const working = employees.filter(isWorking);
                    const names = new Map(employees.map((e) => [e.id, e.name]));
                    const top = (key, unit) => attendance
                        .filter((r) => r[key] > 0)
                        .sort((a, b) => b[key] - a[key])
                        .map((r) => ({ key: r.id, label: names.get(r.employeeId) ?? "Không rõ", value: r[key], text: `${formatNumber(r[key])} ${unit}` }));
                    const positions = [...Map.groupBy(working, (e) => e.position)]
                        .map(([label, list]) => ({ key: label, label, value: list.length, text: `${list.length} người` }))
                        .sort((a, b) => b.value - a.value);
                    const noAttendance = `Chưa có chấm công ${monthName(month)}.`;

                    return (
                        <div className="overview">
                            <MonthlySteps month={month} employees={employees} attendance={attendance} review={review} salary={salary} status={status} />
                            <Tasks tasks={[
                                contractTask(expiring, terminated, names),
                                requestTask("nghỉ phép", leave, "/nghi-phep"),
                                requestTask("tăng ca", overtime, "/tang-ca"),
                                { title: `${waiting.length} yêu cầu sửa hồ sơ chờ duyệt`, to: "/yeu-cau-sua-thong-tin", action: "Xem yêu cầu", people: waiting },
                            ]} />
                            <YearStrip month={month} />
                            <div className="overview-lists">
                                <Ranking title="Nghỉ không phép" tone="bad" rows={top("absentDays", "ngày")} empty={attendance.length ? "Không ai nghỉ không phép." : noAttendance} />
                                <Ranking title="Tăng ca nhiều nhất" rows={top("overtimeHours", "giờ")} empty={attendance.length ? "Không ai tăng ca." : noAttendance} />
                                <Ranking title={`${working.length} nhân viên theo chức vụ`} rows={positions} hiddenLabel="chức vụ" empty="Chưa có nhân viên." />
                            </div>
                        </div>
                    );
                }}
            </Loaded>
        </Page>
    );
}
