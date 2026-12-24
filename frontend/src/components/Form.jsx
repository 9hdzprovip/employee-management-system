import { Eye, FileUp, X } from "lucide-react";
import { useEffect, useId, useRef, useState } from "react";
import { useSubmit } from "../lib/useSubmit.js";

export const Field = ({ label, hint, children }) => (
    <label className="field">
        <span>{label}</span>
        {children}
        {hint && <small>{hint}</small>}
    </label>
);

/** Ô mật khẩu có nút con mắt để xem lại chữ vừa gõ. Nút nằm ngoài <label> để tên ô không bị đọc lẫn tên nút. */
export function PasswordField({ label, hint, ...input }) {
    const id = useId();
    const [shown, setShown] = useState(false);
    const action = shown ? "Ẩn mật khẩu" : "Hiện mật khẩu";
    return (
        <div className="field">
            <label htmlFor={id}>{label}</label>
            <div className="password">
                <input {...input} id={id} type={shown ? "text" : "password"} aria-describedby={hint && `${id}-hint`} autoCapitalize="none" spellCheck={false} required />
                <button
                    type="button"
                    className={shown ? "eye is-open" : "eye"}
                    aria-label={action}
                    title={action}
                    onMouseDown={(e) => e.preventDefault() /* giữ con trỏ trong ô đang gõ */}
                    onClick={() => setShown(!shown)}
                >
                    <Eye aria-hidden><path className="eye-slash" d="M3 3L21 21" /></Eye>
                </button>
            </div>
            {hint && <small id={`${id}-hint`}>{hint}</small>}
        </div>
    );
}

/** Ô chọn hoặc kéo thả một file, gửi trong form với tên "file" */
export function FileDrop({ hint, accept, onChange }) {
    const [name, setName] = useState("");
    const [over, setOver] = useState(false);
    return (
        <label className={over ? "dropzone is-over" : "dropzone"} onDragOver={() => setOver(true)} onDragLeave={() => setOver(false)} onDrop={() => setOver(false)}>
            <FileUp aria-hidden />
            <strong>{name || "Chọn hoặc kéo file vào đây"}</strong>
            <span>{hint}</span>
            <input type="file" name="file" accept={accept} required onChange={(e) => { setName(e.target.files[0]?.name ?? ""); onChange?.(); }} />
        </label>
    );
}

let lastOpener = null;

/**
 * Nút đã mở khung. Ghi lại lúc render, vì khi đổi thẳng sang khung khác thì khung cũ trả con trỏ về nút của nó trước khi effect chạy.
 * Khung mở từ trong một khung khác thì dùng lại nút của khung đầu tiên, vì nút bên trong đã mất khi đóng.
 */
const useOpener = () => useState(() => {
    const active = document.activeElement;
    if (active !== document.body && !active.closest(".panel")) lastOpener = active;
    return lastOpener;
})[0];

/** Form ở cột bên phải, để vẫn nhìn thấy bảng khi nhập. onSubmit ném lỗi thì form giữ nguyên và báo lỗi. */
export function Panel({ title, submitLabel, pendingLabel = "Đang lưu…", onSubmit, onClose, extra, children }) {
    const form = useSubmit(onSubmit);
    const ref = useRef(null);
    const opener = useOpener();

    useEffect(() => {
        ref.current.querySelector("input, select")?.focus();
        return () => opener?.isConnected && opener.focus();
    }, []);

    // Nút bị khóa lúc đang gửi thì mất con trỏ, phím Escape cũng không còn tác dụng
    useEffect(() => {
        if (!form.pending && document.activeElement === document.body) ref.current.querySelector("footer button").focus();
    }, [form.pending]);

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
                    <button className="button button-primary" disabled={form.pending}>{form.pending ? pendingLabel : submitLabel}</button>
                    <button type="button" className="button" onClick={onClose}>Hủy</button>
                </footer>
            </form>
            {extra && <div className="panel-extra">{extra}</div>}
        </aside>
    );
}

/** Cột bên phải chỉ để xem. Đóng thì trả con trỏ về nút đã mở. */
export function ViewPanel({ title, onClose, children }) {
    const ref = useRef(null);
    const opener = useOpener();

    useEffect(() => {
        ref.current.querySelector("button").focus();
        return () => opener?.isConnected && opener.focus();
    }, []);

    return (
        <aside className="panel" ref={ref} aria-label={title} onKeyDown={(e) => e.key === "Escape" && onClose()}>
            <header>
                <h2>{title}</h2>
                <button type="button" className="icon-button" aria-label="Đóng" onClick={onClose}><X aria-hidden /></button>
            </header>
            <div className="panel-body">{children}</div>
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
