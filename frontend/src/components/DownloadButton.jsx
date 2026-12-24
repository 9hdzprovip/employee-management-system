import { Download } from "lucide-react";
import { useState } from "react";
import { useToast } from "./Toast.jsx";

/** Nút tải file. load: hàm tải; label: mô tả cho nút chỉ có biểu tượng; children: chữ trên nút thường. */
export function DownloadButton({ load, label, children }) {
    const [pending, setPending] = useState(false);
    const toast = useToast();

    async function onClick() {
        setPending(true);
        try {
            await load();
        } catch (e) {
            toast(e.message, "error");
        } finally {
            setPending(false);
        }
    }

    return (
        <button type="button" className={children ? "button" : "icon-button"} aria-label={label} title={label} disabled={pending} onClick={onClick}>
            <Download aria-hidden />{children}
        </button>
    );
}
