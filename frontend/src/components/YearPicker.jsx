import { ChevronLeft, ChevronRight } from "lucide-react";
import { today } from "../lib/format.js";

// Giới hạn giống HolidayService và LeaveService
export const MIN_YEAR = 2000;
export const MAX_YEAR = 2100;

export const yearOf = (iso) => Number(iso.slice(0, 4));

export function YearPicker({ year, onChange }) {
    const thisYear = yearOf(today());
    return (
        <div className="month-picker">
            <div className="month-bar">
                <button type="button" aria-label="Năm trước" title="Năm trước" disabled={year <= MIN_YEAR} onClick={() => onChange(year - 1)}><ChevronLeft aria-hidden /></button>
                <span className="year-current" aria-live="polite">Năm {year}</span>
                <button type="button" aria-label="Năm sau" title="Năm sau" disabled={year >= MAX_YEAR} onClick={() => onChange(year + 1)}><ChevronRight aria-hidden /></button>
            </div>
            {year !== thisYear && <button type="button" className="button button-text" onClick={() => onChange(thisYear)}>Về năm nay</button>}
        </div>
    );
}
