import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

const backend = "http://localhost:8080";
// Giữ danh sách này khớp với nginx.conf
const apiPaths = ["/auth", "/me", "/team", "/accounts", "/employees", "/departments", "/holidays", "/contracts", "/attendance", "/leave", "/overtime", "/profile-requests", "/salary", "/stats", "/payroll-settings", "/audit-logs"];

export default defineConfig({
    plugins: [react()],
    server: { proxy: Object.fromEntries(apiPaths.map((path) => [path, backend])) },
});
