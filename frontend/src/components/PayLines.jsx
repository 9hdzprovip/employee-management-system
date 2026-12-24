import { formatNumber } from "../lib/format.js";

/** Tổng các khoản thuộc một loại trong một dòng lương; khoản trừ là số âm */
export const sumLines = (row, ...kinds) => row.lines.reduce((total, line) => total + (kinds.includes(line.kind) ? line.amount : 0), 0);

/** Khoản trừ có dấu trừ. Chỉ tiền phạt của các tháng cũ mới dùng màu đỏ */
export const Money = ({ value, bad }) => (value < 0 ? <span className={bad ? "bad" : undefined}>−{formatNumber(-value, 0)}</span> : formatNumber(value, 0));

/** Từng khoản của một người trong một tháng, giống trên phiếu lương */
export function PayLines({ salary }) {
    return (
        <table className="pay-lines">
            <thead><tr><th>Khoản</th><th className="num">Số tiền (₫)</th></tr></thead>
            <tbody>
                {salary.lines.map((line, i) => (
                    <tr key={i}>
                        <td>{line.label}{line.note && <small>{line.note}</small>}</td>
                        <td className="num"><Money value={line.amount} bad={line.kind === "PENALTY"} /></td>
                    </tr>
                ))}
            </tbody>
            <tfoot><tr><td>Thực nhận</td><td className="num"><strong>{formatNumber(salary.finalSalary, 0)}</strong></td></tr></tfoot>
        </table>
    );
}
