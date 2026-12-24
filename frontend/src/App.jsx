import { useQuery, useQueryClient } from "@tanstack/react-query";
import { KeyRound, LogOut, Mail, Menu } from "lucide-react";
import { useEffect, useState } from "react";
import { Navigate, NavLink, Route, Routes, useLocation, useNavigate } from "react-router";
import { changeEmail, changePassword, getCurrentUser, isMailEnabled, logout } from "./api/auth.js";
import { Dialog, Field, PasswordField } from "./components/Form.jsx";
import { Empty } from "./components/Page.jsx";
import { useToast } from "./components/Toast.jsx";
import { APP_NAME } from "./lib/app.js";
import { ROLE_LABELS } from "./lib/format.js";
import { MonthProvider, UserContext } from "./lib/session.jsx";
import { AccountsPage } from "./pages/AccountsPage.jsx";
import { AttendancePage } from "./pages/AttendancePage.jsx";
import { AuditLogPage } from "./pages/AuditLogPage.jsx";
import { ContractsPage } from "./pages/ContractsPage.jsx";
import { DepartmentsPage } from "./pages/DepartmentsPage.jsx";
import { EmployeesPage } from "./pages/EmployeesPage.jsx";
import { HolidaysPage } from "./pages/HolidaysPage.jsx";
import { LeavePage } from "./pages/LeavePage.jsx";
import { LoginPage, RESET_PATH } from "./pages/LoginPage.jsx";
import { MyLeavePage } from "./pages/MyLeavePage.jsx";
import { MyPage } from "./pages/MyPage.jsx";
import { MyOvertimePage } from "./pages/MyOvertimePage.jsx";
import { OvertimePage } from "./pages/OvertimePage.jsx";
import { OverviewPage } from "./pages/OverviewPage.jsx";
import { PayrollSettingsPage } from "./pages/PayrollSettingsPage.jsx";
import { ProfileRequestsPage } from "./pages/ProfileRequestsPage.jsx";
import { SalaryPage } from "./pages/SalaryPage.jsx";
import { TeamLeavePage } from "./pages/TeamLeavePage.jsx";
import { TeamOvertimePage } from "./pages/TeamOvertimePage.jsx";
import { TeamPage } from "./pages/TeamPage.jsx";

const isManager = (user) => user.role === "ADMIN" || user.role === "HR";

// Thêm trang mới: thêm một dòng ở đây. Quyền thật sự do backend kiểm tra (SecurityConfig).
const PAGES = [
    { path: "/tong-quan", label: "Tổng quan", Component: OverviewPage, allowed: isManager },
    { path: "/nhan-vien", label: "Nhân viên", Component: EmployeesPage, allowed: isManager },
    { path: "/yeu-cau-sua-thong-tin", label: "Yêu cầu sửa thông tin", Component: ProfileRequestsPage, allowed: isManager },
    { path: "/phong-ban", label: "Phòng ban", Component: DepartmentsPage, allowed: isManager },
    { path: "/hop-dong", label: "Hợp đồng", Component: ContractsPage, allowed: isManager },
    { path: "/ngay-le", label: "Ngày lễ", Component: HolidaysPage, allowed: isManager },
    { path: "/nghi-phep", label: "Nghỉ phép", Component: LeavePage, allowed: isManager },
    { path: "/tang-ca", label: "Tăng ca", Component: OvertimePage, allowed: isManager },
    { path: "/cham-cong", label: "Chấm công", Component: AttendancePage, allowed: isManager },
    { path: "/luong", label: "Bảng lương", Component: SalaryPage, allowed: isManager },
    { path: "/cau-hinh-luong", label: "Cấu hình lương", Component: PayrollSettingsPage, allowed: isManager },
    { path: "/tai-khoan", label: "Tài khoản", Component: AccountsPage, allowed: (user) => user.role === "ADMIN" },
    { path: "/nhat-ky", label: "Nhật ký", Component: AuditLogPage, allowed: (user) => user.role === "ADMIN" },
    { path: "/toi", label: "Lương của tôi", Component: MyPage, allowed: (user) => user.employeeId != null },
    { path: "/nghi-phep-cua-toi", label: "Nghỉ phép của tôi", Component: MyLeavePage, allowed: (user) => user.employeeId != null },
    { path: "/tang-ca-cua-toi", label: "Tăng ca của tôi", Component: MyOvertimePage, allowed: (user) => user.employeeId != null },
    // Trưởng phòng, khác với isManager ở trên là quyền ADMIN hoặc HR
    { path: "/phong-toi-quan-ly", label: "Phòng tôi quản lý", Component: TeamPage, allowed: (user) => user.managesTeam },
    { path: "/duyet-nghi-phep", label: "Duyệt nghỉ phép", Component: TeamLeavePage, allowed: (user) => user.managesTeam },
    { path: "/duyet-tang-ca", label: "Duyệt tăng ca", Component: TeamOvertimePage, allowed: (user) => user.managesTeam },
];

export function App() {
    // undefined: đang kiểm tra phiên đăng nhập; null: chưa đăng nhập
    const [user, setUser] = useState(undefined);
    const [notice, setNotice] = useState("");
    const [offline, setOffline] = useState(false);
    const queryClient = useQueryClient();
    const navigate = useNavigate();
    const { pathname } = useLocation();

    function signOut(message) {
        queryClient.clear();
        sessionStorage.clear();
        setNotice(message);
        setUser(null);
    }

    function restoreSession() {
        setOffline(false);
        getCurrentUser().then(setUser, () => setOffline(true));
    }

    useEffect(() => {
        restoreSession();
        const onExpired = () => signOut("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
        window.addEventListener("session-expired", onExpired);
        return () => window.removeEventListener("session-expired", onExpired);
    }, []);

    if (offline) {
        return (
            <main className="offline">
                <Empty title="Không kết nối được máy chủ" action={<button type="button" className="button button-primary" onClick={restoreSession}>Thử lại</button>}>
                    Kiểm tra backend đang chạy rồi thử lại.
                </Empty>
            </main>
        );
    }
    if (user === undefined) return null;
    // Mở link đặt lại mật khẩu khi trình duyệt đang đăng nhập, có thể bằng tài khoản khác
    if (user === null || pathname === RESET_PATH) {
        return (
            <LoginPage
                notice={notice}
                onLogin={setUser}
                onReset={async () => {
                    if (user) await logout().catch(() => {});
                    signOut("Đã đặt lại mật khẩu. Hãy đăng nhập bằng mật khẩu mới.");
                    navigate("/", { replace: true });
                }}
            />
        );
    }
    return (
        <UserContext value={user}>
            <MonthProvider>
                <Shell user={user} onSignOut={signOut} onUserChange={restoreSession} />
            </MonthProvider>
        </UserContext>
    );
}

function Shell({ user, onSignOut, onUserChange }) {
    const [menuOpen, setMenuOpen] = useState(false);
    const [changingPassword, setChangingPassword] = useState(false);
    const [changingEmail, setChangingEmail] = useState(false);
    const { data: mailEnabled } = useQuery({ queryKey: ["mail-enabled"], queryFn: isMailEnabled });
    const toast = useToast();
    const { pathname } = useLocation();
    const pages = PAGES.filter((p) => p.allowed(user));

    useEffect(() => {
        setMenuOpen(false);
        window.scrollTo(0, 0);
    }, [pathname]);

    async function signOut() {
        try {
            await logout();
            onSignOut("Bạn đã đăng xuất.");
        } catch (e) {
            toast(e.message, "error");
        }
    }

    return (
        <div className="shell">
            <div className="rail">
                <div className="rail-head">
                    <span className="wordmark"><img src="/logo.svg" alt="" width="32" height="32" />{APP_NAME}</span>
                    <button type="button" className="rail-toggle" aria-label="Menu" aria-expanded={menuOpen} onClick={() => setMenuOpen(!menuOpen)}><Menu aria-hidden /></button>
                </div>
                <div className={menuOpen ? "rail-body is-open" : "rail-body"}>
                    <nav aria-label="Menu chính">
                        {pages.map((p) => <NavLink key={p.path} to={p.path}>{p.label}</NavLink>)}
                    </nav>
                    <div className="rail-user">
                        <strong>{user.employeeName ?? user.username}</strong>
                        <span>{ROLE_LABELS[user.role]}</span>
                        {mailEnabled && <button type="button" onClick={() => setChangingEmail(true)}><Mail aria-hidden />{user.email ? "Đổi email nhận thư" : "Thêm email nhận thư"}</button>}
                        <button type="button" onClick={() => setChangingPassword(true)}><KeyRound aria-hidden />Đổi mật khẩu</button>
                        <button type="button" onClick={signOut}><LogOut aria-hidden />Đăng xuất</button>
                    </div>
                </div>
            </div>
            <main>
                {pages.length ? (
                    <Routes>
                        {pages.map(({ path, Component }) => <Route key={path} path={path} element={<Component />} />)}
                        <Route path="*" element={<Navigate to={pages[0].path} replace />} />
                    </Routes>
                ) : (
                    <Empty title="Tài khoản chưa gắn với nhân viên">Liên hệ quản trị viên để được cập nhật.</Empty>
                )}
            </main>
            {changingEmail && (
                <Dialog
                    title="Email nhận thư"
                    submitLabel="Lưu email"
                    onClose={() => setChangingEmail(false)}
                    onSubmit={async ({ email, current }) => {
                        await changeEmail(current, email);
                        toast(email ? "Đã lưu email" : "Đã xóa email");
                        onUserChange();
                    }}
                >
                    <p className="muted">Dùng để nhận link khi quên mật khẩu, kết quả duyệt đơn và tin có phiếu lương.</p>
                    <Field label="Email" hint={user.email ? "Để trống nếu không muốn nhận thư nữa" : undefined}><input type="email" name="email" autoComplete="email" maxLength={100} defaultValue={user.email ?? ""} required={!user.email} /></Field>
                    <PasswordField label="Mật khẩu hiện tại" name="current" autoComplete="current-password" />
                </Dialog>
            )}
            {changingPassword && (
                <Dialog
                    title="Đổi mật khẩu"
                    submitLabel="Đổi mật khẩu"
                    onClose={() => setChangingPassword(false)}
                    onSubmit={async ({ current, next, repeat }) => {
                        if (next !== repeat) throw new Error("Hai lần nhập mật khẩu mới không giống nhau");
                        await changePassword(current, next);
                        onSignOut("Đã đổi mật khẩu. Vui lòng đăng nhập lại.");
                    }}
                >
                    <PasswordField label="Mật khẩu hiện tại" name="current" autoComplete="current-password" />
                    <PasswordField label="Mật khẩu mới" hint="Ít nhất 8 ký tự" name="next" autoComplete="new-password" minLength={8} />
                    <PasswordField label="Nhập lại mật khẩu mới" name="repeat" autoComplete="new-password" minLength={8} />
                </Dialog>
            )}
        </div>
    );
}
