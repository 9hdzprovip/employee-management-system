import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
    AlarmClockPlus, Banknote, Building2, CalendarHeart, FileSignature, Fingerprint, KeyRound, LayoutDashboard, LogOut, Mail, Menu,
    ScrollText, SlidersHorizontal, TreePalm, UserCog, UserPen, Users, UsersRound, Wallet,
} from "lucide-react";
import { useEffect, useState } from "react";
import { Navigate, NavLink, Route, Routes, useLocation, useNavigate } from "react-router";
import { changeEmail, changePassword, getCurrentUser, isMailEnabled, logout } from "./api/auth.js";
import { getLeave, getTeamLeave } from "./api/leave.js";
import { getOvertime, getTeamOvertime } from "./api/overtime.js";
import { getWaitingProfileRequests } from "./api/profileRequests.js";
import { Dialog, Field, PasswordField } from "./components/Form.jsx";
import { Empty } from "./components/Page.jsx";
import { useToast } from "./components/Toast.jsx";
import { APP_NAME } from "./lib/app.js";
import { ROLE_LABELS, today } from "./lib/format.js";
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

const isAdmin = (user) => user.role === "ADMIN";
const isEmployee = (user) => user.employeeId != null;
// Trưởng phòng, khác với isManager ở trên là quyền ADMIN hoặc HR
const isTeamLead = (user) => user.managesTeam;

const thisYear = () => Number(today().slice(0, 4));
const countPending = (requests) => requests.filter((r) => r.status === "PENDING").length;

// Truy vấn cho số việc đang chờ cạnh tên trang. Dùng chung khóa với trang đó, nên duyệt xong là số tự đổi.
const waiting = {
    leave: () => ({ queryKey: ["leave", thisYear()], queryFn: () => getLeave(thisYear()), select: countPending }),
    overtime: () => ({ queryKey: ["overtime", thisYear()], queryFn: () => getOvertime(thisYear()), select: countPending }),
    profile: () => ({ queryKey: ["profile-requests", "waiting"], queryFn: getWaitingProfileRequests, select: (names) => names.length }),
    teamLeave: () => ({ queryKey: ["team", "leave", thisYear()], queryFn: () => getTeamLeave(thisYear()), select: countPending }),
    teamOvertime: () => ({ queryKey: ["team", "overtime", thisYear()], queryFn: () => getTeamOvertime(thisYear()), select: countPending }),
};

// Thêm trang mới: thêm một dòng ở đây, trong nhóm hợp với nó. Quyền thật sự do backend kiểm tra (SecurityConfig).
const MENU = [
    {
        pages: [
            { path: "/tong-quan", label: "Tổng quan", icon: LayoutDashboard, Component: OverviewPage, allowed: isManager },
        ],
    },
    {
        label: "Nhân sự",
        pages: [
            { path: "/nhan-vien", label: "Nhân viên", icon: Users, Component: EmployeesPage, allowed: isManager },
            { path: "/phong-ban", label: "Phòng ban", icon: Building2, Component: DepartmentsPage, allowed: isManager },
            { path: "/hop-dong", label: "Hợp đồng", icon: FileSignature, Component: ContractsPage, allowed: isManager },
            { path: "/yeu-cau-sua-thong-tin", label: "Duyệt sửa hồ sơ", icon: UserPen, waiting: waiting.profile, Component: ProfileRequestsPage, allowed: isManager },
        ],
    },
    {
        label: "Thời gian làm việc",
        pages: [
            { path: "/cham-cong", label: "Chấm công", icon: Fingerprint, Component: AttendancePage, allowed: isManager },
            { path: "/nghi-phep", label: "Nghỉ phép", icon: TreePalm, waiting: waiting.leave, Component: LeavePage, allowed: isManager },
            { path: "/tang-ca", label: "Tăng ca", icon: AlarmClockPlus, waiting: waiting.overtime, Component: OvertimePage, allowed: isManager },
            { path: "/ngay-le", label: "Ngày lễ", icon: CalendarHeart, Component: HolidaysPage, allowed: isManager },
        ],
    },
    {
        label: "Tiền lương",
        pages: [
            { path: "/luong", label: "Bảng lương", icon: Banknote, Component: SalaryPage, allowed: isManager },
            { path: "/cau-hinh-luong", label: "Cấu hình lương", icon: SlidersHorizontal, Component: PayrollSettingsPage, allowed: isManager },
        ],
    },
    {
        label: "Hệ thống",
        pages: [
            { path: "/tai-khoan", label: "Tài khoản", icon: UserCog, Component: AccountsPage, allowed: isAdmin },
            { path: "/nhat-ky", label: "Nhật ký", icon: ScrollText, Component: AuditLogPage, allowed: isAdmin },
        ],
    },
    {
        label: "Cá nhân",
        pages: [
            { path: "/toi", label: "Lương của tôi", icon: Wallet, Component: MyPage, allowed: isEmployee },
            { path: "/nghi-phep-cua-toi", label: "Nghỉ phép của tôi", icon: TreePalm, Component: MyLeavePage, allowed: isEmployee },
            { path: "/tang-ca-cua-toi", label: "Tăng ca của tôi", icon: AlarmClockPlus, Component: MyOvertimePage, allowed: isEmployee },
        ],
    },
    {
        label: "Phòng của tôi",
        pages: [
            { path: "/phong-toi-quan-ly", label: "Phòng tôi quản lý", icon: UsersRound, Component: TeamPage, allowed: isTeamLead },
            { path: "/duyet-nghi-phep", label: "Duyệt nghỉ phép", icon: TreePalm, waiting: waiting.teamLeave, Component: TeamLeavePage, allowed: isTeamLead },
            { path: "/duyet-tang-ca", label: "Duyệt tăng ca", icon: AlarmClockPlus, waiting: waiting.teamOvertime, Component: TeamOvertimePage, allowed: isTeamLead },
        ],
    },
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
                <Empty picture="dark" title="Không kết nối được máy chủ" action={<button type="button" className="button button-primary" onClick={restoreSession}>Thử lại</button>}>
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

/** Số đơn chờ duyệt. Chưa tải được hoặc không có đơn nào thì không hiện gì */
function WaitingCount({ query }) {
    const { data } = useQuery(query);
    return data > 0 && <span className="rail-count">{data}<span className="sr-only"> đơn chờ duyệt</span></span>;
}

function Shell({ user, onSignOut, onUserChange }) {
    const [menuOpen, setMenuOpen] = useState(false);
    const [changingPassword, setChangingPassword] = useState(false);
    const [changingEmail, setChangingEmail] = useState(false);
    const { data: mailEnabled } = useQuery({ queryKey: ["mail-enabled"], queryFn: isMailEnabled });
    const toast = useToast();
    const { pathname } = useLocation();
    const groups = MENU.map((g) => ({ ...g, pages: g.pages.filter((p) => p.allowed(user)) })).filter((g) => g.pages.length);
    const pages = groups.flatMap((g) => g.pages);

    useEffect(() => {
        setMenuOpen(false);
        window.scrollTo(0, 0);
        // Menu dài hơn màn hình thì cuộn tới trang đang mở
        document.querySelector(".rail nav [aria-current]")?.scrollIntoView({ block: "nearest" });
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
                        {groups.map((g) => (
                            <div key={g.pages[0].path} role="group" aria-label={g.label}>
                                {/* Chỉ có một nhóm thì tên nhóm không giúp được gì */}
                                {g.label && groups.length > 1 && <span className="rail-group" aria-hidden>{g.label}</span>}
                                {g.pages.map((p) => (
                                    <NavLink key={p.path} to={p.path}>
                                        <p.icon aria-hidden />
                                        <span>{p.label}</span>
                                        {p.waiting && <WaitingCount query={p.waiting()} />}
                                    </NavLink>
                                ))}
                            </div>
                        ))}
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
