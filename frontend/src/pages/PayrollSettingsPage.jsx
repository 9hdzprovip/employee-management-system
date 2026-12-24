import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { deletePayrollSetting, getPayrollSettings, savePayrollSetting } from "../api/payrollSettings.js";
import { Dialog, Field, Panel } from "../components/Form.jsx";
import { Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { formatNumber, monthName, shiftMonth, today } from "../lib/format.js";
import { useUser } from "../lib/session.jsx";

const thisMonth = () => today().slice(0, 7);

/** level: mức đang sửa, bỏ trống là thêm mới. current: mức đang áp dụng, để điền sẵn khi thêm. */
function SettingPanel({ level, current, levels, isFirst, onClose, onSaved, onDelete }) {
    const values = level ?? current;

    async function save({ month, ...numbers }) {
        const effectiveMonth = level?.effectiveMonth ?? month;
        if (!level && levels.some((l) => l.effectiveMonth === month)) {
            throw new Error(`Đã có mức áp dụng từ ${monthName(month)}. Hãy bấm vào mức đó trong bảng để sửa.`);
        }
        await savePayrollSetting({ effectiveMonth, ...Object.fromEntries(Object.entries(numbers).map(([key, value]) => [key, Number(value)])) });
        onSaved("Đã lưu cấu hình lương. Tháng nào đã tính lương mà chưa chốt thì cần tính lại.");
    }

    const title = !level ? "Thêm mức mới" : isFirst ? "Mức ban đầu" : `Mức từ ${monthName(level.effectiveMonth)}`;
    return (
        <Panel
            title={title}
            submitLabel={level ? "Lưu thay đổi" : "Thêm mức mới"}
            onSubmit={save}
            onClose={onClose}
            extra={level && !isFirst && <button type="button" className="button button-text-danger" onClick={() => onDelete(level)}><Trash2 aria-hidden />Xóa mức này</button>}
        >
            {!level && (
                <Field label="Áp dụng từ tháng" hint="Áp dụng trọn tháng. Các tháng trước vẫn tính theo mức cũ.">
                    <input name="month" type="month" pattern="[0-9]{4}-(0[1-9]|1[0-2])" placeholder="2026-12" title="Dạng năm-tháng, ví dụ 2026-12" defaultValue={shiftMonth(thisMonth(), 1)} required />
                </Field>
            )}
            <Field label="Số ngày công chuẩn" hint="Lương một ngày = lương cơ bản ÷ số này">
                <input name="standardWorkDays" type="number" min="0.01" max="31" step="0.01" defaultValue={values.standardWorkDays} required />
            </Field>
            <Field label="Tăng ca (₫/giờ)"><input name="overtimeRate" type="number" min="0" step="0.01" defaultValue={values.overtimeRate} required /></Field>
            <Field label="Phụ cấp đi lại (₫/tháng)"><input name="travelAllowance" type="number" min="0" step="0.01" defaultValue={values.travelAllowance} required /></Field>
        </Panel>
    );
}

export function PayrollSettingsPage() {
    const canEdit = useUser().role === "ADMIN";
    const query = useQuery({ queryKey: ["payroll-settings"], queryFn: getPayrollSettings });
    const queryClient = useQueryClient();
    const toast = useToast();
    // null: đóng; "new": thêm mới; tháng áp dụng của mức đang sửa
    const [open, setOpen] = useState(null);
    const [deleting, setDeleting] = useState(null);
    const levels = query.data ?? [];
    const first = levels[0];
    const current = levels.findLast((l) => l.effectiveMonth <= thisMonth()) ?? first;
    const editing = levels.find((l) => l.effectiveMonth === open);

    function finish(message) {
        queryClient.invalidateQueries({ queryKey: ["payroll-settings"] });
        toast(message);
        setOpen(null);
    }

    const label = (l) => (l === first ? "Ban đầu" : `${Number(l.effectiveMonth.slice(5))}/${l.effectiveMonth.slice(0, 4)}`);
    const hadPenalty = levels.some((l) => l.absentPenalty > 0);
    const columns = [
        {
            label: "Áp dụng từ",
            cell: (l) => (
                <>
                    {canEdit ? <button type="button" className="row-link" onClick={() => setOpen(l.effectiveMonth)}>{label(l)}</button> : <strong>{label(l)}</strong>}
                    {l === current && <span className="muted"> (đang áp dụng)</span>}
                </>
            ),
        },
        { label: "Ngày công", num: true, cell: (l) => formatNumber(l.standardWorkDays) },
        { label: "Tăng ca (₫/giờ)", num: true, cell: (l) => formatNumber(l.overtimeRate) },
        // Chỉ các mức cũ còn tiền phạt
        ...(hadPenalty ? [{ label: "Phạt (₫/ngày)", num: true, cell: (l) => formatNumber(l.absentPenalty) }] : []),
        { label: "Phụ cấp đi lại (₫)", num: true, cell: (l) => formatNumber(l.travelAllowance) },
    ];

    return (
        <Page
            title="Cấu hình lương"
            actions={canEdit && first && <button type="button" className="button button-primary" onClick={() => setOpen("new")}><Plus aria-hidden />Thêm mức mới</button>}
            panel={(open === "new" || editing) && (
                <SettingPanel key={open} level={editing} current={current} levels={levels} isFirst={editing === first} onClose={() => setOpen(null)} onSaved={finish} onDelete={setDeleting} />
            )}
        >
            <Loaded queries={[query]}>
                {() => (
                    <>
                        <Table caption="Các mức cấu hình lương, mới nhất trước" columns={columns} rows={levels.toReversed()} rowKey={(l) => l.effectiveMonth} selected={open} />
                        <p className="table-note">
                            {hadPenalty && "Tiền phạt nghỉ không phép đã bỏ, chỉ còn ở các mức cũ để tháng đã trả lương giữ đúng số. "}
                            Mỗi mức áp dụng trọn tháng cho đến khi có mức mới hơn, nên tính lại tháng cũ vẫn ra số cũ. Không đổi được mức của tháng đã chốt lương.
                            {!canEdit && " Chỉ quản trị viên thay đổi được cấu hình này."}
                        </p>
                    </>
                )}
            </Loaded>
            {deleting && (
                <Dialog
                    title={`Xóa mức từ ${monthName(deleting.effectiveMonth)}?`}
                    submitLabel="Xóa mức này"
                    danger
                    onClose={() => setDeleting(null)}
                    onSubmit={async () => {
                        await deletePayrollSetting(deleting.effectiveMonth);
                        finish(`Đã xóa mức từ ${monthName(deleting.effectiveMonth)}`);
                    }}
                >
                    <p>Các tháng đang dùng mức này sẽ quay về mức liền trước. Tháng nào đã tính lương mà chưa chốt thì cần tính lại.</p>
                </Dialog>
            )}
        </Page>
    );
}
