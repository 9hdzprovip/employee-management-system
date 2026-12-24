import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Pencil, Trash2 } from "lucide-react";
import { useState } from "react";
import { createPayItem, deletePayItem, getPayItems, updatePayItem } from "../api/employees.js";
import { formatMoney, monthName, PAY_ITEM_LABELS, today } from "../lib/format.js";
import { Dialog, Field } from "./Form.jsx";
import { Loaded } from "./Page.jsx";
import { useToast } from "./Toast.jsx";

const MONTH_INPUT = { type: "month", pattern: "[0-9]{4}-(0[1-9]|1[0-2])", title: "Dạng năm-tháng, ví dụ 2026-12" };

export function period(item) {
    if (item.startMonth === item.endMonth) return `Chỉ ${monthName(item.startMonth)}`;
    return `Mỗi tháng, từ ${monthName(item.startMonth)}${item.endMonth ? ` đến hết ${monthName(item.endMonth)}` : ""}`;
}

/** Dữ liệu của ItemFields: ô không được chọn thì không có trong form */
export const itemFrom = (data) => ({ ...data, taxable: Boolean(data.taxable), partOfWage: Boolean(data.partOfWage) });

/** Xem, thêm, sửa, xóa phụ cấp, thưởng và khấu trừ của một nhân viên. month: tháng điền sẵn khi thêm */
export function PayItemsDialog({ employee, month = today().slice(0, 7), onClose }) {
    const queryClient = useQueryClient();
    const toast = useToast();
    const [error, setError] = useState("");
    // Khoản đang sửa; null là thêm mới
    const [editing, setEditing] = useState(null);
    // Mã của khoản đang chờ xác nhận xóa
    const [removing, setRemoving] = useState(null);
    const [pending, setPending] = useState(false);
    const query = useQuery({ queryKey: ["pay-items", employee.id], queryFn: () => getPayItems(employee.id), placeholderData: undefined });

    const refresh = () => queryClient.invalidateQueries({ queryKey: ["pay-items", employee.id] });

    async function remove(id) {
        setError("");
        setPending(true);
        try {
            await deletePayItem(employee.id, id);
            if (editing?.id === id) setEditing(null);
            await refresh();
        } catch (e) {
            setError(e.message);
        } finally {
            setPending(false);
            setRemoving(null);
        }
    }

    return (
        <Dialog
            title={`Phụ cấp, thưởng, khấu trừ của ${employee.name}`}
            submitLabel={editing ? "Lưu thay đổi" : "Thêm khoản này"}
            onClose={onClose}
            onSubmit={async (data) => {
                const dto = { ...itemFrom(data), amount: Number(data.amount) };
                if (editing) await updatePayItem(employee.id, editing.id, dto);
                else await createPayItem(employee.id, dto);
                await refresh();
                toast(`Đã lưu ${data.name.trim()}. Tháng nào đã tính lương thì cần tính lại.`);
            }}
        >
            <Loaded queries={[query]}>
                {(items) => items.length === 0 ? <p className="muted">Chưa có khoản nào.</p> : (
                    <div className="dependents">
                        <table>
                            <thead><tr><th>Khoản</th><th className="num">Số tiền</th><th><span className="sr-only">Sửa, xóa</span></th></tr></thead>
                            <tbody>
                                {items.map((item) => (
                                    <tr key={item.id} aria-selected={editing?.id === item.id}>
                                        <td>
                                            {item.name}
                                            <small>{PAY_ITEM_LABELS[item.kind]}{item.kind !== "DEDUCTION" && (item.taxable ? ", chịu thuế" : ", không chịu thuế")}{item.partOfWage && ", tính bảo hiểm"}</small>
                                            <small>{period(item)}</small>
                                        </td>
                                        <td className="num">{item.kind === "DEDUCTION" && "−"}{formatMoney(item.amount)}</td>
                                        <td>
                                            <span className="row-actions">
                                                {removing === item.id ? (
                                                    <>
                                                        <button type="button" className="button button-text-danger" disabled={pending} onClick={() => remove(item.id)}>Xóa</button>
                                                        <button type="button" className="button button-text" disabled={pending} autoFocus onClick={() => setRemoving(null)}>Giữ</button>
                                                    </>
                                                ) : (
                                                    <>
                                                        <button type="button" className="icon-button" disabled={pending} aria-label={`Sửa ${item.name}`} onClick={() => setEditing(item)}><Pencil aria-hidden /></button>
                                                        <button type="button" className="icon-button" disabled={pending} aria-label={`Xóa ${item.name}`} onClick={() => setRemoving(item.id)}><Trash2 aria-hidden /></button>
                                                    </>
                                                )}
                                            </span>
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                )}
            </Loaded>
            {error && <p className="form-error" role="alert">{error}</p>}
            <h3>{editing ? `Sửa ${editing.name}` : "Thêm một khoản"}</h3>
            {/* key: đổi khoản đang sửa thì các ô nhận lại giá trị ban đầu */}
            <ItemFields key={editing?.id ?? "new"} item={editing} month={month}>
                <Field label="Số tiền (₫)"><input name="amount" type="number" min="1" max="999999999" step="1" required defaultValue={editing?.amount} /></Field>
            </ItemFields>
            {editing && <button type="button" className="button" onClick={() => setEditing(null)}>Thôi sửa, thêm khoản mới</button>}
        </Dialog>
    );
}

/** Các ô của một khoản. children: ô nhập số tiền. month, endMonth: tháng điền sẵn khi thêm */
export function ItemFields({ item, month, endMonth = "", initialKind = "ALLOWANCE", children }) {
    const [kind, setKind] = useState(item?.kind ?? initialKind);
    return (
        <>
            <div className="field-row">
                <Field label="Loại">
                    <select name="kind" value={kind} onChange={(e) => setKind(e.target.value)}>
                        {Object.entries(PAY_ITEM_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                    </select>
                </Field>
                {children}
            </div>
            <Field label="Tên khoản" hint="Hiện trên phiếu lương của nhân viên."><input name="name" maxLength={100} required autoComplete="off" defaultValue={item?.name} /></Field>
            <div className="field-row months">
                <Field label="Từ tháng"><input name="startMonth" {...MONTH_INPUT} placeholder="2026-12" required defaultValue={item?.startMonth ?? month} /></Field>
                <Field label="Đến hết tháng" hint="Để trống nếu trả hằng tháng, chưa biết khi nào dừng."><input name="endMonth" {...MONTH_INPUT} defaultValue={item ? item.endMonth ?? "" : endMonth} /></Field>
            </div>
            {kind === "DEDUCTION" ? (
                <p className="muted">Trừ vào tiền thực nhận sau khi đã tính bảo hiểm và thuế, ví dụ tiền tạm ứng.</p>
            ) : (
                <label className="check"><input type="checkbox" name="taxable" defaultChecked={item?.taxable ?? true} />Chịu thuế thu nhập cá nhân</label>
            )}
            {kind === "ALLOWANCE" && (
                <>
                    <label className="check"><input type="checkbox" name="partOfWage" defaultChecked={item?.partOfWage ?? false} />Tính vào lương đóng bảo hiểm và lương giờ tăng ca</label>
                    <p className="muted">Chọn với phụ cấp lương trả đều hằng tháng như chức vụ, trách nhiệm. Bỏ trống với tiền ăn, xăng xe, điện thoại.</p>
                </>
            )}
        </>
    );
}
