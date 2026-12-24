import { Check, CircleAlert } from "lucide-react";
import { createContext, useCallback, useContext, useState } from "react";

const ToastContext = createContext(() => {});

/** const toast = useToast(); toast("Đã lưu"); toast("Lỗi...", "error") */
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }) {
    const [items, setItems] = useState([]);
    const show = useCallback((message, type = "success") => {
        const id = crypto.randomUUID?.() ?? String(Math.random());
        setItems((list) => [...list, { id, message, type }]);
        setTimeout(() => setItems((list) => list.filter((t) => t.id !== id)), type === "error" ? 7000 : 4000);
    }, []);

    return (
        <ToastContext value={show}>
            {children}
            <div className="toasts" role="status" aria-live="polite">
                {items.map(({ id, message, type }) => (
                    <p key={id} className={`toast toast-${type}`}>
                        {type === "error" ? <CircleAlert aria-hidden /> : <Check aria-hidden />}
                        {message}
                    </p>
                ))}
            </div>
        </ToastContext>
    );
}
