import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { useSearchParams } from "react-router";
import { createContract, deleteContract, getContracts, getExpiringContracts, getTerminatedContracts, updateContract } from "../api/contracts.js";
import { getEmployees } from "../api/employees.js";
import { Dialog, Field, Panel } from "../components/Form.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { Tag } from "../components/Tag.jsx";
import { useToast } from "../components/Toast.jsx";
import { CONTRACT_LABELS, daysUntil, employeeCode, formatDate, isWorking, nameSortKey, searchable, today } from "../lib/format.js";

const END_DATE_HINTS = {
    PROBATION: "Tối đa 180 ngày với người quản lý doanh nghiệp, 60 ngày với việc cần trình độ cao đẳng trở lên, 30 ngày với việc cần trình độ trung cấp, 6 ngày làm việc với việc khác",
    FIXED_TERM: "Tối đa 36 tháng kể từ ngày bắt đầu",
};

function ContractPanel({ contract, employees, onClose, onSaved, onDelete }) {
    const [type, setType] = useState(contract?.type ?? "");

    async function save({ employeeId, endDate, terminatedOn, ...rest }) {
        const dto = { ...rest, employeeId: Number(employeeId), endDate: endDate || null, terminatedOn: terminatedOn || null };
        if (contract) await updateContract(contract.id, dto);
        else await createContract(dto);
        onSaved(contract ? "Đã lưu thay đổi" : `Đã thêm hợp đồng ${dto.contractNumber.trim()}`);
    }

    return (
        <Panel
            title={contract ? `Hợp đồng ${contract.contractNumber}` : "Thêm hợp đồng"}
            submitLabel={contract ? "Lưu thay đổi" : "Thêm hợp đồng"}
            onSubmit={save}
            onClose={onClose}
            extra={contract && <button type="button" className="button button-text-danger" onClick={() => onDelete(contract)}><Trash2 aria-hidden />Xóa hợp đồng</button>}
        >
            <Field label="Nhân viên">
                <select name="employeeId" required defaultValue={contract?.employeeId ?? ""}>
                    <option value="" disabled>Chọn nhân viên</option>
                    {employees.map((e) => <option key={e.id} value={e.id}>{employeeCode(e.id)} {e.name}{isWorking(e) ? "" : " (đã nghỉ)"}</option>)}
                </select>
            </Field>
            <Field label="Số hợp đồng"><input name="contractNumber" maxLength={50} required defaultValue={contract?.contractNumber} /></Field>
            <Field label="Loại hợp đồng">
                <select name="type" required value={type} onChange={(e) => setType(e.target.value)}>
                    <option value="" disabled>Chọn loại</option>
                    {Object.entries(CONTRACT_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
            </Field>
            <Field label="Ngày bắt đầu"><input name="startDate" type="date" required defaultValue={contract?.startDate} /></Field>
            {type !== "INDEFINITE" && (
                <Field label="Ngày kết thúc" hint={END_DATE_HINTS[type]}><input name="endDate" type="date" required defaultValue={contract?.endDate ?? undefined} /></Field>
            )}
            {contract && (
                <Field label="Ngày chấm dứt" hint="Ngày cuối cùng còn hiệu lực nếu chấm dứt trước hạn. Để trống nếu chưa chấm dứt.">
                    <input name="terminatedOn" type="date" defaultValue={contract.terminatedOn ?? undefined} />
                </Field>
            )}
            <Field label="Ghi chú"><input name="note" maxLength={500} defaultValue={contract?.note ?? undefined} /></Field>
        </Panel>
    );
}

/** Hợp đồng đã chấm dứt thì chỉ có hiệu lực đến ngày chấm dứt */
const lastDay = (c) => c.terminatedOn ?? c.endDate;

/** needsRenewal: backend xếp vào danh sách cần ký mới, vì sắp hoặc đã hết hạn, hoặc đã chấm dứt mà người đó còn làm */
function stateOf(contract, employee, needsRenewal) {
    if (contract.terminatedOn) {
        if (contract.terminatedOn >= today()) return needsRenewal ? ["warn", "Sắp chấm dứt, chưa ký mới"] : ["idle", "Sắp chấm dứt"];
        return needsRenewal ? ["bad", "Đã chấm dứt, chưa ký mới"] : ["idle", "Đã chấm dứt"];
    }
    if (needsRenewal) {
        const days = daysUntil(contract.endDate);
        if (days < 0) return ["bad", `Quá hạn ${-days} ngày`];
        return ["warn", days === 0 ? "Hết hạn hôm nay" : `Còn ${days} ngày`];
    }
    if (contract.endDate && contract.endDate < today()) return ["idle", "Đã kết thúc"];
    if (employee && !isWorking(employee)) return ["idle", "Đã nghỉ việc"];
    return contract.startDate > today() ? ["idle", "Chưa bắt đầu"] : ["good", "Đang hiệu lực"];
}

export function ContractsPage() {
    const query = useQuery({ queryKey: ["contracts"], queryFn: getContracts });
    const expiringQuery = useQuery({ queryKey: ["contracts", "expiring"], queryFn: getExpiringContracts });
    const terminatedQuery = useQuery({ queryKey: ["contracts", "terminated"], queryFn: getTerminatedContracts });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const queryClient = useQueryClient();
    const toast = useToast();
    const [params] = useSearchParams();
    // null: đóng; "new": thêm mới; số: mã hợp đồng đang sửa
    const [open, setOpen] = useState(null);
    const [deleting, setDeleting] = useState(null);
    const [text, setText] = useState("");
    const [type, setType] = useState("");
    // Trang Tổng quan mở thẳng danh sách cần ký mới bằng ?loc=can-ky
    // "": mọi hợp đồng; "renewal": cần ký mới; "terminated": đã ghi ngày chấm dứt
    const [term, setTerm] = useState(params.get("loc") === "can-ky" ? "renewal" : "");
    const contracts = query.data ?? [];
    const people = new Map((employeesQuery.data ?? []).map((e) => [e.id, e]));
    const renewal = new Set([...(expiringQuery.data ?? []), ...(terminatedQuery.data ?? [])].map((c) => c.id));
    const editing = contracts.find((c) => c.id === open);
    const nameOf = (c) => people.get(c.employeeId)?.name ?? "Không rõ";

    function finish(message) {
        queryClient.invalidateQueries({ queryKey: ["contracts"] });
        toast(message);
        setOpen(null);
    }

    const needle = searchable(text.trim());
    const state = (c) => stateOf(c, people.get(c.employeeId), renewal.has(c.id));
    // Cần ký mới đứng đầu, gấp nhất trước; rồi đến đang hiệu lực, cuối cùng là đã xong. Cùng hạng thì theo tên.
    const urgency = (c) => (renewal.has(c.id) ? daysUntil(lastDay(c)) : state(c)[0] === "good" ? 1e6 : 2e6);
    const found = contracts.filter(
        (c) => (!type || c.type === type)
            && (term !== "renewal" || renewal.has(c.id))
            && (term !== "terminated" || c.terminatedOn)
            && [nameOf(c), employeeCode(c.employeeId), c.contractNumber].some((v) => searchable(v).includes(needle)),
    ).toSorted((a, b) => nameSortKey(nameOf(a)).localeCompare(nameSortKey(nameOf(b)), "vi"));

    const columns = [
        { label: "Nhân viên", sort: (c) => nameSortKey(nameOf(c)), cell: (c) => <button type="button" className="row-link" onClick={() => setOpen(c.id)}>{nameOf(c)}</button> },
        { label: "Số hợp đồng", minor: true, sort: (c) => c.contractNumber, cell: (c) => c.contractNumber },
        { label: "Loại", minor: true, sort: (c) => CONTRACT_LABELS[c.type], cell: (c) => CONTRACT_LABELS[c.type] },
        { label: "Bắt đầu", minor: true, sort: (c) => c.startDate, cell: (c) => formatDate(c.startDate) },
        // Không có ngày kết thúc thì xếp sau cùng
        { label: "Kết thúc", sort: (c) => lastDay(c) ?? "9999", cell: (c) => formatDate(lastDay(c)) },
        {
            label: "Tình trạng",
            sort: urgency,
            cell: (c) => {
                const [tone, text] = state(c);
                return <Tag tone={tone}>{text}</Tag>;
            },
        },
    ];

    return (
        <Page
            title="Hợp đồng"
            actions={<button type="button" className="button button-primary" onClick={() => setOpen("new")}><Plus aria-hidden />Thêm hợp đồng</button>}
            panel={(open === "new" || editing) && (
                <ContractPanel key={open} contract={editing} employees={employeesQuery.data ?? []} onClose={() => setOpen(null)} onSaved={finish} onDelete={setDeleting} />
            )}
        >
            <Loaded queries={[query, expiringQuery, terminatedQuery, employeesQuery]}>
                {() => contracts.length === 0 ? (
                    <Empty title="Chưa có hợp đồng">Thêm hợp đồng của từng nhân viên để được nhắc trước khi hết hạn 30 ngày.</Empty>
                ) : (
                    <>
                        <div className="filters">
                            <input type="search" aria-label="Tìm hợp đồng" placeholder="Tìm tên, mã hoặc số hợp đồng" value={text} onChange={(e) => setText(e.target.value)} />
                            <select aria-label="Lọc theo loại hợp đồng" value={type} onChange={(e) => setType(e.target.value)}>
                                <option value="">Mọi loại</option>
                                {Object.entries(CONTRACT_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                            </select>
                            <select aria-label="Lọc theo tình trạng" value={term} onChange={(e) => setTerm(e.target.value)}>
                                <option value="">Mọi tình trạng</option>
                                <option value="renewal">Cần ký mới</option>
                                <option value="terminated">Đã chấm dứt</option>
                            </select>
                            <span role="status">{found.length === contracts.length ? `${contracts.length} hợp đồng` : `${found.length} trong ${contracts.length} hợp đồng`}</span>
                        </div>
                        {found.length ? (
                            <Table caption="Danh sách hợp đồng" columns={columns} rows={found} selected={open} initialSort={5} />
                        ) : term === "renewal" && !text && !type ? (
                            <Empty title="Không có hợp đồng nào cần ký mới" action={<button type="button" className="button" onClick={() => setTerm("")}>Xem mọi hợp đồng</button>}>
                                Hợp đồng sắp hoặc đã hết hạn, và hợp đồng đã chấm dứt mà người đó vẫn làm việc, sẽ hiện ở đây.
                            </Empty>
                        ) : (
                            <Empty picture={null} title="Không tìm thấy hợp đồng" action={<button type="button" className="button" onClick={() => { setText(""); setType(""); setTerm(""); }}>Bỏ bộ lọc</button>}>
                                Thử từ khóa khác. Có thể gõ không dấu.
                            </Empty>
                        )}
                        {renewal.size > 0 && (
                            <p className="table-note">Ký tiếp thì thêm hợp đồng mới, không sửa ngày kết thúc của hợp đồng cũ. Hợp đồng xác định thời hạn quá hạn 30 ngày mà chưa ký mới, người lao động vẫn làm việc, thì trở thành không xác định thời hạn (Điều 20 Bộ luật Lao động).</p>
                        )}
                    </>
                )}
            </Loaded>
            {deleting && (
                <Dialog
                    title={`Xóa hợp đồng ${deleting.contractNumber}?`}
                    submitLabel="Xóa hợp đồng"
                    danger
                    onClose={() => setDeleting(null)}
                    onSubmit={async () => {
                        await deleteContract(deleting.id);
                        finish(`Đã xóa hợp đồng ${deleting.contractNumber}`);
                    }}
                >
                    <p>Chỉ nên xóa hợp đồng nhập nhầm. Hợp đồng của {nameOf(deleting)} sẽ mất, không thể hoàn tác.</p>
                </Dialog>
            )}
        </Page>
    );
}
