import { CalendarDays, ChevronDown, ChevronLeft, ChevronRight } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { shiftMonth, today, toMonth } from "../lib/format.js";
import { useMonth } from "../lib/session.jsx";

/** Thanh chọn tháng cho cả trang: mũi tên để lùi hoặc tiến, bấm vào tên tháng để mở lưới 12 tháng */
export function MonthPicker() {
    const [month, setMonth] = useMonth();
    const [picking, setPicking] = useState(false);
    const trigger = useRef(null);
    const thisMonth = today().slice(0, 7);
    const name = `Tháng ${Number(month.slice(5))}, ${month.slice(0, 4)}`;

    // Đóng bằng bàn phím hoặc sau khi chọn thì trả con trỏ về nút đã mở lưới
    function close() {
        setPicking(false);
        trigger.current.focus();
    }

    return (
        <div className="month-picker">
            <div className="month-bar">
                <button type="button" aria-label="Tháng trước" title="Tháng trước" onClick={() => setMonth(shiftMonth(month, -1))}><ChevronLeft aria-hidden /></button>
                <button
                    ref={trigger}
                    type="button"
                    className="month-current"
                    aria-label={`Đang xem ${name}. Chọn tháng khác`}
                    aria-haspopup="dialog"
                    aria-expanded={picking}
                    onClick={() => setPicking(!picking)}
                >
                    <CalendarDays aria-hidden /><span>{name}</span><ChevronDown className="month-caret" aria-hidden />
                </button>
                <button type="button" aria-label="Tháng sau" title="Tháng sau" onClick={() => setMonth(shiftMonth(month, 1))}><ChevronRight aria-hidden /></button>
                {picking && (
                    <MonthGrid
                        month={month}
                        thisMonth={thisMonth}
                        onPick={(m) => { setMonth(m); close(); }}
                        onEscape={close}
                        onLeave={() => setPicking(false)}
                    />
                )}
            </div>
            {month !== thisMonth && <button type="button" className="button button-text" onClick={() => setMonth(thisMonth)}>Về tháng này</button>}
        </div>
    );
}

function MonthGrid({ month, thisMonth, onPick, onEscape, onLeave }) {
    const [year, setYear] = useState(Number(month.slice(0, 4)));
    const ref = useRef(null);

    useEffect(() => {
        ref.current.querySelector("[aria-current]")?.focus();
        const onPointer = (e) => ref.current?.parentElement.contains(e.target) || onLeave();
        const onKey = (e) => e.key === "Escape" && onEscape();
        document.addEventListener("pointerdown", onPointer);
        document.addEventListener("keydown", onKey);
        return () => {
            document.removeEventListener("pointerdown", onPointer);
            document.removeEventListener("keydown", onKey);
        };
    }, []);

    return (
        <div className="month-grid" ref={ref} role="dialog" aria-label="Chọn tháng">
            <div className="month-grid-year">
                <button type="button" className="icon-button" aria-label="Năm trước" onClick={() => setYear(year - 1)}><ChevronLeft aria-hidden /></button>
                <strong aria-live="polite">{year}</strong>
                <button type="button" className="icon-button" aria-label="Năm sau" onClick={() => setYear(year + 1)}><ChevronRight aria-hidden /></button>
            </div>
            <div className="month-grid-months">
                {Array.from({ length: 12 }, (_, i) => toMonth(year, i + 1)).map((m, i) => (
                    <button
                        key={m}
                        type="button"
                        className={m === thisMonth ? "is-now" : undefined}
                        aria-label={`Tháng ${i + 1}${m === thisMonth ? ", tháng này" : ""}`}
                        aria-current={m === month || undefined}
                        onClick={() => onPick(m)}
                    >
                        Th {i + 1}
                    </button>
                ))}
            </div>
        </div>
    );
}
