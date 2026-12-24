import { ChevronLeft, ChevronRight } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { shiftMonth, toMonth } from "../lib/format.js";
import { useMonth } from "../lib/session.jsx";

const LeafFace = ({ month }) => (
    <>
        <span className="leaf-number">{Number(month.slice(5))}</span>
        <span className="leaf-year">{month.slice(0, 4)}</span>
    </>
);

/** Tờ lịch tháng: chọn tháng cho cả trang. Đổi tháng thì tờ cũ được "xé" đi. */
export function MonthLeaf() {
    const [month, setMonth] = useMonth();
    const [torn, setTorn] = useState(null);
    const [picking, setPicking] = useState(false);

    function change(next) {
        if (next !== month) setTorn(month);
        setMonth(next);
        setPicking(false);
    }

    return (
        <div className="leaf-wrap">
            <div className="leaf">
                <span className="leaf-binding">Tháng</span>
                <button
                    type="button"
                    className="leaf-face"
                    aria-label={`Đang xem tháng ${Number(month.slice(5))} năm ${month.slice(0, 4)}. Chọn tháng khác`}
                    aria-expanded={picking}
                    onClick={() => setPicking(!picking)}
                >
                    <LeafFace month={month} />
                </button>
                {torn && (
                    <div key={torn + month} className="leaf-face leaf-torn" aria-hidden onAnimationEnd={() => setTorn(null)}>
                        <LeafFace month={torn} />
                    </div>
                )}
                <div className="leaf-nav">
                    <button type="button" aria-label="Tháng trước" onClick={() => change(shiftMonth(month, -1))}><ChevronLeft aria-hidden /></button>
                    <button type="button" aria-label="Tháng sau" onClick={() => change(shiftMonth(month, 1))}><ChevronRight aria-hidden /></button>
                </div>
            </div>
            {picking && <MonthGrid month={month} onPick={change} onClose={() => setPicking(false)} />}
        </div>
    );
}

function MonthGrid({ month, onPick, onClose }) {
    const [year, setYear] = useState(Number(month.slice(0, 4)));
    const ref = useRef(null);

    useEffect(() => {
        ref.current.querySelector("[aria-current]")?.focus();
        const onPointer = (e) => ref.current?.parentElement.contains(e.target) || onClose();
        const onKey = (e) => e.key === "Escape" && onClose();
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
                <strong>{year}</strong>
                <button type="button" className="icon-button" aria-label="Năm sau" onClick={() => setYear(year + 1)}><ChevronRight aria-hidden /></button>
            </div>
            <div className="month-grid-months">
                {Array.from({ length: 12 }, (_, i) => toMonth(year, i + 1)).map((m, i) => (
                    <button key={m} type="button" aria-label={`Tháng ${i + 1}`} aria-current={m === month || undefined} onClick={() => onPick(m)}>{i + 1}</button>
                ))}
            </div>
        </div>
    );
}
