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

export const changeEmail = (currentPassword, email) =>
    request("/auth/email", { method: "PUT", json: { currentPassword, email }, fallback: "Không thể đổi email" });

/** Hệ thống có gửi được thư không */
export const isMailEnabled = async () => (await request("/auth/mail")).enabled;

// Luôn thành công, kể cả khi không có tài khoản này
export const requestPasswordReset = (username) =>
    request("/auth/forgot-password", { method: "POST", json: { username }, fallback: "Không gửi được yêu cầu" });

export const resetPassword = (token, newPassword) =>
    request("/auth/reset-password", { method: "POST", json: { token, newPassword }, fallback: "Không thể đặt lại mật khẩu" });
