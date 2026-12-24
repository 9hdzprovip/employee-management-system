export const ROLE_LABELS = { ADMIN: "Quản trị viên", HR: "Nhân sự", EMPLOYEE: "Nhân viên" };

export function formatNumber(value, digits = 2) {
    return Number(value ?? 0).toLocaleString("vi-VN", { maximumFractionDigits: digits });
}

export const formatMoney = (value) => `${formatNumber(value, 0)} ₫`;

// Rút gọn cho nhãn biểu đồ: 213.592.000 -> "213,6 tr"
export function formatMoneyShort(value) {
    const n = Number(value ?? 0);
    if (Math.abs(n) >= 1e9) return `${formatNumber(n / 1e9)} tỷ`;
    if (Math.abs(n) >= 1e6) return `${formatNumber(n / 1e6, 1)} tr`;
    return formatNumber(n, 0);
}

// "2024-03-01" -> "01/03/2024"
export const formatDate = (iso) => (iso ? iso.split("-").reverse().join("/") : "—");

// Tên các thứ, bắt đầu từ thứ hai như tờ lịch
export const WEEKDAYS = [["T2", "Thứ hai"], ["T3", "Thứ ba"], ["T4", "Thứ tư"], ["T5", "Thứ năm"], ["T6", "Thứ sáu"], ["T7", "Thứ bảy"], ["CN", "Chủ nhật"]];

// "2026-11-02" -> "T2 02/11"
export function formatDay(iso) {
    const [year, month, day] = iso.split("-").map(Number);
    return `${WEEKDAYS[(new Date(year, month - 1, day).getDay() + 6) % 7][0]} ${iso.slice(8)}/${iso.slice(5, 7)}`;
}

// "07:58:00" -> "07:58"
export const formatTime = (time) => time?.slice(0, 5) ?? "—";

// "2026-12-24T03:30:00Z" -> "10:30 24/12/2026" theo giờ của máy
export const formatDateTime = (iso) =>
    new Date(iso).toLocaleString("vi-VN", { hour: "2-digit", minute: "2-digit", day: "2-digit", month: "2-digit", year: "numeric" });

// "2026-12" -> "tháng 12/2026"
export const monthName = (month) => `tháng ${Number(month.slice(5))}/${month.slice(0, 4)}`;

export const employeeCode = (id) => `NV${String(id).padStart(3, "0")}`;

// Bỏ dấu để tìm "nguyen" ra "Nguyễn"
export function searchable(text) {
    return String(text ?? "").normalize("NFD").replace(/\p{M}/gu, "").replace(/đ/gi, "d").toLowerCase();
}

// Xếp tên người Việt theo tên gọi (từ cuối), rồi mới tới họ và đệm
export function nameSortKey(name) {
    const words = String(name ?? "").trim().split(/\s+/);
    return [words.at(-1), ...words.slice(0, -1)].join(" ");
}

const pad = (n) => String(n).padStart(2, "0");
export const toMonth = (year, month) => `${year}-${pad(month)}`;

export function shiftMonth(month, delta) {
    const date = new Date(Number(month.slice(0, 4)), Number(month.slice(5)) - 1 + delta, 1);
    return toMonth(date.getFullYear(), date.getMonth() + 1);
}

export function today() {
    const now = new Date();
    return `${toMonth(now.getFullYear(), now.getMonth() + 1)}-${pad(now.getDate())}`;
}

export const sum = (rows, key) => rows.reduce((total, row) => total + (row[key] ?? 0), 0);

export const STATUS_LABELS = { ACTIVE: "Chính thức", PROBATION: "Thử việc", RESIGNED: "Đã nghỉ" };
export const isWorking = (employee) => employee.status !== "RESIGNED";

// Có làm việc ít nhất một ngày trong tháng
export const isEmployedIn = (employee, month) =>
    employee.hireDate.slice(0, 7) <= month && (!employee.lastWorkDate || employee.lastWorkDate.slice(0, 7) >= month);

// Lý do một ngày công cần kiểm tra. confirm: tên nút giữ nguyên ngày công như máy đã tính
export const ISSUES = {
    MISSING_PUNCH: { label: "Chỉ chấm một lần", confirm: "Vẫn tính đi làm" },
    NO_PUNCH: { label: "Không chấm công", confirm: "Đúng là vắng" },
    REST_DAY: { label: "Đi làm ngày nghỉ", confirm: "Tính ngày công" },
    OVERTIME: { label: "Về muộn", confirm: "Không tăng ca" },
    LEAVE_CONFLICT: { label: "Đi làm dù có đơn nghỉ", confirm: "Tính đi làm" },
    LEAVE_NO_REQUEST: { label: "Nghỉ phép không có đơn", confirm: "Vẫn tính có phép" },
    OVERTIME_NO_REQUEST: { label: "Tăng ca không có đơn", confirm: "Tính đủ giờ" },
};

// Tình trạng đơn nghỉ phép và đơn tăng ca
export const LEAVE_LABELS = { PENDING: "Chờ duyệt", APPROVED: "Đã duyệt", REJECTED: "Từ chối", CANCELLED: "Đã hủy" };

export const REQUEST_LABELS = { PENDING: "Chờ duyệt", APPROVED: "Đã duyệt", REJECTED: "Từ chối", CANCELLED: "Đã rút" };

// Khớp với ProfileField ở backend
export const PROFILE_FIELD_LABELS = {
    NAME: "Họ tên",
    BIRTH_DATE: "Ngày sinh",
    PHONE: "Điện thoại",
    EMAIL: "Email",
    CITIZEN_ID: "Số CCCD",
    CITIZEN_ID_ISSUE_DATE: "Ngày cấp CCCD",
    CITIZEN_ID_ISSUE_PLACE: "Nơi cấp CCCD",
    TAX_CODE: "Mã số thuế",
    BANK_NAME: "Ngân hàng",
    BANK_ACCOUNT_NUMBER: "Số tài khoản",
    BANK_ACCOUNT_HOLDER: "Chủ tài khoản",
};
export const profileValue = (field, value) => (value && field.endsWith("_DATE") ? formatDate(value) : value);

export const RELATIONSHIP_LABELS = { CHILD: "Con", SPOUSE: "Vợ hoặc chồng", PARENT: "Cha hoặc mẹ", OTHER: "Người thân khác" };

export const PAY_ITEM_LABELS = { ALLOWANCE: "Phụ cấp", BONUS: "Thưởng", DEDUCTION: "Khấu trừ" };

export const CONTRACT_LABELS = { PROBATION: "Thử việc", FIXED_TERM: "Xác định thời hạn", INDEFINITE: "Không xác định thời hạn" };

// Số ngày từ hôm nay đến một ngày "yyyy-MM-dd", âm nếu đã qua
export const daysUntil = (iso) => (Date.parse(iso) - Date.parse(today())) / 86_400_000;
