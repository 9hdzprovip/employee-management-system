import { useQuery } from "@tanstack/react-query";
import { TriangleAlert } from "lucide-react";
import { formatDay, formatNumber, formatTime, monthName, WEEKDAYS } from "../lib/format.js";
import { Loaded } from "./Page.jsx";

const STATUS = { WORK: "Làm", LEAVE: "Phép", ABSENT: "Vắng" };

/** Các tuần của tháng, bắt đầu từ thứ hai; null là ô trống ngoài tháng */
function weeksOf(month) {
    const [year, m] = month.split("-").map(Number);
    const blanks = (new Date(year, m - 1, 1).getDay() + 6) % 7;
    const cells = [...Array(blanks).fill(null), ...Array.from({ length: new Date(year, m, 0).getDate() }, (_, i) => i + 1)];
    while (cells.length % 7) cells.push(null);
    return Array.from({ length: cells.length / 7 }, (_, i) => cells.slice(i * 7, i * 7 + 7));
}

function DayCell({ date, day }) {
    return (
        <>
            <span className="calendar-date">{date}{day?.issue && <TriangleAlert className="calendar-issue" role="img" aria-label="cần kiểm tra" />}</span>
            {day && <span className="calendar-status">{day.holiday && day.status === "LEAVE" ? "Lễ" : STATUS[day.status]}</span>}
            {day?.holiday && day.status !== "LEAVE" && <span className="calendar-extra">Ngày lễ</span>}
            {(day?.checkIn || day?.checkOut) && (
                <>
                    <span><span className="sr-only">vào </span>{formatTime(day.checkIn)}</span>
                    <span><span className="sr-only">ra </span>{formatTime(day.checkOut)}</span>
                </>
            )}
            {day?.lateMinutes > 0 && <span className="calendar-extra">Muộn {day.lateMinutes}<abbr title="phút">p</abbr></span>}
            {day?.earlyMinutes > 0 && <span className="calendar-extra">Sớm {day.earlyMinutes}<abbr title="phút">p</abbr></span>}
            {day?.overtimeHours > 0 && <span className="calendar-extra">+{formatNumber(day.overtimeHours)}<abbr title="giờ tăng ca">g</abbr></span>}
        </>
    );
}

/**
 * Chấm công từng ngày của một người trong một tháng, xếp như tờ lịch.
 * onPick(ngày, dữ liệu ngày): có thì bấm được vào từng ngày để sửa. isNew: người chưa có chấm công trong tháng.
 */
export function DayCalendar({ month, queryKey, load, onPick, isNew = false }) {
    // Không giữ dữ liệu của người hoặc tháng vừa xem trước đó
    const query = useQuery({ queryKey, queryFn: load, placeholderData: undefined });

    return (
        <Loaded queries={[query]}>
            {(days) => {
                if (!days.length && !isNew) return <p className="notice">Chấm công {monthName(month)} chỉ có số tổng, chưa có từng ngày.</p>;
                const byDate = new Map(days.map((d) => [Number(d.workDate.slice(8)), d]));
                return (
                    <>
                        <table className="calendar">
                            <caption className="sr-only">Từng ngày của {monthName(month)}</caption>
                            <thead>
                                <tr>{WEEKDAYS.map(([short, full]) => <th key={short} scope="col"><abbr title={full}>{short}</abbr></th>)}</tr>
                            </thead>
                            <tbody>
                                {weeksOf(month).map((week, i) => (
                                    <tr key={i}>
                                        {week.map((date, j) => {
                                            const day = byDate.get(date);
                                            const cell = date && <DayCell date={date} day={day} />;
                                            return (
                                                <td key={j} className={day ? `is-${day.status.toLowerCase()}` : undefined}>
                                                    {date && onPick ? (
                                                        <button type="button" title={day ? "Sửa ngày công" : "Thêm ngày công"} onClick={() => onPick(`${month}-${String(date).padStart(2, "0")}`, day)}>{cell}</button>
                                                    ) : cell}
                                                </td>
                                            );
                                        })}
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                        <div className="calendar-notes">
                            {days.some((d) => d.issue) && <p><TriangleAlert className="calendar-issue" aria-hidden />Ngày cần nhân sự kiểm tra</p>}
                            {days.filter((d) => d.holiday).map((d) => <p key={d.workDate}>{formatDay(d.workDate)}: {d.holiday}</p>)}
                            {days.some((d) => d.lateMinutes || d.earlyMinutes) && <p>Đi muộn, về sớm tính bằng phút, không trừ lương.</p>}
                            {onPick && <p>Bấm vào một ngày để sửa.</p>}
                        </div>
                    </>
                );
            }}
        </Loaded>
    );
}
