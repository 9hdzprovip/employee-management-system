import { useQuery } from "@tanstack/react-query";
import { Trash2 } from "lucide-react";
import { useState } from "react";
import { confirmAttendanceDay, deleteAttendanceDay, saveAttendanceDay } from "../api/attendance.js";
import { getPayrollSettingFor } from "../api/payrollSettings.js";
import { formatDay, formatNumber, formatTime, ISSUES } from "../lib/format.js";
import { Field, Panel } from "./Form.jsx";

const minutes = (time) => Number(time.slice(0, 2)) * 60 + Number(time.slice(3, 5));

/** Số giờ ở lại sau giờ làm, làm tròn xuống nửa giờ */
const hoursAfterEnd = (day, schedule) => Math.max(0, Math.floor((minutes(day.checkOut) - minutes(schedule.endTime)) / 30) / 2);

// Các ngày có đơn tăng ca đã duyệt mà máy không tự tính giờ được
const UNCOUNTED_ISSUES = ["REST_DAY", "MISSING_PUNCH"];

const NO_PUNCH_NOTES = { WORK: "Quên chấm công", LEAVE: "Nghỉ có phép", ABSENT: "Nghỉ không phép" };

/** Giá trị điền sẵn theo lý do cần kiểm tra, để thường chỉ phải bấm lưu */
function suggest(day, schedule) {
    const saved = {
        status: day?.status ?? "WORK",
        checkIn: day?.checkIn?.slice(0, 5) ?? "",
        checkOut: day?.checkOut?.slice(0, 5) ?? "",
        overtimeHours: day?.overtimeHours ?? 0,
        note: () => day?.note ?? "",
    };
    const full = { ...saved, checkIn: saved.checkIn || schedule.startTime.slice(0, 5), checkOut: saved.checkOut || schedule.endTime.slice(0, 5) };
    if (day?.issue === "MISSING_PUNCH") return { ...full, note: () => (day.checkIn ? "Quên chấm ra" : "Quên chấm vào") };
    if (day?.issue === "NO_PUNCH") return { ...full, status: "LEAVE", note: (status) => NO_PUNCH_NOTES[status] };
    if (day?.issue === "OVERTIME") return { ...saved, overtimeHours: hoursAfterEnd(day, schedule), note: () => "Tăng ca đã duyệt" };
    if (day?.holiday && day.source === "MACHINE") return { ...saved, overtimeHours: saved.overtimeHours || (day.approvedOvertime ?? 0), note: (status) => (status === "WORK" ? "Đi làm ngày lễ" : `Nghỉ lễ: ${day.holiday}`) };
    if (day?.issue === "REST_DAY") return { ...saved, note: () => "Đi làm ngày nghỉ" };
    if (day?.issue === "LEAVE_CONFLICT") return { ...saved, note: (status) => (status === "WORK" ? "Đi làm dù có đơn nghỉ" : "Nghỉ phép theo đơn") };
    if (day?.issue === "LEAVE_NO_REQUEST") return { ...saved, note: (status) => NO_PUNCH_NOTES[status] };
    if (day?.issue === "OVERTIME_NO_REQUEST") return { ...saved, overtimeHours: day.approvedOvertime ?? 0, note: () => "Chỉ tính giờ có đơn" };
    return saved;
}

const EXPLAIN = {
    MISSING_PUNCH: (d) => `Chỉ chấm một lần lúc ${formatTime(d.checkIn ?? d.checkOut)}. Đang tính là đi làm.`,
    NO_PUNCH: () => "Không chấm công lần nào. Đang tính là nghỉ không phép.",
    REST_DAY: (d) => `Đi làm vào ${d.holiday ? `ngày lễ (${d.holiday})` : "ngày nghỉ"}, ${formatTime(d.checkIn)} – ${formatTime(d.checkOut)}. Đang tính là một ngày công.`,
    OVERTIME: (d, schedule) => `Về lúc ${formatTime(d.checkOut)}, sau giờ làm ${formatNumber(hoursAfterEnd(d, schedule))} giờ, không có đơn tăng ca được duyệt. Chưa tính tăng ca.`,
    LEAVE_CONFLICT: () => "Có đơn nghỉ phép đã duyệt nhưng chấm công ghi đi làm. Tính đi làm thì ngày phép này được trả lại.",
    LEAVE_NO_REQUEST: () => "File ghi nghỉ có phép nhưng không có đơn được duyệt. Đang được trả lương và không trừ phép năm.",
    OVERTIME_NO_REQUEST: (d) => `File ghi tăng ca ${formatNumber(d.overtimeHours)} giờ nhưng ${d.approvedOvertime ? `chỉ được duyệt ${formatNumber(d.approvedOvertime)} giờ` : "không có đơn được duyệt"}. Đang tính đủ theo file.`,
};

/** Sửa, xác nhận hoặc xóa một ngày công. day rỗng là thêm ngày mới. onSkip: có thì hiện nút sang ngày tiếp theo */
export function DayPanel({ employeeId, name, date, day, schedule, onClose, onDone, onSkip }) {
    const suggested = suggest(day, schedule);
    const [status, setStatus] = useState(suggested.status);
    // null: chưa gõ gì, dùng ghi chú gợi ý theo trạng thái
    const [note, setNote] = useState(null);
    const [removing, setRemoving] = useState(false);
    const [pending, setPending] = useState(false);
    const [error, setError] = useState("");
    const label = `${name}, ${formatDay(date)}`;
    const month = date.slice(0, 7);
    // Tháng theo cách tính lương cũ trả cả ngày công cho ngày nghỉ, tháng mới trả theo giờ
    const paidByTheHour = useQuery({ queryKey: ["payroll-settings", month], queryFn: () => getPayrollSettingFor(month), placeholderData: undefined }).data?.statutory;
    const weeklyRestDay = day?.issue === "REST_DAY" && !day.holiday;

    async function run(action, message) {
        setError("");
        setPending(true);
        try {
            await action(employeeId, date);
            onDone(message);
        } catch (e) {
            setError(e.message);
        } finally {
            setPending(false);
        }
    }

    return (
        <Panel
            title={label}
            submitLabel="Lưu ngày công"
            onClose={onClose}
            onSubmit={async (data) => {
                const working = data.status === "WORK";
                await saveAttendanceDay({
                    employeeId,
                    date,
                    status: data.status,
                    checkIn: (working && data.checkIn) || null,
                    checkOut: (working && data.checkOut) || null,
                    overtimeHours: working ? Number(data.overtimeHours) : 0,
                    note: data.note,
                });
                onDone(`Đã lưu ${label}`);
            }}
            extra={(onSkip || day) && (
                <>
                    {onSkip && <button type="button" className="button button-text" onClick={onSkip}>Để sau, xem ngày tiếp theo</button>}
                    {day && (removing ? (
                        <span className="confirm-inline">
                            <button type="button" className="button button-text-danger" disabled={pending} onClick={() => run(deleteAttendanceDay, `Đã xóa ${label}`)}>Xóa hẳn ngày này</button>
                            <button type="button" className="button button-text" disabled={pending} autoFocus onClick={() => setRemoving(false)}>Giữ lại</button>
                        </span>
                    ) : (
                        <button type="button" className="button button-text-danger" onClick={() => setRemoving(true)}><Trash2 aria-hidden />Xóa ngày công này</button>
                    ))}
                </>
            )}
        >
            {day?.issue && (
                <div className="notice day-issue">
                    <p>{EXPLAIN[day.issue](day, schedule)}</p>
                    {day.approvedLeave && day.issue !== "LEAVE_CONFLICT" && <p>Ngày này cũng có đơn nghỉ phép đã duyệt. Tính đi làm thì ngày phép được trả lại.</p>}
                    {day.approvedOvertime && UNCOUNTED_ISSUES.includes(day.issue) && (
                        <p>Có đơn tăng ca {formatNumber(day.approvedOvertime)} giờ đã duyệt, chưa tính.{weeklyRestDay && paidByTheHour === false && " Ngày này đang được trả một ngày công, nhập thêm giờ là trả cả hai."}</p>
                    )}
                    {weeklyRestDay && paidByTheHour && <p>Nhập số giờ đã làm thì ngày này chỉ được trả theo giờ, với hệ số ngày nghỉ. Để 0 giờ thì tính là đi làm bù, trả một ngày công thường.</p>}
                    <button type="button" className="button" disabled={pending} onClick={() => run(confirmAttendanceDay, `Đã xác nhận ${label}`)}>{ISSUES[day.issue].confirm}</button>
                </div>
            )}
            {error && <p className="form-error" role="alert">{error}</p>}
            <Field label="Trạng thái">
                <select name="status" value={status} onChange={(e) => setStatus(e.target.value)}>
                    <option value="WORK">Đi làm</option>
                    <option value="LEAVE">Nghỉ có phép</option>
                    <option value="ABSENT">Nghỉ không phép</option>
                </select>
            </Field>
            {status === "WORK" && (
                <>
                    <div className="field-row">
                        <Field label="Giờ vào"><input name="checkIn" type="time" defaultValue={suggested.checkIn} /></Field>
                        <Field label="Giờ ra"><input name="checkOut" type="time" defaultValue={suggested.checkOut} /></Field>
                    </div>
                    <Field label="Tăng ca được duyệt (giờ)"><input name="overtimeHours" type="number" min="0" max="24" step="any" required defaultValue={suggested.overtimeHours} /></Field>
                </>
            )}
            <Field label="Ghi chú" hint="Lý do sửa, để sau này tra lại">
                <input name="note" maxLength={200} required value={note ?? suggested.note(status)} onChange={(e) => setNote(e.target.value)} />
            </Field>
            {day?.editedBy && <p className="muted">{day.source === "MANUAL" ? "Sửa" : "Xác nhận"} lần gần nhất bởi {day.editedBy}.</p>}
        </Panel>
    );
}
