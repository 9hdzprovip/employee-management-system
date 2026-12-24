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
import { Loaded, Page } from "../components/Page.jsx";
import { daysUntil, formatDateTime, formatMoney, formatMoneyShort, formatNumber, isEmployedIn, isWorking, monthName, sum, today, toMonth } from "../lib/format.js";
import { useMonth } from "../lib/session.jsx";

const STATE_ICONS = { done: CircleCheck, todo: CircleDashed, warning: TriangleAlert, overdue: TriangleAlert };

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

const listNames = (people) => people.slice(0, 3).map((e) => e.name).join(", ") + (people.length > 3 ? ` và ${people.length - 3} người khác` : "");

/** Ba việc phải xong mỗi tháng: nhập chấm công, tính lương, chốt lương */
function MonthlySteps({ month, employees, attendance, review, salary, status }) {
    const recorded = new Set(attendance.map((r) => r.employeeId));
    const paid = new Set(salary.map((r) => r.employeeId));
    const missing = employees.filter((e) => isEmployedIn(e, month) && !recorded.has(e.id));
    const outdated = salary.length > 0 && (recorded.size !== paid.size || [...recorded].some((id) => !paid.has(id)));

    return (
        <ol className="steps">
            {!attendance.length ? (
                <Step state="todo" title="Chưa nhập chấm công" to="/cham-cong" action="Nhập chấm công">Nhập file {monthName(month)} của máy chấm công hoặc file Excel để bắt đầu.</Step>
            ) : missing.length ? (
                <Step state="warning" title={`Thiếu chấm công của ${missing.length} người`} to="/cham-cong" action="Xem chấm công">{listNames(missing)}.</Step>
            ) : (
                <Step state="done" title="Đã nhập chấm công" to="/cham-cong" action="Xem chấm công">Đủ {attendance.length} người.</Step>
            )}
            {review.issues.length > 0 && (
                <Step state="warning" title={`${review.issues.length} ngày công cần kiểm tra`} to="/cham-cong" action="Kiểm tra">Phải xử lý xong thì mới chốt được lương.</Step>
            )}
            {!salary.length ? (
                <Step state="todo" title="Chưa tính lương" to={attendance.length > 0 && "/luong"} action="Tính lương">{attendance.length ? "Chấm công đã có, có thể tính lương." : "Cần có chấm công trước."}</Step>
            ) : outdated ? (
                <Step state="warning" title="Bảng lương đã cũ" to="/luong" action="Tính lại lương">Danh sách chấm công đã thay đổi sau lần tính lương gần nhất.</Step>
            ) : (
                <Step state="done" title="Đã tính lương" to="/luong" action="Xem bảng lương">{formatMoney(sum(salary, "finalSalary"))} cho {salary.length} người.</Step>
            )}
            {status.closed ? (
                <Step state="done" title="Đã chốt lương" to="/luong" action="Xem bảng lương">{status.closedBy} chốt lúc {formatDateTime(status.closedAt)}.</Step>
            ) : (
                <Step state="todo" title="Chưa chốt lương" to={salary.length > 0 && !outdated && "/luong"} action="Chốt lương">Chốt sau khi kiểm tra xong, để số liệu không bị đổi nữa.</Step>
            )}
        </ol>
    );
}

/** Chỉ hiện khi có người đang làm cần ký hợp đồng mới. Không phụ thuộc tháng đang xem. */
function ContractReminder({ expiring, terminated, names }) {
    const contracts = [...expiring, ...terminated];
    if (!contracts.length) return null;
    const overdue = expiring.filter((c) => daysUntil(c.endDate) < 0).length;
    const soon = expiring.length - overdue;
    const uncovered = terminated.some((c) => daysUntil(c.terminatedOn) < 0);
    const title = [overdue && `${overdue} hợp đồng đã quá hạn`, soon && `${soon} hợp đồng sắp hết hạn`, terminated.length && `${terminated.length} hợp đồng chấm dứt mà chưa ký mới`].filter(Boolean).join(", ");
    return (
        <ol className="steps">
            <Step state={overdue || uncovered ? "overdue" : "warning"} title={title} to="/hop-dong?loc=can-ky" action="Xem hợp đồng">
                {listNames(contracts.map((c) => ({ name: names.get(c.employeeId) ?? "Không rõ" })))}.
            </Step>
        </ol>
    );
}

/** Chỉ hiện khi có đơn chờ duyệt trong năm nay. kind: "nghỉ phép" hoặc "tăng ca" */
function PendingReminder({ kind, requests, to }) {
    const pending = requests.filter((r) => r.status === "PENDING");
    if (!pending.length) return null;
    return (
        <ol className="steps">
            <Step state="warning" title={`${pending.length} đơn ${kind} chờ duyệt`} to={to} action="Xem đơn">
                {listNames([...new Set(pending.map((r) => r.employeeName))].map((name) => ({ name })))}.
            </Step>
        </ol>
    );
}

/** Chỉ hiện khi có yêu cầu chờ duyệt */
function ProfileRequestReminder({ names }) {
    if (!names.length) return null;
    return (
        <ol className="steps">
            <Step state="warning" title={`${names.length} yêu cầu sửa thông tin chờ duyệt`} to="/yeu-cau-sua-thong-tin" action="Xem yêu cầu">
                {listNames(names.map((name) => ({ name })))}.
            </Step>
        </ol>
    );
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

    const thisYear = Number(today().slice(0, 4));
    const leaveQuery = useQuery({ queryKey: ["leave", thisYear], queryFn: () => getLeave(thisYear), staleTime: 0 });
    const overtimeQuery = useQuery({ queryKey: ["overtime", thisYear], queryFn: () => getOvertime(thisYear), staleTime: 0 });
    const profileRequestsQuery = useQuery({ queryKey: ["profile-requests", "waiting"], queryFn: getWaitingProfileRequests, staleTime: 0 });

    return (
        <Page title="Tổng quan" monthly>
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
                            <ContractReminder expiring={expiring} terminated={terminated} names={names} />
                            <PendingReminder kind="nghỉ phép" requests={leave} to="/nghi-phep" />
                            <PendingReminder kind="tăng ca" requests={overtime} to="/tang-ca" />
                            <ProfileRequestReminder names={waiting} />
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
