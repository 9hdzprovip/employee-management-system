import { defineConfig } from "vite";

export default defineConfig({
    server: {
        proxy: {
            "/employees": "http://localhost:8080",
            "/attendance": "http://localhost:8080",
            "/salary": "http://localhost:8080",
            "/stats": "http://localhost:8080",
        },
    },
});
