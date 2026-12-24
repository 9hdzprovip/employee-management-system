import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Coins, IdCard, Pencil, Plus, Trash2, UserCheck, Users, UserX } from "lucide-react";
import { useState } from "react";
import { getDepartments } from "../api/departments.js";
import { createEmployee, deleteEmployee, getEmployees, reinstateEmployee, resignEmployee, updateEmployee } from "../api/employees.js";
import { BaseSalaryDialog } from "../components/BaseSalaryDialog.jsx";
import { DependentsDialog } from "../components/DependentsDialog.jsx";
import { Dialog, Field, Panel } from "../components/Form.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { PayItemsDialog } from "../components/PayItemsDialog.jsx";
import { ProfileDialog } from "../components/ProfileDialog.jsx";
import { Table } from "../components/Table.jsx";
import { Tag } from "../components/Tag.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, formatDate, formatNumber, isWorking, nameSortKey, searchable, STATUS_LABELS, today } from "../lib/format.js";

const POSITIONS = ["Nhân viên", "Trưởng nhóm", "Quản lý", "Phó giám đốc", "Giám đốc"];

function EmployeePanel({ employee, departments, onClose, onSaved, onAction }) {
    const working = !employee || isWorking(employee);
    // Giữ lại chức vụ cũ nếu nó không nằm trong danh sách
    const positions = [...new Set([...POSITIONS, ...(employee ? [employee.position] : [])])];

    async function save(data) {
        const { departmentId, ...rest } = data;
        // Backend lưu mã chấm công không có số 0 ở đầu
        const dto = { ...rest, name: data.name.trim(), attendanceCode: data.attendanceCode.trim().toUpperCase().replace(/^0+(?=.)/, "") };
        // Khi sửa, 0 nghĩa là bỏ khỏi phòng ban
        if (departmentId || employee) dto.departmentId = Number(departmentId);
        if (!employee) await createEmployee({ ...dto, baseSalary: Number(data.baseSalary) });
        else if (Object.keys(dto).some((key) => dto[key] !== (employee[key] ?? (key === "departmentId" ? 0 : "")))) await updateEmployee(employee.id, dto);
        onSaved(employee ? "Đã lưu thay đổi" : `Đã thêm ${dto.name}`);
    }

    return (
        <Panel
            title={employee ? employee.name : "Thêm nhân viên"}
            submitLabel={employee ? "Lưu thay đổi" : "Thêm nhân viên"}
            onSubmit={save}
            onClose={onClose}
            extra={employee && (
                <>
                    <button type="button" className="button button-text" onClick={() => onAction("profile", employee)}><IdCard aria-hidden />Giấy tờ và tài khoản ngân hàng</button>
                    <button type="button" className="button button-text" onClick={() => onAction("dependents", employee)}><Users aria-hidden />Người phụ thuộc</button>
                    <button type="button" className="button button-text" onClick={() => onAction("pay-items", employee)}><Coins aria-hidden />Phụ cấp, thưởng, khấu trừ</button>
                    {working ? (
                        <button type="button" className="button button-text" onClick={() => onAction("resign", employee)}><UserX aria-hidden />Cho nghỉ việc</button>
                    ) : (
                        <button type="button" className="button button-text" onClick={() => onAction("reinstate", employee)}><UserCheck aria-hidden />Nhận lại làm việc</button>
                    )}
                    <button type="button" className="button button-text-danger" onClick={() => onAction("delete", employee)}><Trash2 aria-hidden />Xóa hồ sơ nhập nhầm</button>
                </>
            )}
        >
            {!working && <p className="notice">Đã nghỉ việc, ngày làm cuối cùng {formatDate(employee.lastWorkDate)}.</p>}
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
            <Field label="Mã chấm công" hint="Số của người này trên máy chấm công. Để trống nếu máy dùng luôn mã nhân viên."><input name="attendanceCode" maxLength={20} defaultValue={employee?.attendanceCode ?? ""} /></Field>
            <Field label="Phòng ban">
                <select name="departmentId" defaultValue={employee?.departmentId ?? ""}>
                    <option value="">Chưa có</option>
                    {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
                </select>
            </Field>
            <Field label="Chức vụ">
                <select name="position" required defaultValue={employee?.position ?? ""}>
                    <option value="" disabled>Chọn chức vụ</option>
                    {positions.map((p) => <option key={p}>{p}</option>)}
                </select>
            </Field>
            {working && (
                <Field label="Trạng thái">
                    <select name="status" defaultValue={employee?.status ?? "ACTIVE"}>
                        <option value="ACTIVE">{STATUS_LABELS.ACTIVE}</option>
                        <option value="PROBATION">{STATUS_LABELS.PROBATION}</option>
                    </select>
                </Field>
            )}
            <div className="field-row">
                <Field label="Ngày vào làm"><input name="hireDate" type="date" required defaultValue={employee?.hireDate} /></Field>
                {employee ? (
                    <div className="field">
                        <span>Lương cơ bản</span>
                        <button type="button" className="button" aria-label={`Lương cơ bản ${formatNumber(employee.baseSalary, 0)} đồng, xem và đổi`} onClick={() => onAction("salary", employee)}>
                            {formatNumber(employee.baseSalary, 0)} ₫<Pencil aria-hidden />
                        </button>
                    </div>
                ) : (
                    <Field label="Lương cơ bản (₫)"><input name="baseSalary" type="number" min="1" step="any" required /></Field>
                )}
            </div>
        </Panel>
    );
}

function ActionDialog({ type, employee, onClose, onDone }) {
    const { id, name } = employee;
    if (type === "salary") return <BaseSalaryDialog employee={employee} onClose={onClose} />;
    if (type === "profile") return <ProfileDialog employee={employee} onClose={onClose} />;
    if (type === "dependents") return <DependentsDialog employee={employee} onClose={onClose} />;
    if (type === "pay-items") return <PayItemsDialog employee={employee} onClose={onClose} />;
    if (type === "resign") {
        return (
            <Dialog
                title={`Cho ${name} nghỉ việc?`}
                submitLabel="Cho nghỉ việc"
                onClose={onClose}
                onSubmit={async ({ lastWorkDate }) => {
                    await resignEmployee(id, lastWorkDate);
                    onDone(`${name} đã được chuyển sang danh sách nghỉ việc`);
                }}
            >
                <Field label="Ngày làm việc cuối cùng"><input name="lastWorkDate" type="date" min={employee.hireDate} max={today()} defaultValue={today()} required /></Field>
                <p>Hồ sơ, chấm công và bảng lương được giữ lại. Tài khoản nhân viên bị khóa ngay.</p>
                <p className="muted">Nếu người này có quyền Nhân sự hoặc Quản trị, quản trị viên cần tự khóa tài khoản đó.</p>
            </Dialog>
        );
    }
    if (type === "reinstate") {
        return (
            <Dialog
                title={`Nhận ${name} trở lại?`}
                submitLabel="Nhận lại làm việc"
                onClose={onClose}
                onSubmit={async ({ status }) => {
                    await reinstateEmployee(id, status);
                    onDone(`${name} đã trở lại làm việc`);
                }}
            >
                <Field label="Trạng thái">
                    <select name="status" defaultValue="ACTIVE">
                        <option value="ACTIVE">{STATUS_LABELS.ACTIVE}</option>
                        <option value="PROBATION">{STATUS_LABELS.PROBATION}</option>
                    </select>
                </Field>
                <p>Tài khoản đăng nhập vẫn bị khóa cho đến khi quản trị viên mở lại.</p>
            </Dialog>
        );
    }
    return (
        <Dialog
            title={`Xóa hồ sơ ${name}?`}
            submitLabel="Xóa hồ sơ"
            danger
            onClose={onClose}
            onSubmit={async () => {
                await deleteEmployee(id);
                onDone(`Đã xóa ${name}`);
            }}
        >
            <p>Chỉ xóa được người chưa có chấm công, lương và hợp đồng. Hồ sơ và tài khoản nhân viên sẽ mất, không thể hoàn tác.</p>
        </Dialog>
    );
}

export function EmployeesPage() {
    const query = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const departmentsQuery = useQuery({ queryKey: ["departments"], queryFn: getDepartments });
    const queryClient = useQueryClient();
    const toast = useToast();
    // null: đóng; "new": thêm mới; số: mã nhân viên đang sửa
    const [open, setOpen] = useState(null);
    // { type: "salary" | "profile" | "dependents" | "pay-items" | "resign" | "reinstate" | "delete", employee }
    const [dialog, setDialog] = useState(null);
    const [text, setText] = useState("");
    const [position, setPosition] = useState("");
    // "": mọi phòng ban; "none": chưa có phòng ban; còn lại: mã phòng ban
    const [department, setDepartment] = useState("");
    const [resigned, setResigned] = useState(false);
    const all = query.data ?? [];
    const departments = departmentsQuery.data ?? [];
    const departmentNames = new Map(departments.map((d) => [d.id, d.name]));
    const employees = all.filter((e) => isWorking(e) !== resigned);
    const editing = all.find((e) => e.id === open);

    function finish(message) {
        // Xóa hoặc sửa nhân viên ảnh hưởng cả chấm công, lương và tài khoản
        queryClient.invalidateQueries();
        toast(message);
        setOpen(null);
    }

    const needle = searchable(text.trim());
    const found = employees.filter(
        (e) => (!position || e.position === position)
            && (!department || String(e.departmentId ?? "none") === department)
            && [e.name, employeeCode(e.id), e.phone].some((v) => searchable(v).includes(needle)),
    );

    const columns = [
        { label: "Mã", sort: (e) => e.id, minor: true, cell: (e) => employeeCode(e.id) },
        { label: "Họ tên", sort: (e) => nameSortKey(e.name), cell: (e) => <button type="button" className="row-link" onClick={() => setOpen(e.id)}>{e.name}</button> },
        { label: "Phòng ban", minor: true, sort: (e) => departmentNames.get(e.departmentId) ?? "", cell: (e) => departmentNames.get(e.departmentId) ?? <span className="muted">Chưa có</span> },
        { label: "Chức vụ", sort: (e) => e.position, cell: (e) => e.position },
        { label: "Điện thoại", minor: true, cell: (e) => e.phone ?? "—" },
        { label: "Vào làm", minor: true, sort: (e) => e.hireDate, cell: (e) => formatDate(e.hireDate) },
        resigned
            ? { label: "Ngày làm cuối", sort: (e) => e.lastWorkDate, cell: (e) => formatDate(e.lastWorkDate) }
            : { label: "Trạng thái", minor: true, sort: (e) => STATUS_LABELS[e.status], cell: (e) => <Tag tone={e.status === "ACTIVE" ? "good" : "idle"}>{STATUS_LABELS[e.status]}</Tag> },
        { label: "Lương cơ bản (₫)", num: true, sort: (e) => e.baseSalary, cell: (e) => formatNumber(e.baseSalary, 0) },
    ];
    const addButton = <button type="button" className="button button-primary" onClick={() => setOpen("new")}><Plus aria-hidden />Thêm nhân viên</button>;

    return (
        <Page
            title="Nhân viên"
            actions={addButton}
            panel={(open === "new" || editing) && (
                <EmployeePanel key={open} employee={editing} departments={departments} onClose={() => setOpen(null)} onSaved={finish} onAction={(type, employee) => setDialog({ type, employee })} />
            )}
        >
            <Loaded queries={[query, departmentsQuery]}>
                {() => all.length === 0 ? (
                    <Empty title="Chưa có nhân viên">Thêm hồ sơ đầu tiên. Mã nhân viên được cấp tự động và dùng trong file chấm công.</Empty>
                ) : (
                    <>
                        <div className="filters">
                            <input type="search" aria-label="Tìm nhân viên" placeholder="Tìm tên, mã hoặc số điện thoại" value={text} onChange={(e) => setText(e.target.value)} />
                            <select aria-label="Lọc theo phòng ban" value={department} onChange={(e) => setDepartment(e.target.value)}>
                                <option value="">Mọi phòng ban</option>
                                {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
                                <option value="none">Chưa có phòng ban</option>
                            </select>
                            <select aria-label="Lọc theo chức vụ" value={position} onChange={(e) => setPosition(e.target.value)}>
                                <option value="">Mọi chức vụ</option>
                                {[...new Set([...POSITIONS, ...employees.map((e) => e.position)])].map((p) => <option key={p}>{p}</option>)}
                            </select>
                            <select aria-label="Lọc theo tình trạng làm việc" value={resigned ? "resigned" : "working"} onChange={(e) => setResigned(e.target.value === "resigned")}>
                                <option value="working">Đang làm việc</option>
                                <option value="resigned">Đã nghỉ việc</option>
                            </select>
                            <span role="status">{found.length === employees.length ? `${employees.length} người` : `${found.length} trong ${employees.length} người`}</span>
                        </div>
                        {found.length ? (
                            <Table key={resigned} caption="Danh sách nhân viên" columns={columns} rows={found} selected={open} />
                        ) : employees.length === 0 ? (
                            <Empty title={resigned ? "Chưa có ai nghỉ việc" : "Không còn ai đang làm việc"}>
                                {resigned ? "Người đã nghỉ việc hiện ở đây, kèm toàn bộ hồ sơ cũ." : "Chọn “Đã nghỉ việc” ở bộ lọc để xem hồ sơ cũ."}
                            </Empty>
                        ) : (
                            <Empty picture={null} title="Không tìm thấy ai" action={<button type="button" className="button" onClick={() => { setText(""); setPosition(""); setDepartment(""); }}>Bỏ bộ lọc</button>}>
                                Thử từ khóa khác. Có thể gõ không dấu.
                            </Empty>
                        )}
                    </>
                )}
            </Loaded>
            {dialog && <ActionDialog {...dialog} onClose={() => setDialog(null)} onDone={finish} />}
        </Page>
    );
}
