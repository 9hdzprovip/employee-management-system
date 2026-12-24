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

const millions = (value) => formatNumber(value / 1e6, 6);

// [tên trường, nhãn, giá trị nhỏ nhất, gợi ý]
const OVERTIME_FIELDS = [
    ["weekdayOvertimePercent", "Ngày thường (%)", 150],
    ["restDayOvertimePercent", "Ngày nghỉ (%)", 200],
    ["holidayOvertimePercent", "Ngày lễ (%)", 300],
];
const LEGAL_FIELDS = [
    ["insuranceCeiling", "Trần lương đóng BHXH, BHYT (₫)", 1, "20 lần mức tham chiếu"],
    ["unemploymentCeiling", "Trần lương đóng BHTN (₫)", 1, "20 lần lương tối thiểu tháng của vùng nơi công ty hoạt động"],
    ["personalDeduction", "Giảm trừ bản thân (₫/tháng)", 0],
    ["dependentDeduction", "Giảm trừ mỗi người phụ thuộc (₫/tháng)", 0],
];

/** level: mức đang sửa, bỏ trống là thêm mới. current: mức đang áp dụng, để điền sẵn khi thêm. */
function SettingPanel({ level, current, levels, isFirst, onClose, onSaved, onDelete }) {
    // Mức mới luôn theo cách tính có bảo hiểm và thuế, kể cả khi cách đó đến tháng sau mới áp dụng
    const values = level ?? (current.statutory ? current : levels.find((l) => l.statutory) ?? current);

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
            {!values.statutory && <Field label="Tăng ca (₫/giờ)"><input name="overtimeRate" type="number" min="0" step="0.01" defaultValue={values.overtimeRate} required /></Field>}
            <Field label="Phụ cấp đi lại (₫/tháng)"><input name="travelAllowance" type="number" min="0" step="0.01" defaultValue={values.travelAllowance} required /></Field>
            {values.statutory && (
                <>
                    <fieldset className="field-group">
                        <legend>Tăng ca, so với lương giờ</legend>
                        <div className="field-row">
                            {OVERTIME_FIELDS.map(([key, text, min]) => <Field key={key} label={text}><input name={key} type="number" min={min} max="1000" step="0.01" defaultValue={values[key]} required /></Field>)}
                        </div>
                        <small>Luật quy định ít nhất 150%, 200% và 300%.</small>
                    </fieldset>
                    <fieldset className="field-group">
                        <legend>Bảo hiểm và thuế</legend>
                        {LEGAL_FIELDS.map(([key, text, min, hint]) => <Field key={key} label={text} hint={hint}><input name={key} type="number" min={min} step="1" defaultValue={values[key]} required /></Field>)}
                    </fieldset>
                </>
            )}
        </Panel>
    );
}

/** Các mức có tên trong một ô của bảng: [[tên, giá trị], ...] */
const Levels = ({ items }) => <dl className="levels">{items.map(([name, value]) => <div key={name}><dt>{name}</dt><dd>{value}</dd></div>)}</dl>;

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
        { label: "Ngày công", num: true, minor: true, cell: (l) => formatNumber(l.standardWorkDays) },
        { label: "Tăng ca", num: true, cell: (l) => (l.statutory ? <Levels items={OVERTIME_FIELDS.map(([key, name]) => [name.replace(" (%)", ""), `${formatNumber(l[key])}%`])} /> : `${formatNumber(l.overtimeRate)} ₫/giờ`) },
        // Chỉ các mức cũ còn tiền phạt
        ...(hadPenalty ? [{ label: "Phạt (₫/ngày)", num: true, cell: (l) => formatNumber(l.absentPenalty) }] : []),
        { label: "Phụ cấp đi lại (₫)", num: true, cell: (l) => formatNumber(l.travelAllowance) },
        { label: "Trần bảo hiểm (triệu ₫)", num: true, minor: true, cell: (l) => (l.statutory ? <Levels items={[["BHXH, BHYT", millions(l.insuranceCeiling)], ["BHTN", millions(l.unemploymentCeiling)]]} /> : "Không trừ") },
        { label: "Giảm trừ thuế (triệu ₫)", num: true, minor: true, cell: (l) => (l.statutory ? <Levels items={[["Bản thân", millions(l.personalDeduction)], ["Mỗi người phụ thuộc", millions(l.dependentDeduction)]]} /> : "Không trừ") },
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
                            Phần trăm tăng ca so với lương một giờ làm việc thường. Mức trần bảo hiểm thường đổi vào tháng 1 và tháng 7, khi lương tối thiểu và lương cơ sở đổi: hãy thêm mức mới từ tháng đó.
                        </p>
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
