import { useQuery } from "@tanstack/react-query";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { useState } from "react";
import { AUDIT_PAGE_SIZE, getAuditLogs } from "../api/auditLogs.js";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { formatDateTime, formatNumber } from "../lib/format.js";

// Khớp với AuditAction ở backend
const GROUP_LABELS = {
    BASE_SALARY: "Lương cơ bản",
    PAYROLL_SETTING: "Cấu hình lương",
    PAYROLL: "Chấm công và bảng lương",
    PROFILE: "Thông tin cá nhân",
    ACCESS: "Tài khoản và quyền",
};
const ACTION_LABELS = {
    BASE_SALARY_ADDED: "Thêm mức lương",
    BASE_SALARY_CHANGED: "Sửa mức lương",
    BASE_SALARY_DELETED: "Xóa mức lương",
    PAYROLL_SETTING_ADDED: "Thêm cấu hình lương",
    PAYROLL_SETTING_CHANGED: "Sửa cấu hình lương",
    PAYROLL_SETTING_DELETED: "Xóa cấu hình lương",
    ATTENDANCE_IMPORTED: "Nhập chấm công",
    ATTENDANCE_DAY_CHANGED: "Sửa ngày công",
    ATTENDANCE_DAY_CONFIRMED: "Xác nhận ngày công",
    ATTENDANCE_DAY_DELETED: "Xóa ngày công",
    LEAVE_APPROVED: "Duyệt nghỉ phép",
    LEAVE_CANCELLED: "Hủy đơn nghỉ phép",
    LEAVE_ALLOWANCE_CHANGED: "Đổi số phép năm",
    OVERTIME_APPROVED: "Duyệt tăng ca",
    OVERTIME_CANCELLED: "Hủy đơn tăng ca",
    PAY_ITEM_ADDED: "Thêm khoản lương",
    PAY_ITEM_CHANGED: "Sửa khoản lương",
    PAY_ITEM_DELETED: "Xóa khoản lương",
    HOLIDAY_ADDED: "Thêm ngày lễ",
    HOLIDAY_CHANGED: "Sửa ngày lễ",
    HOLIDAY_DELETED: "Xóa ngày lễ",
    DEPENDENT_ADDED: "Thêm người phụ thuộc",
    DEPENDENT_CHANGED: "Sửa người phụ thuộc",
    DEPENDENT_DELETED: "Xóa người phụ thuộc",
    PAYROLL_CALCULATED: "Tính lương",
    PAYROLL_CLOSED: "Chốt lương",
    PAYROLL_REOPENED: "Mở lại bảng lương",
    PROFILE_REQUEST_APPROVED: "Duyệt sửa thông tin",
    ACCOUNT_CREATED: "Tạo tài khoản",
    ACCOUNT_ROLE_CHANGED: "Đổi quyền",
    ACCOUNT_LOCKED: "Khóa tài khoản",
    ACCOUNT_UNLOCKED: "Mở khóa tài khoản",
    ACCOUNT_LINK_CHANGED: "Đổi nhân viên gắn kèm",
    ACCOUNT_PASSWORD_RESET: "Đặt lại mật khẩu",
    ACCOUNT_PASSWORD_CHANGED: "Đổi mật khẩu",
    ACCOUNT_PASSWORD_RECOVERED: "Đặt lại mật khẩu qua email",
    ACCOUNT_EMAIL_CHANGED: "Đổi email nhận thư",
    ACCOUNT_DELETED: "Xóa tài khoản",
    DEPARTMENT_MANAGER_CHANGED: "Đổi trưởng phòng",
};

const NO_FILTERS = { group: "", from: "", to: "" };

const COLUMNS = [
    { label: "Lúc", cell: (e) => formatDateTime(e.createdAt) },
    { label: "Người làm", cell: (e) => e.actorUsername ?? <span className="muted">Hệ thống</span> },
    { label: "Thao tác", cell: (e) => ACTION_LABELS[e.action] ?? e.action },
    { label: "Nội dung", cell: (e) => <div className="audit-detail"><strong>{e.target}</strong>{e.description}</div> },
];

export function AuditLogPage() {
    const [filters, setFilters] = useState(NO_FILTERS);
    const [page, setPage] = useState(0);
    // staleTime 0: thao tác ở trang khác không làm mới danh sách này, nên mở trang là tải lại
    const query = useQuery({ queryKey: ["audit-logs", filters, page], queryFn: () => getAuditLogs({ ...filters, page }), staleTime: 0 });
    const filtered = Object.values(filters).some(Boolean);

    function filter(change) {
        setFilters({ ...filters, ...change });
        setPage(0);
    }

    function turnTo(next) {
        setPage(next);
        window.scrollTo(0, 0);
    }

    return (
        <Page title="Nhật ký">
            <div className="filters">
                <select aria-label="Lọc theo nhóm thao tác" value={filters.group} onChange={(e) => filter({ group: e.target.value })}>
                    <option value="">Mọi thao tác</option>
                    {Object.entries(GROUP_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
                <label>Từ ngày <input type="date" value={filters.from} max={filters.to || undefined} onChange={(e) => filter({ from: e.target.value })} /></label>
                <label>đến ngày <input type="date" value={filters.to} min={filters.from || undefined} onChange={(e) => filter({ to: e.target.value })} /></label>
                {filtered && <button type="button" className="button button-text" onClick={() => filter(NO_FILTERS)}>Bỏ bộ lọc</button>}
            </div>
            <Loaded queries={[query]}>
                {({ items, total }) => total ? (
                    <>
                        <Table caption="Nhật ký thao tác, mới nhất trước" columns={COLUMNS} rows={items} />
                        <Pager page={page} total={total} count={items.length} onChange={turnTo} />
                    </>
                ) : filtered ? (
                    <Empty picture={null} title="Không có thao tác nào khớp bộ lọc">Thử khoảng ngày rộng hơn hoặc nhóm khác.</Empty>
                ) : (
                    <Empty title="Chưa có thao tác nào">Các lần đổi lương, chốt lương và đổi quyền từ nay sẽ hiện ở đây.</Empty>
                )}
            </Loaded>
        </Page>
    );
}

function Pager({ page, total, count, onChange }) {
    const start = page * AUDIT_PAGE_SIZE;
    return (
        <nav className="pager" aria-label="Chuyển trang">
            <span role="status">{formatNumber(start + 1)}–{formatNumber(start + count)} trong {formatNumber(total)} thao tác</span>
            {total > AUDIT_PAGE_SIZE && (
                <>
                    <button type="button" className="button" disabled={page === 0} onClick={() => onChange(page - 1)}><ChevronLeft aria-hidden />Mới hơn</button>
                    <button type="button" className="button" disabled={start + count >= total} onClick={() => onChange(page + 1)}>Cũ hơn<ChevronRight aria-hidden /></button>
                </>
            )}
        </nav>
    );
}
