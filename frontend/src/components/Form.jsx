import { X } from "lucide-react";
import { useEffect, useRef } from "react";
import { useSubmit } from "../lib/useSubmit.js";

export const Field = ({ label, hint, children }) => (
    <label className="field">
        <span>{label}</span>
        {children}
        {hint && <small>{hint}</small>}
    </label>
);

/** Form ở cột bên phải, để vẫn nhìn thấy bảng khi nhập. onSubmit ném lỗi thì form giữ nguyên và báo lỗi. */
export function Panel({ title, submitLabel, onSubmit, onClose, extra, children }) {
    const form = useSubmit(onSubmit);
    const ref = useRef(null);

    useEffect(() => {
        const opener = document.activeElement;
        ref.current.querySelector("input, select")?.focus();
        return () => opener?.isConnected && opener.focus();
    }, []);

    return (
        <aside className="panel" ref={ref} aria-label={title} onKeyDown={(e) => e.key === "Escape" && onClose()}>
            <form onSubmit={form.onSubmit}>
                <header>
                    <h2>{title}</h2>
                    <button type="button" className="icon-button" aria-label="Đóng" onClick={onClose}><X aria-hidden /></button>
                </header>
                <div className="panel-body">
                    {children}
                    {form.error && <p className="form-error" role="alert">{form.error}</p>}
                </div>
                <footer>
                    <button className="button button-primary" disabled={form.pending}>{form.pending ? "Đang lưu…" : submitLabel}</button>
                    <button type="button" className="button" onClick={onClose}>Hủy</button>
                </footer>
            </form>
            {extra && <div className="panel-extra">{extra}</div>}
        </aside>
    );
}

/** Hộp thoại chặn: chỉ dùng cho xác nhận và đổi mật khẩu */
export function Dialog({ title, submitLabel, danger = false, onSubmit, onClose, children }) {
    const ref = useRef(null);
    const form = useSubmit(async (data) => {
        await onSubmit(data);
        onClose();
    });
    useEffect(() => {
        ref.current.showModal();
        // Mặc định trình duyệt chọn nút đầu tiên, có thể là nút xóa
        ref.current.querySelector("input, select")?.focus();
    }, []);

    return (
        <dialog ref={ref} aria-label={title} onClose={onClose}>
            <form onSubmit={form.onSubmit}>
                <h2>{title}</h2>
                {children}
                {form.error && <p className="form-error" role="alert">{form.error}</p>}
                <footer>
                    <button className={`button ${danger ? "button-danger" : "button-primary"}`} disabled={form.pending}>{submitLabel}</button>
                    <button type="button" className="button" onClick={onClose}>Hủy</button>
                </footer>
            </form>
        </dialog>
    );
}
