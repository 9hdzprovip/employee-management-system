import { useState } from "react";
import { importPunches, previewPunches } from "../api/attendance.js";
import { formatDate, formatDay, formatNumber, ISSUES, monthName } from "../lib/format.js";
import { FileDrop, Panel } from "./Form.jsx";

/** Nhập file của máy chấm công qua hai bước: xem trước rồi mới ghi. name: hàm trả về tên từ mã nhân viên */
export function PunchImportPanel({ month, name, onClose, onImported }) {
    const [summary, setSummary] = useState(null);
    const ready = summary?.days > 0;

    return (
        <Panel
            title="Nhập từ máy chấm công"
            submitLabel={ready ? `Nhập ${summary.days} ngày công` : "Xem trước"}
            pendingLabel={ready ? "Đang nhập…" : "Đang đọc file…"}
            onClose={onClose}
            onSubmit={async ({ file }) => {
                if (ready) onImported(await importPunches(file, month));
                else setSummary(await previewPunches(file, month));
            }}
        >
            <FileDrop hint=".dat, .txt dưới 20 MB; .xlsx, .xls dưới 10 MB" accept=".dat,.txt,.xlsx,.xls" onChange={() => setSummary(null)} />
            <div aria-live="polite">{summary && <Summary summary={summary} month={month} name={name} />}</div>
            {!summary && (
                <div className="format">
                    <h3>File xuất từ máy</h3>
                    <table>
                        <thead><tr><th>Mã chấm công</th><th>Ngày giờ</th></tr></thead>
                        <tbody>
                            <tr><td>5</td><td>{month}-02 07:58</td></tr>
                            <tr><td>5</td><td>{month}-02 17:03</td></tr>
                        </tbody>
                    </table>
                    <p>File có cả các tháng khác cũng được, hệ thống chỉ lấy {monthName(month)}.</p>
                    <p>Cũng nhận file có cột Ngày và Giờ riêng, có cột Giờ vào và Giờ ra, hoặc file attlog.dat của máy ZKTeco. Có thể nhập từng tuần, các ngày khác giữ nguyên.</p>
                    <p>Bước xem trước chưa lưu gì.</p>
                </div>
            )}
        </Panel>
    );
}

const join = (list, render) => list.map(render).join(", ");

function Summary({ summary: s, month, name }) {
    const holiday = ([date, label]) => `${formatDay(date)} ${label}`;
    const dayOf = (d) => `${name(d)} ${formatDay(d.workDate)}`;
    return (
        <div className="summary">
            <p><strong>{s.people} người, {s.days} ngày công</strong><br />Từ {formatDate(s.from)} đến {formatDate(s.to)}</p>
            {s.skippedPunches > 0 && <p className="muted">Bỏ qua {formatNumber(s.skippedPunches)} lượt chấm ngoài {monthName(month)}.</p>}
            {s.review.length > 0 ? (
                <div>
                    <p><strong>{s.review.length} ngày cần kiểm tra</strong> sau khi nhập:</p>
                    <dl>
                        {Object.entries(s.issues).map(([issue, count]) => <div key={issue}><dt>{ISSUES[issue].label}</dt><dd>{count}</dd></div>)}
                    </dl>
                    <details>
                        <summary>Xem từng ngày</summary>
                        <ul>{s.review.map((d) => <li key={`${d.employeeId}|${d.workDate}`}>{dayOf(d)}: {ISSUES[d.issue].label.toLowerCase()}</li>)}</ul>
                    </details>
                </div>
            ) : s.days > 0 && <p>Không có ngày nào cần kiểm tra.</p>}
            {s.unknownCodes.length > 0 && (
                <p className="notice"><strong>Mã không khớp ai:</strong> {join(s.unknownCodes, (u) => `${u.code} (${u.punches} lần chấm)`)}. Điền mã này vào hồ sơ nhân viên rồi xem trước lại.</p>
            )}
            {s.notInFile.length > 0 && (
                <p><strong>Không có trong file:</strong> {join(s.notInFile, (id) => name({ employeeId: id }))}. Những người này không bị tính vắng.</p>
            )}
            {s.machinePeopleNotInFile.length > 0 && (
                <p className="notice"><strong>Đã có ngày công từ máy nhưng không có trong file này:</strong> {join(s.machinePeopleNotInFile, (id) => name({ employeeId: id }))}. Các ngày đó được giữ nguyên. Nếu lần trước nhập nhầm mã, hãy xóa từng ngày trong lịch của người đó.</p>
            )}
            {Object.keys(s.holidays).length > 0 && (
                <p><strong>Ngày lễ:</strong> {join(Object.entries(s.holidays), holiday)}. Ai nghỉ thì được tính nghỉ có phép, ai đi làm thì cần kiểm tra.</p>
            )}
            {Object.keys(s.uncoveredHolidays).length > 0 && (
                <p className="notice"><strong>Ngày lễ chưa được tính công:</strong> {join(Object.entries(s.uncoveredHolidays), holiday)}, vì nằm ngoài khoảng ngày của file này. Nếu không còn file nào khác của tháng, hãy thêm ngày lễ trong lịch của từng người.</p>
            )}
            {s.closedDates.length > 0 && (
                <p><strong>Không ai chấm công:</strong> {join(s.closedDates, formatDay)}. Có thể công ty nghỉ, nên không tính vắng.</p>
            )}
            {s.keptManualDays.length > 0 && <p><strong>Giữ nguyên ngày đã sửa tay:</strong> {join(s.keptManualDays, dayOf)}.</p>}
            {s.outsideEmployment.length > 0 && (
                <p><strong>Không lưu vì chưa vào làm hoặc đã nghỉ việc:</strong> {join(s.outsideEmployment, dayOf)}.</p>
            )}
            {s.replacedExcelDays > 0 && <p className="notice">{s.replacedExcelDays} ngày đã nhập bằng Excel sẽ được thay bằng dữ liệu của máy.</p>}
        </div>
    );
}
