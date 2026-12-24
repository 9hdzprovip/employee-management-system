import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { getDepartments } from "../api/departments.js";
import { createPayItems, deletePayItems, getPayItemsByMonth } from "../api/employees.js";
import { formatMoney, isEmployedIn, monthName, nameSortKey, PAY_ITEM_LABELS, sum } from "../lib/format.js";
import { Field, Panel } from "./Form.jsx";
import { Loaded } from "./Page.jsx";
import { ItemFields, itemFrom, period } from "./PayItemsDialog.jsx";
import { useToast } from "./Toast.jsx";

const byName = (a, b) => nameSortKey(a.name).localeCompare(nameSortKey(b.name), "vi");

/** Thêm một khoản cho nhiều người, và xóa cả nhóm khi nhập nhầm. calculated: tháng này đã tính lương */
export function BulkPayItemsPanel({ month, employees, calculated, onClose }) {
    const queryClient = useQueryClient();
    const toast = useToast();
    const departmentsQuery = useQuery({ queryKey: ["departments"], queryFn: getDepartments });
    // "": mọi phòng ban; "none": chưa có phòng ban; còn lại: mã phòng ban
    const [department, setDepartment] = useState("");
    const [excluded, setExcluded] = useState(new Set());
    // "same": cùng một số tiền; "percent": theo phần trăm lương cơ bản
    const [mode, setMode] = useState("same");
    const [value, setValue] = useState("");
    // Số tiền sửa riêng cho từng người, theo mã nhân viên
    const [custom, setCustom] = useState({});

    const people = employees
        .filter((e) => isEmployedIn(e, month) && (!department || String(e.departmentId ?? "none") === department))
        .sort(byName);
    const chosen = people.filter((e) => !excluded.has(e.id));
    const amountOf = (e) => custom[e.id] ?? (value === "" ? "" : mode === "same" ? value : String(Math.round((e.baseSalary * Number(value)) / 100)));
    const total = chosen.reduce((all, e) => all + Number(amountOf(e)), 0);

    function toggle(ids, on) {
        const next = new Set(excluded);
        ids.forEach((id) => (on ? next.delete(id) : next.add(id)));
        setExcluded(next);
    }

    // Đổi mức chung thì bỏ các số đã sửa riêng, vì chúng được sửa theo mức cũ
    function changeValue(nextMode, nextValue) {
        setMode(nextMode);
        setValue(nextValue);
        setCustom({});
    }

    return (
        <Panel
            title="Thêm khoản cho nhiều người"
            submitLabel={`Thêm cho ${chosen.length} người`}
            onClose={onClose}
            onSubmit={async (data) => {
                if (!chosen.length) throw new Error("Chọn ít nhất một người");
                const item = itemFrom(data);
                await createPayItems(chosen.map((e) => ({ ...item, employeeId: e.id, amount: Number(amountOf(e)) })));
                await queryClient.invalidateQueries({ queryKey: ["pay-items"] });
                toast(`Đã thêm ${data.name.trim()} cho ${chosen.length} người.${calculated ? " Bấm Tính lại lương để áp dụng." : ""}`);
                onClose();
            }}
            extra={<MonthItems month={month} employees={employees} calculated={calculated} />}
        >
            <ItemFields initialKind="BONUS" month={month} endMonth={month}>
                <Field label="Mức tiền">
                    <select value={mode} onChange={(e) => changeValue(e.target.value, "")}>
                        <option value="same">Bằng nhau</option>
                        <option value="percent">% lương cơ bản</option>
                    </select>
                </Field>
                <Field label={mode === "same" ? "Mỗi người (₫)" : "Phần trăm (%)"} hint={mode === "percent" ? "Theo lương cơ bản hiện tại, làm tròn đến đồng." : undefined}>
                    <input type="number" min={mode === "same" ? 1 : 0.01} step={mode === "same" ? 1 : "any"} value={value} onChange={(e) => changeValue(mode, e.target.value)} />
                </Field>
            </ItemFields>
            <Field label="Phòng ban">
                <select value={department} onChange={(e) => setDepartment(e.target.value)}>
                    <option value="">Mọi phòng ban</option>
                    {departmentsQuery.data?.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
                    <option value="none">Chưa có phòng ban</option>
                </select>
            </Field>
            {people.length ? (
                <div className="people" role="group" aria-label="Người nhận">
                    <div className="people-all">
                        <label className="check">
                            <input
                                type="checkbox"
                                checked={chosen.length === people.length}
                                ref={(box) => { if (box) box.indeterminate = chosen.length > 0 && chosen.length < people.length; }}
                                onChange={(e) => toggle(people.map((p) => p.id), e.target.checked)}
                            />
                            Chọn tất cả
                        </label>
                        <strong>Tổng {formatMoney(total)}</strong>
                    </div>
                    <ul>
                        {people.map((e) => {
                            const on = !excluded.has(e.id);
                            return (
                                <li key={e.id}>
                                    <label className="check"><input type="checkbox" checked={on} onChange={(event) => toggle([e.id], event.target.checked)} />{e.name}</label>
                                    <input
                                        type="number" min="1" max="999999999" step="1" required disabled={!on}
                                        aria-label={`Số tiền của ${e.name} (₫)`}
                                        value={amountOf(e)}
                                        onChange={(event) => setCustom({ ...custom, [e.id]: event.target.value })}
                                    />
                                </li>
                            );
                        })}
                    </ul>
                </div>
            ) : <p className="muted">Không có ai làm việc trong {monthName(month)} ở phòng ban này.</p>}
        </Panel>
    );
}

// Các khoản chỉ khác nhau người nhận và số tiền là một nhóm
function groupItems(items) {
    const groups = new Map();
    for (const item of items) {
        const key = JSON.stringify([item.kind, item.name, item.startMonth, item.endMonth, item.taxable, item.partOfWage]);
        groups.set(key, [...(groups.get(key) ?? []), item]);
    }
    return [...groups];
}

function MonthItems({ month, employees, calculated }) {
    const queryClient = useQueryClient();
    const toast = useToast();
    const query = useQuery({ queryKey: ["pay-items", "month", month], queryFn: () => getPayItemsByMonth(month), placeholderData: undefined });
    // Nhóm đang chờ xác nhận xóa
    const [removing, setRemoving] = useState(null);
    const [pending, setPending] = useState(false);
    const [error, setError] = useState("");
    const names = new Map(employees.map((e) => [e.id, e.name]));

    async function remove(items) {
        setError("");
        setPending(true);
        try {
            await deletePayItems(items.map((item) => item.id));
            toast(`Đã xóa ${items[0].name} của ${items.length} người.${calculated ? " Bấm Tính lại lương để áp dụng." : ""}`);
        } catch (e) {
            setError(e.message);
        } finally {
            // Lỗi thì cũng tải lại, vì có thể người khác vừa xóa
            await queryClient.invalidateQueries({ queryKey: ["pay-items"] });
            setPending(false);
            setRemoving(null);
        }
    }

    return (
        <div className="month-items">
            <h3>Đang có trong {monthName(month)}</h3>
            <Loaded queries={[query]}>
                {(items) => items.length === 0 ? <p className="muted">Chưa có khoản nào.</p> : (
                    <ul>
                        {groupItems(items).map(([key, group]) => (
                            <li key={key}>
                                <div>
                                    <strong>{group[0].name}</strong>
                                    <small>{PAY_ITEM_LABELS[group[0].kind]}, {formatMoney(sum(group, "amount"))}</small>
                                    <small>{period(group[0])}</small>
                                    <details>
                                        <summary>{group.length} người</summary>
                                        <small>{group.map((item) => names.get(item.employeeId) ?? "Không rõ").join(", ")}</small>
                                    </details>
                                </div>
                                {removing === key ? (
                                    <span className="row-actions">
                                        <button type="button" className="button button-text-danger" disabled={pending} onClick={() => remove(group)}>Xóa của {group.length} người</button>
                                        <button type="button" className="button button-text" disabled={pending} autoFocus onClick={() => setRemoving(null)}>Giữ</button>
                                    </span>
                                ) : (
                                    <button type="button" className="button button-text" disabled={pending} aria-label={`Xóa ${group[0].name} của ${group.length} người`} onClick={() => setRemoving(key)}>Xóa</button>
                                )}
                            </li>
                        ))}
                    </ul>
                )}
            </Loaded>
            {error && <p className="form-error" role="alert">{error}</p>}
        </div>
    );
}
