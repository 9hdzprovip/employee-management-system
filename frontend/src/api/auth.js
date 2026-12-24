// src/api/auth.js
import { request } from "./http.js";

// Trả về null nếu chưa đăng nhập
export async function getCurrentUser() {
    try {
        return await request("/auth/me");
    } catch (e) {
        if (e.status === 401) return null;
        throw e;
    }
}

export const login = (username, password) =>
    request("/auth/login", {
        method: "POST",
        body: new URLSearchParams({ username, password }),
        fallback: "Không thể đăng nhập",
    });

export const logout = () => request("/auth/logout", { method: "POST" });

export const changePassword = (currentPassword, newPassword) =>
    request("/auth/password", {
        method: "PUT",
        json: { currentPassword, newPassword },
        fallback: "Không thể đổi mật khẩu",
    });
