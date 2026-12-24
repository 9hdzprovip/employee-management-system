import { ArrowDown, ArrowUp } from "lucide-react";
import { useState } from "react";
import { formatNumber } from "../lib/format.js";

const compare = (a, b) => (typeof a === "string" ? a.localeCompare(b ?? "", "vi") : (a ?? 0) - (b ?? 0));

/** Số đếm trong bảng. Số 0 viết mờ để các số khác nổi lên; bad: khác 0 là điều bất lợi */
export const Count = ({ value, bad }) => (value ? <span className={bad ? "bad" : undefined}>{formatNumber(value)}</span> : <span className="muted">{value == null ? "—" : 0}</span>);

/**
 * columns: [{ label, cell(row), num, sort(row), minor }]
 *   sort: giá trị để sắp xếp; có thì tiêu đề cột bấm được
 *   minor: cột phụ, ẩn khi bảng hẹp
 *   swatch: lớp CSS của ô màu chú giải cạnh tên cột
 */
export function Table({ caption, columns, rows, rowKey = (r) => r.id, selected, footer, initialSort = 0 }) {
    const [sort, setSort] = useState({ index: initialSort, desc: false });
    const by = columns[sort.index]?.sort;
    const sorted = by ? rows.toSorted((a, b) => compare(by(a), by(b)) * (sort.desc ? -1 : 1)) : rows;
    const classes = (c) => [c.num && "num", c.minor && "minor"].filter(Boolean).join(" ") || undefined;

    return (
        <div className="table-wrap">
            <table>
                <caption className="sr-only">{caption}</caption>
                <thead>
                    <tr>
                        {columns.map((c, i) => {
                            const active = sort.index === i && c.sort;
                            return (
                                <th key={c.label} scope="col" className={classes(c)} aria-sort={active ? (sort.desc ? "descending" : "ascending") : undefined}>
                                    {c.sort ? (
                                        <button type="button" onClick={() => setSort({ index: i, desc: active ? !sort.desc : Boolean(c.num) })}>
                                            <span className={c.swatch}>{c.label}</span>
                                            {active && (sort.desc ? <ArrowDown aria-hidden /> : <ArrowUp aria-hidden />)}
                                        </button>
                                    ) : c.label}
                                </th>
                            );
                        })}
                    </tr>
                </thead>
                <tbody>
                    {sorted.map((row) => (
                        <tr key={rowKey(row)} aria-selected={selected === undefined ? undefined : selected === rowKey(row)}>
                            {columns.map((c) => <td key={c.label} className={classes(c)}>{c.cell(row)}</td>)}
                        </tr>
                    ))}
                </tbody>
                {footer && <tfoot><tr>{columns.map((c, i) => <td key={c.label} className={classes(c)}>{footer[i]}</td>)}</tr></tfoot>}
            </table>
        </div>
    );
}
