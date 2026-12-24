// src/api/accounts.js
import { request } from "./http.js";

export const getAccounts = () => request("/accounts", { fallback: "Không thể tải danh sách tài khoản" });

export const createAccount = (dto) =>
    request("/accounts", { method: "POST", json: dto, fallback: "Không thể tạo tài khoản" });

export const updateAccount = (id, dto) =>
    request(`/accounts/${id}`, { method: "PUT", json: dto, fallback: "Không thể cập nhật tài khoản" });

export const resetPassword = (id, newPassword) =>
    request(`/accounts/${id}/password`, { method: "PUT", json: { newPassword }, fallback: "Không thể đặt lại mật khẩu" });

export const deleteAccount = (id) =>
    request(`/accounts/${id}`, { method: "DELETE", fallback: "Không thể xóa tài khoản" });
