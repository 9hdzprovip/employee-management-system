import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Pencil, Trash2 } from "lucide-react";
import { useState } from "react";
import { createDependent, deleteDependent, getDependents, updateDependent } from "../api/employees.js";
import { formatDate, monthName, RELATIONSHIP_LABELS, today } from "../lib/format.js";
import { Dialog, Field } from "./Form.jsx";
import { Loaded } from "./Page.jsx";
import { useToast } from "./Toast.jsx";

const MONTH_INPUT = { type: "month", pattern: "[0-9]{4}-(0[1-9]|1[0-2])", title: "Dạng năm-tháng, ví dụ 2026-12" };

/** Xem, thêm, sửa, xóa người phụ thuộc của một nhân viên */
export function DependentsDialog({ employee, onClose }) {
    const queryClient = useQueryClient();
    const toast = useToast();
    const [error, setError] = useState("");
    // Người đang sửa; null là thêm mới
    const [editing, setEditing] = useState(null);
    // Mã của người đang chờ xác nhận xóa
    const [removing, setRemoving] = useState(null);
    const [pending, setPending] = useState(false);
    const query = useQuery({ queryKey: ["dependents", employee.id], queryFn: () => getDependents(employee.id), placeholderData: undefined, gcTime: 0 });

    const refresh = () => Promise.all([
        queryClient.invalidateQueries({ queryKey: ["dependents", employee.id] }),
        queryClient.invalidateQueries({ queryKey: ["me", "dependents"] }),
    ]);

    async function remove(id) {
        setError("");
        setPending(true);
        try {
            await deleteDependent(employee.id, id);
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
            title={`Người phụ thuộc của ${employee.name}`}
            submitLabel={editing ? "Lưu thay đổi" : "Thêm người phụ thuộc"}
            onClose={onClose}
            onSubmit={async (data) => {
                if (editing) await updateDependent(employee.id, editing.id, data);
                else await createDependent(employee.id, data);
                await refresh();
                toast(editing ? `Đã lưu thay đổi của ${data.name.trim()}` : `Đã thêm người phụ thuộc ${data.name.trim()}`);
            }}
        >
            <Loaded queries={[query]}>
                {(dependents) => dependents.length === 0 ? <p className="muted">Chưa khai người phụ thuộc nào.</p> : (
                    <div className="dependents">
                        <table>
                            <thead><tr><th>Họ tên</th><th>Giảm trừ</th><th><span className="sr-only">Sửa, xóa</span></th></tr></thead>
                            <tbody>
                                {dependents.map((d) => (
                                    <tr key={d.id} aria-selected={editing?.id === d.id}>
                                        <td>{d.name}<small>{RELATIONSHIP_LABELS[d.relationship]}, sinh {formatDate(d.birthDate)}</small></td>
                                        <td>Từ {monthName(d.startMonth)}{d.endMonth && <small>đến hết {monthName(d.endMonth)}</small>}</td>
                                        <td>
                                            <span className="row-actions">
                                                {removing === d.id ? (
                                                    <>
                                                        <button type="button" className="button button-text-danger" disabled={pending} onClick={() => remove(d.id)}>Xóa</button>
                                                        <button type="button" className="button button-text" disabled={pending} autoFocus onClick={() => setRemoving(null)}>Giữ</button>
                                                    </>
                                                ) : (
                                                    <>
                                                        <button type="button" className="icon-button" disabled={pending} aria-label={`Sửa ${d.name}`} onClick={() => setEditing(d)}><Pencil aria-hidden /></button>
                                                        <button type="button" className="icon-button" disabled={pending} aria-label={`Xóa ${d.name}`} onClick={() => setRemoving(d.id)}><Trash2 aria-hidden /></button>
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
            <h3>{editing ? `Sửa ${editing.name}` : "Thêm người phụ thuộc"}</h3>
            {/* key: đổi người đang sửa thì các ô nhận lại giá trị ban đầu */}
            <DependentFields key={editing?.id ?? "new"} dependent={editing} />
            {editing && <button type="button" className="button" onClick={() => setEditing(null)}>Thôi sửa, thêm người mới</button>}
        </Dialog>
    );
}

function DependentFields({ dependent }) {
    return (
        <>
            <Field label="Họ tên"><input name="name" maxLength={100} required autoFocus autoComplete="off" defaultValue={dependent?.name} /></Field>
            <div className="field-row">
                <Field label="Quan hệ">
                    <select name="relationship" required defaultValue={dependent?.relationship ?? ""}>
                        <option value="" disabled>Chọn</option>
                        {Object.entries(RELATIONSHIP_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                    </select>
                </Field>
                <Field label="Ngày sinh"><input name="birthDate" type="date" max={today()} required defaultValue={dependent?.birthDate} /></Field>
            </div>
            <Field label="Mã số thuế hoặc số định danh" hint="10 hoặc 12 chữ số. Có thể bổ sung sau.">
                <input name="taxCode" inputMode="numeric" pattern="[0-9]{10}|[0-9]{12}" title="10 hoặc 12 chữ số, không có khoảng trắng" autoComplete="off" defaultValue={dependent?.taxCode ?? ""} />
            </Field>
            <div className="field-row months">
                <Field label="Giảm trừ từ tháng"><input name="startMonth" {...MONTH_INPUT} placeholder="2026-12" required defaultValue={dependent?.startMonth ?? today().slice(0, 7)} /></Field>
                <Field label="Đến hết tháng" hint="Để trống nếu chưa kết thúc."><input name="endMonth" {...MONTH_INPUT} defaultValue={dependent?.endMonth ?? ""} /></Field>
            </div>
        </>
    );
}
