import "@fontsource/be-vietnam-pro/400.css";
import "@fontsource/be-vietnam-pro/500.css";
import "@fontsource/be-vietnam-pro/600.css";
import "@fontsource/be-vietnam-pro/800.css";
import { keepPreviousData, QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { HashRouter } from "react-router";
import { App } from "./App.jsx";
import { ToastProvider } from "./components/Toast.jsx";
import "./style.css";

const queryClient = new QueryClient({
    defaultOptions: {
        queries: {
            staleTime: 30_000,
            placeholderData: keepPreviousData,
            // Lỗi 4xx có thử lại cũng vậy
            retry: (count, error) => count < 2 && !(error.status >= 400 && error.status < 500),
        },
    },
});

// Phiên bản cũ lưu dữ liệu lương và chấm công trong localStorage; xóa để người dùng sau không đọc được
Object.keys(localStorage)
    .filter((key) => /^(att|salary|stats)_/.test(key))
    .forEach((key) => localStorage.removeItem(key));

// Dùng địa chỉ dạng #/luong vì các đường dẫn như /salary thuộc về API
createRoot(document.getElementById("root")).render(
    <StrictMode>
        <QueryClientProvider client={queryClient}>
            <HashRouter>
                <ToastProvider>
                    <App />
                </ToastProvider>
            </HashRouter>
        </QueryClientProvider>
    </StrictMode>,
);
