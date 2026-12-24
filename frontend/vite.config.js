import { defineConfig } from "vite";

export default defineConfig({
    server: {
        proxy: {
            "/auth": "http://localhost:8080",
            "/me": "http://localhost:8080",
            "/accounts": "http://localhost:8080",
            "/employees": "http://localhost:8080",
            "/attendance": "http://localhost:8080",
            "/salary": "http://localhost:8080",
            "/stats": "http://localhost:8080",
        },
    },
});
