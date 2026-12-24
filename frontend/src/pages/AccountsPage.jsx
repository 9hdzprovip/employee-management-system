import { useQuery, useQueryClient } from "@tanstack/react-query";
import { KeyRound, Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { createAccount, deleteAccount, getAccounts, resetPassword, updateAccount } from "../api/accounts.js";
import { getEmployees } from "../api/employees.js";
import { Dialog, Field, Panel, PasswordField } from "../components/Form.jsx";
import { Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { Tag } from "../components/Tag.jsx";
import { useToast } from "../components/Toast.jsx";
import { employeeCode, isWorking, ROLE_LABELS } from "../lib/format.js";
import { useUser } from "../lib/session.jsx";

const ROLES = [
    ["EMPLOYEE", "Chỉ xem chấm công và lương của mình"],
    ["HR", "Quản lý nhân viên, chấm công và bảng lương"],
    ["ADMIN", "Như nhân sự, thêm quyền quản lý tài khoản"],
];

const NewPassword = ({ label }) => (
    <PasswordField label={label} hint="Ít nhất 8 ký tự" name="password" autoComplete="new-password" minLength={8} />
);

function AccountPanel({ account, isSelf, accounts, employees, onClose, onSaved, onAction }) {
    const [role, setRole] = useState(account?.role ?? "EMPLOYEE");
    const taken = new Set(accounts.filter((a) => a.id !== account?.id).map((a) => a.employeeId));

    async function save({ username, password, employeeId, email, enabled }) {
        const access = { role, employeeId: employeeId ? Number(employeeId) : null, email };
        if (account) await updateAccount(account.id, { ...access, enabled: isSelf || enabled === "on" });
        else await createAccount({ username, password, ...access });
        onSaved(account ? "Đã lưu thay đổi" : `Đã tạo tài khoản ${username}`);
    }

    return (
        <Panel
            title={account ? account.username : "Thêm tài khoản"}
            submitLabel={account ? "Lưu thay đổi" : "Tạo tài khoản"}
            onSubmit={save}
            onClose={onClose}
            extra={account && !isSelf && (
                <>
                    <button type="button" className="button button-text" onClick={() => onAction("password", account)}><KeyRound aria-hidden />Đặt lại mật khẩu</button>
                    <button type="button" className="button button-text-danger" onClick={() => onAction("delete", account)}><Trash2 aria-hidden />Xóa tài khoản</button>
                </>
            )}
        >
            {!account && (
                <>
                    <Field label="Tên đăng nhập" hint="Chữ không dấu, số, dấu chấm, gạch dưới hoặc gạch ngang">
                        <input name="username" pattern="[A-Za-z0-9._\-]{3,50}" title="3–50 ký tự: chữ không dấu, số, dấu chấm, gạch dưới hoặc gạch ngang" autoComplete="off" autoCapitalize="none" required />
                    </Field>
                    <NewPassword label="Mật khẩu ban đầu" />
                </>
            )}
            <fieldset className="roles" disabled={isSelf}>
                <legend>Quyền</legend>
                {ROLES.map(([value, description]) => (
                    <label key={value}>
                        <input type="radio" name="role" value={value} checked={role === value} onChange={() => setRole(value)} />
                        <span><strong>{ROLE_LABELS[value]}</strong>{description}</span>
                    </label>
                ))}
            </fieldset>
            <Field label="Gắn với nhân viên" hint={role === "EMPLOYEE" ? "Bắt buộc, để biết hiện lương của ai" : "Không bắt buộc. Có gắn thì xem được lương của mình"}>
                <select name="employeeId" required={role === "EMPLOYEE"} defaultValue={account?.employeeId ?? ""}>
                    <option value="">Không gắn</option>
                    {employees.filter((e) => !taken.has(e.id) && (isWorking(e) || e.id === account?.employeeId)).map((e) => <option key={e.id} value={e.id}>{employeeCode(e.id)} {e.name}</option>)}
                </select>
            </Field>
            <Field label="Email nhận thư" hint="Không bắt buộc. Nhận link khi quên mật khẩu và các thông báo"><input type="email" name="email" autoComplete="off" maxLength={100} defaultValue={account?.email ?? ""} /></Field>
            {account && !isSelf && (
                <label className="check"><input type="checkbox" name="enabled" defaultChecked={account.enabled} />Cho phép đăng nhập</label>
            )}
            {isSelf && <p className="notice">Đây là tài khoản của bạn, nên không thể tự khóa hoặc tự bỏ quyền quản trị.</p>}
        </Panel>
    );
}

export function AccountsPage() {
    const user = useUser();
    const queryClient = useQueryClient();
    const toast = useToast();
    const query = useQuery({ queryKey: ["accounts"], queryFn: getAccounts });
    const employeesQuery = useQuery({ queryKey: ["employees"], queryFn: getEmployees });
    const [open, setOpen] = useState(null);
    const [dialog, setDialog] = useState(null);
    const accounts = query.data ?? [];
    const editing = accounts.find((a) => a.id === open);

    function finish(message) {
        queryClient.invalidateQueries({ queryKey: ["accounts"] });
        toast(message);
        setOpen(null);
    }

    const columns = [
        { label: "Tên đăng nhập", sort: (a) => a.username, cell: (a) => <><button type="button" className="row-link" onClick={() => setOpen(a.id)}>{a.username}</button>{a.id === user.id && <span className="muted"> (bạn)</span>}</> },
        { label: "Quyền", sort: (a) => ROLE_LABELS[a.role], cell: (a) => ROLE_LABELS[a.role] },
        { label: "Nhân viên", minor: true, sort: (a) => a.employeeName ?? "", cell: (a) => a.employeeName ?? <span className="muted">Không gắn</span> },
        { label: "Email", minor: true, sort: (a) => a.email ?? "", cell: (a) => a.email ?? <span className="muted">Chưa có</span> },
        { label: "Đăng nhập", cell: (a) => <Tag tone={a.enabled ? "good" : "bad"}>{a.enabled ? "Được phép" : "Đã khóa"}</Tag> },
    ];

    return (
        <Page
            title="Tài khoản"
            actions={<button type="button" className="button button-primary" onClick={() => setOpen("new")}><Plus aria-hidden />Thêm tài khoản</button>}
            panel={(open === "new" || editing) && (
                <AccountPanel
                    key={open}
                    account={editing}
                    isSelf={editing?.id === user.id}
                    accounts={accounts}
                    employees={employeesQuery.data ?? []}
                    onClose={() => setOpen(null)}
                    onSaved={finish}
                    onAction={(type, account) => setDialog({ type, account })}
                />
            )}
        >
            <Loaded queries={[query, employeesQuery]}>
                {() => <Table caption="Danh sách tài khoản" columns={columns} rows={accounts} selected={open} />}
            </Loaded>
            {dialog?.type === "password" && (
                <Dialog
                    title={`Đặt lại mật khẩu cho ${dialog.account.username}`}
                    submitLabel="Đặt lại mật khẩu"
                    onClose={() => setDialog(null)}
                    onSubmit={async ({ password }) => {
                        await resetPassword(dialog.account.id, password);
                        toast(`Đã đặt lại mật khẩu cho ${dialog.account.username}`);
                    }}
                >
                    <NewPassword label="Mật khẩu mới" />
                    <p className="muted">Tài khoản sẽ bị đăng xuất khỏi mọi thiết bị.</p>
                </Dialog>
            )}
            {dialog?.type === "delete" && (
                <Dialog
                    title={`Xóa tài khoản ${dialog.account.username}?`}
                    submitLabel="Xóa tài khoản"
                    danger
                    onClose={() => setDialog(null)}
                    onSubmit={async () => {
                        await deleteAccount(dialog.account.id);
                        finish(`Đã xóa tài khoản ${dialog.account.username}`);
                    }}
                >
                    <p>Người này không đăng nhập được nữa. Hồ sơ nhân viên, chấm công và lương vẫn được giữ.</p>
                </Dialog>
            )}
        </Page>
    );
}
