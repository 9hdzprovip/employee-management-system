import { CircleAlert } from "lucide-react";
import { usePageTitle } from "../lib/app.js";
import { MonthPicker } from "./MonthPicker.jsx";
import { OfficeWindow } from "./OfficeScene.jsx";

/** Khung trang. monthly: trang có dữ liệu theo tháng, hiện thanh chọn tháng cạnh tiêu đề. picker: bộ chọn khác ở cùng chỗ đó. */
export function Page({ title, monthly = false, picker, summary, actions, panel, children }) {
    usePageTitle(title);

    return (
        <div className={panel ? "page has-panel" : "page"}>
            <div className="page-main">
                <header className="page-head">
                    <div className="page-title">
                        <div className="page-heading">
                            <h1>{title}</h1>
                            {monthly && <MonthPicker />}
                            {picker}
                        </div>
                        {summary}
                    </div>
                    {actions && <div className="page-actions">{actions}</div>}
                </header>
                {children}
            </div>
            {panel}
        </div>
    );
}

/** Các con số chính của trang: [[nhãn, giá trị, "bad" hoặc "muted"], ...]. lead: số đầu tiên là số quan trọng nhất, viết lớn */
export const Figures = ({ items, lead = false }) => (
    <dl className={lead ? "figures figures-lead" : "figures"}>
        {items.map(([label, value, tone]) => (
            <div key={label}>
                <dt>{label}</dt>
                <dd className={tone}>{value}</dd>
            </div>
        ))}
    </dl>
);

/** Trang trống. picture: "cat" chưa có dữ liệu, "dark" mất kết nối, null khi chỉ là bộ lọc không khớp */
export const Empty = ({ title, children, action, picture = "cat" }) => (
    <div className="empty">
        {picture && <OfficeWindow lit={picture === "cat"} />}
        <h2>{title}</h2>
        <p>{children}</p>
        {action}
    </div>
);

/** Hiện khung chờ, lỗi, hoặc nội dung của một hay nhiều truy vấn React Query */
export function Loaded({ queries, children }) {
    const failed = queries.find((q) => q.error && !q.data);
    if (failed) {
        return (
            <div className="empty">
                <CircleAlert aria-hidden />
                <h2>Không tải được dữ liệu</h2>
                <p>{failed.error.message}</p>
                <button type="button" className="button" onClick={() => queries.forEach((q) => q.refetch())}>Thử lại</button>
            </div>
        );
    }
    if (queries.some((q) => !q.data)) {
        return (
            <div className="skeleton" role="status" aria-label="Đang tải">
                {Array.from({ length: 7 }, (_, i) => <span key={i} />)}
            </div>
        );
    }
    return <div className={queries.some((q) => q.isPlaceholderData) ? "is-stale" : undefined}>{children(...queries.map((q) => q.data))}</div>;
}
