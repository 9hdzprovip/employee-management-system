import { useState } from "react";

// Gửi form: khóa nút khi đang gửi và giữ lại thông báo lỗi để hiện ngay trong form
export function useSubmit(action) {
    const [error, setError] = useState("");
    const [pending, setPending] = useState(false);

    async function onSubmit(event) {
        event.preventDefault();
        setError("");
        setPending(true);
        try {
            await action(Object.fromEntries(new FormData(event.currentTarget)));
        } catch (e) {
            setError(e.message);
        } finally {
            setPending(false);
        }
    }
    return { onSubmit, error, pending };
}
