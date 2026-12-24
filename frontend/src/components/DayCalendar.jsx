import { useQuery } from "@tanstack/react-query";
import { formatNumber, monthName } from "../lib/format.js";
import { Loaded } from "./Page.jsx";

const WEEKDAYS = [["T2", "Thứ hai"], ["T3", "Thứ ba"], ["T4", "Thứ tư"], ["T5", "Thứ năm"], ["T6", "Thứ sáu"], ["T7", "Thứ bảy"], ["CN", "Chủ nhật"]];
const STATUS = { WORK: "Làm", LEAVE: "Phép", ABSENT: "Vắng" };

/** Các tuần của tháng, bắt đầu từ thứ hai; null là ô trống ngoài tháng */
function weeksOf(month) {
    const [year, m] = month.split("-").map(Number);
    const blanks = (new Date(year, m - 1, 1).getDay() + 6) % 7;
    const cells = [...Array(blanks).fill(null), ...Array.from({ length: new Date(year, m, 0).getDate() }, (_, i) => i + 1)];
    while (cells.length % 7) cells.push(null);
    return Array.from({ length: cells.length / 7 }, (_, i) => cells.slice(i * 7, i * 7 + 7));
}

/** Chấm công từng ngày của một người trong một tháng, xếp như tờ lịch */
export function DayCalendar({ month, queryKey, load }) {
    // Không giữ dữ liệu của người hoặc tháng vừa xem trước đó
    const query = useQuery({ queryKey, queryFn: load, placeholderData: undefined });

    return (
        <Loaded queries={[query]}>
            {(days) => {
                if (!days.length) return <p className="notice">Chấm công {monthName(month)} chỉ có số tổng, chưa có từng ngày.</p>;
                const byDate = new Map(days.map((d) => [Number(d.workDate.slice(8)), d]));
                return (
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
                                        return (
                                            <td key={j} className={day ? `is-${day.status.toLowerCase()}` : undefined}>
                                                {date && <span className="calendar-date">{date}</span>}
                                                {day && <span className="calendar-status">{STATUS[day.status]}</span>}
                                                {day?.overtimeHours > 0 && <span className="calendar-overtime">+{formatNumber(day.overtimeHours)}<span className="sr-only"> giờ tăng ca</span></span>}
                                            </td>
                                        );
                                    })}
                                </tr>
                            ))}
                        </tbody>
                    </table>
                );
            }}
        </Loaded>
    );
}
