import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { createEmployee, deleteEmployee, getEmployees, updateEmployee } from "../api/employees.js";
import { Dialog, Field, Panel } from "../components/Form.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, formatDate, formatNumber, nameSortKey, searchable, today } from "../lib/format.js";

const POSITIONS = ["Nhân viên", "Trưởng nhóm", "Quản lý", "Phó giám đốc", "Giám đốc"];

function EmployeePanel({ employee, onClose, onSaved, onDelete }) {
    // Giữ lại chức vụ cũ nếu nó không nằm trong danh sách
    const positions = [...new Set([...POSITIONS, ...(employee ? [employee.position] : [])])];

    async function save(data) {
        const dto = { ...data, name: data.name.trim(), baseSalary: Number(data.baseSalary) };
        if (!employee) await createEmployee(dto);
        else if (Object.keys(dto).some((key) => dto[key] !== employee[key])) await updateEmployee(employee.id, dto);
        onSaved(employee ? "Đã lưu thay đổi" : `Đã thêm ${dto.name}`);
    }

    return (
        <Panel
            title={employee ? employee.name : "Thêm nhân viên"}
            submitLabel={employee ? "Lưu thay đổi" : "Thêm nhân viên"}
            onSubmit={save}
            onClose={onClose}
            extra={employee && <button type="button" className="button button-text-danger" onClick={() => onDelete(employee)}><Trash2 aria-hidden />Xóa nhân viên</button>}
        >
            <Field label="Họ tên"><input name="name" maxLength={100} required defaultValue={employee?.name} /></Field>
            <div className="field-row">
                <Field label="Giới tính">
                    <select name="gender" required defaultValue={employee?.gender ?? ""}>
                        <option value="" disabled>Chọn</option><option>Nam</option><option>Nữ</option>
                    </select>
                </Field>
                <Field label="Ngày sinh"><input name="birthDate" type="date" max={today()} required defaultValue={employee?.birthDate} /></Field>
            </div>
            <Field label="Số điện thoại"><input name="phone" type="tel" pattern="[0-9]{9,12}" title="9–12 chữ số, không có khoảng trắng" required defaultValue={employee?.phone} /></Field>
            <Field label="Chức vụ">
                <select name="position" required defaultValue={employee?.position ?? ""}>
                    <option value="" disabled>Chọn chức vụ</option>
                    {positions.map((p) => <option key={p}>{p}</option>)}
                </select>
            </Field>
            <div className="field-row">
                <Field label="Ngày vào làm"><input name="hireDate" type="date" required defaultValue={employee?.hireDate} /></Field>
                <Field label="Lương cơ bản (₫)"><input name="baseSalary" type="number" min="1" step="any" required defaultValue={employee?.baseSalary} /></Field>
            </div>
        </Panel>
    );
}

export function EmployeesPage() {
    const query = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const queryClient = useQueryClient();
    const toast = useToast();
    // null: đóng; "new": thêm mới; số: mã nhân viên đang sửa
    const [open, setOpen] = useState(null);
    const [deleting, setDeleting] = useState(null);
    const [text, setText] = useState("");
    const [position, setPosition] = useState("");
    const employees = query.data ?? [];
    const editing = employees.find((e) => e.id === open);

    function finish(message) {
        // Xóa hoặc sửa nhân viên ảnh hưởng cả chấm công, lương và tài khoản
        queryClient.invalidateQueries();
        toast(message);
        setOpen(null);
    }

    const needle = searchable(text.trim());
    const found = employees.filter(
        (e) => (!position || e.position === position) && [e.name, employeeCode(e.id), e.phone].some((v) => searchable(v).includes(needle)),
    );

    const columns = [
        { label: "Mã", sort: (e) => e.id, minor: true, cell: (e) => employeeCode(e.id) },
        { label: "Họ tên", sort: (e) => nameSortKey(e.name), cell: (e) => <button type="button" className="row-link" onClick={() => setOpen(e.id)}>{e.name}</button> },
        { label: "Chức vụ", sort: (e) => e.position, cell: (e) => e.position },
        { label: "Điện thoại", minor: true, cell: (e) => e.phone ?? "—" },
        { label: "Ngày sinh", minor: true, sort: (e) => e.birthDate ?? "", cell: (e) => formatDate(e.birthDate) },
        { label: "Vào làm", minor: true, sort: (e) => e.hireDate, cell: (e) => formatDate(e.hireDate) },
        { label: "Lương cơ bản (₫)", num: true, sort: (e) => e.baseSalary, cell: (e) => formatNumber(e.baseSalary, 0) },
    ];
    const addButton = <button type="button" className="button button-primary" onClick={() => setOpen("new")}><Plus aria-hidden />Thêm nhân viên</button>;

    return (
        <Page
            title="Nhân viên"
            actions={addButton}
            panel={(open === "new" || editing) && (
                <EmployeePanel key={open} employee={editing} onClose={() => setOpen(null)} onSaved={finish} onDelete={setDeleting} />
            )}
        >
            <Loaded queries={[query]}>
                {() => employees.length === 0 ? (
                    <Empty title="Chưa có nhân viên">Thêm hồ sơ đầu tiên. Mã nhân viên được cấp tự động và dùng trong file chấm công.</Empty>
                ) : (
                    <>
                        <div className="filters">
                            <input type="search" aria-label="Tìm nhân viên" placeholder="Tìm tên, mã hoặc số điện thoại" value={text} onChange={(e) => setText(e.target.value)} />
                            <select aria-label="Lọc theo chức vụ" value={position} onChange={(e) => setPosition(e.target.value)}>
                                <option value="">Mọi chức vụ</option>
                                {[...new Set([...POSITIONS, ...employees.map((e) => e.position)])].map((p) => <option key={p}>{p}</option>)}
                            </select>
                            <span role="status">{found.length === employees.length ? `${employees.length} người` : `${found.length} trong ${employees.length} người`}</span>
                        </div>
                        {found.length ? (
                            <Table caption="Danh sách nhân viên" columns={columns} rows={found} selected={open} />
                        ) : (
                            <Empty title="Không tìm thấy ai" action={<button type="button" className="button" onClick={() => { setText(""); setPosition(""); }}>Bỏ bộ lọc</button>}>
                                Thử từ khóa khác. Có thể gõ không dấu.
                            </Empty>
                        )}
                    </>
                )}
            </Loaded>
            {deleting && (
                <Dialog
                    title={`Xóa ${deleting.name}?`}
                    submitLabel="Xóa nhân viên"
                    danger
                    onClose={() => setDeleting(null)}
                    onSubmit={async () => {
                        await deleteEmployee(deleting.id);
                        finish(`Đã xóa ${deleting.name}`);
                    }}
                >
                    <p>Toàn bộ chấm công, bảng lương và tài khoản nhân viên của người này cũng bị xóa. Không thể hoàn tác.</p>
                </Dialog>
            )}
        </Page>
    );
}
