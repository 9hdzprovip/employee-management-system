import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { createDepartment, deleteDepartment, getDepartments, updateDepartment } from "../api/departments.js";
import { getEmployees } from "../api/employees.js";
import { Dialog, Field, Panel } from "../components/Form.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, isWorking, nameSortKey } from "../lib/format.js";

function DepartmentPanel({ department, candidates, onClose, onSaved, onDelete }) {
    async function save({ name, managerId }) {
        const dto = { name, managerId: managerId ? Number(managerId) : null };
        if (department) await updateDepartment(department.id, dto);
        else await createDepartment(dto);
        onSaved(department ? "Đã lưu thay đổi" : `Đã thêm ${name}`);
    }

    return (
        <Panel
            title={department ? department.name : "Thêm phòng ban"}
            submitLabel={department ? "Lưu thay đổi" : "Thêm phòng ban"}
            onSubmit={save}
            onClose={onClose}
            extra={department && <button type="button" className="button button-text-danger" onClick={() => onDelete(department)}><Trash2 aria-hidden />Xóa phòng ban</button>}
        >
            <Field label="Tên phòng ban"><input name="name" maxLength={100} required defaultValue={department?.name} /></Field>
            <Field label="Trưởng phòng" hint="Có thể chọn người ở phòng khác nếu họ kiêm nhiệm">
                <select name="managerId" defaultValue={department?.managerId ?? ""}>
                    <option value="">Chưa có</option>
                    {candidates.map((e) => <option key={e.id} value={e.id}>{employeeCode(e.id)} {e.name}</option>)}
                </select>
            </Field>
        </Panel>
    );
}

export function DepartmentsPage() {
    const query = useQuery({ queryKey: ["departments"], queryFn: getDepartments });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const queryClient = useQueryClient();
    const toast = useToast();
    // null: đóng; "new": thêm mới; số: mã phòng ban đang sửa
    const [open, setOpen] = useState(null);
    const [deleting, setDeleting] = useState(null);
    const departments = query.data ?? [];
    const working = (employeesQuery.data ?? []).filter(isWorking);
    const editing = departments.find((d) => d.id === open);
    const names = new Map(working.map((e) => [e.id, e.name]));
    const size = (d) => working.filter((e) => e.departmentId === d.id).length;
    const unassigned = working.filter((e) => e.departmentId == null).length;

    function finish(message) {
        queryClient.invalidateQueries({ queryKey: ["departments"] });
        queryClient.invalidateQueries({ queryKey: ["employees"] });
        toast(message);
        setOpen(null);
    }

    const columns = [
        { label: "Phòng ban", sort: (d) => d.name, cell: (d) => <button type="button" className="row-link" onClick={() => setOpen(d.id)}>{d.name}</button> },
        { label: "Trưởng phòng", sort: (d) => nameSortKey(names.get(d.managerId)), cell: (d) => names.get(d.managerId) ?? <span className="muted">Chưa có</span> },
        { label: "Số người", num: true, sort: size, cell: size },
    ];

    return (
        <Page
            title="Phòng ban"
            actions={<button type="button" className="button button-primary" onClick={() => setOpen("new")}><Plus aria-hidden />Thêm phòng ban</button>}
            panel={(open === "new" || editing) && (
                <DepartmentPanel key={open} department={editing} candidates={working} onClose={() => setOpen(null)} onSaved={finish} onDelete={setDeleting} />
            )}
        >
            <Loaded queries={[query, employeesQuery]}>
                {() => departments.length ? (
                    <>
                        <Table caption="Danh sách phòng ban" columns={columns} rows={departments} selected={open} />
                        {unassigned > 0 && <p className="table-note">{unassigned} người chưa thuộc phòng ban nào. Chọn phòng ban trong hồ sơ của họ ở trang Nhân viên.</p>}
                    </>
                ) : (
                    <Empty title="Chưa có phòng ban">Thêm phòng ban, sau đó chọn phòng ban cho từng người ở trang Nhân viên.</Empty>
                )}
            </Loaded>
            {deleting && (
                <Dialog
                    title={`Xóa ${deleting.name}?`}
                    submitLabel="Xóa phòng ban"
                    danger
                    onClose={() => setDeleting(null)}
                    onSubmit={async () => {
                        await deleteDepartment(deleting.id);
                        finish(`Đã xóa ${deleting.name}`);
                    }}
                >
                    <p>Chỉ xóa được khi phòng ban không còn người đang làm việc.</p>
                </Dialog>
            )}
        </Page>
    );
}
