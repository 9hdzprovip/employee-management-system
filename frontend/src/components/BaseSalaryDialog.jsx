import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Trash2 } from "lucide-react";
import { useState } from "react";
import { deleteBaseSalary, getBaseSalaries, saveBaseSalary } from "../api/employees.js";
import { formatNumber, monthName, today } from "../lib/format.js";
import { Dialog, Field } from "./Form.jsx";
import { Loaded } from "./Page.jsx";
import { useToast } from "./Toast.jsx";

/** Xem và đổi lương cơ bản theo tháng áp dụng */
export function BaseSalaryDialog({ employee, onClose }) {
    const queryClient = useQueryClient();
    const toast = useToast();
    const [error, setError] = useState("");
    const query = useQuery({ queryKey: ["base-salaries", employee.id], queryFn: () => getBaseSalaries(employee.id), placeholderData: undefined });

    const refresh = () => Promise.all([
        queryClient.invalidateQueries({ queryKey: ["base-salaries", employee.id] }),
        queryClient.invalidateQueries({ queryKey: ["employees"] }),
    ]);

    async function remove(month) {
        setError("");
        try {
            await deleteBaseSalary(employee.id, month);
            await refresh();
        } catch (e) {
            setError(e.message);
        }
    }

    return (
        <Dialog
            title={`Lương cơ bản của ${employee.name}`}
            submitLabel="Lưu mức lương"
            onClose={onClose}
            onSubmit={async ({ month, amount }) => {
                await saveBaseSalary(employee.id, month, Number(amount));
                await refresh();
                toast(`Đã lưu lương cơ bản từ ${monthName(month)}. Tháng nào đã tính lương thì cần tính lại.`);
            }}
        >
            <Loaded queries={[query]}>
                {(levels) => (
                    <table>
                        <thead><tr><th>Áp dụng từ</th><th className="num">Lương cơ bản (₫)</th><th><span className="sr-only">Xóa</span></th></tr></thead>
                        <tbody>
                            {levels.toReversed().map((level) => (
                                <tr key={level.id}>
                                    <td>{Number(level.effectiveMonth.slice(5))}/{level.effectiveMonth.slice(0, 4)}</td>
                                    <td className="num">{formatNumber(level.amount, 0)}</td>
                                    <td className="num">
                                        {levels.length > 1 && (
                                            <button type="button" className="icon-button" aria-label={`Xóa mức áp dụng từ ${monthName(level.effectiveMonth)}`} onClick={() => remove(level.effectiveMonth)}><Trash2 aria-hidden /></button>
                                        )}
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                )}
            </Loaded>
            {error && <p className="form-error" role="alert">{error}</p>}
            <div className="field-row">
                <Field label="Áp dụng từ tháng">
                    <input name="month" type="month" pattern="[0-9]{4}-(0[1-9]|1[0-2])" placeholder="2026-12" title="Dạng năm-tháng, ví dụ 2026-12" defaultValue={today().slice(0, 7)} required />
                </Field>
                <Field label="Mức mới (₫)"><input name="amount" type="number" min="1" step="any" required /></Field>
            </div>
            <p className="muted">Mức mới áp dụng trọn tháng. Các tháng trước vẫn tính theo mức cũ.</p>
        </Dialog>
    );
}
