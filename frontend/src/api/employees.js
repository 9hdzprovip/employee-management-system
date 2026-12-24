// src/api/employees.js
import { request } from "./http.js";

export const getEmployees = () => request("/employees", { fallback: "Không thể tải danh sách nhân viên" });

export const createEmployee = (dto) =>
    request("/employees", { method: "POST", json: dto, fallback: "Không thể tạo nhân viên" });

export const updateEmployee = (id, dto) =>
    request(`/employees/${id}`, { method: "PUT", json: dto, fallback: "Không thể cập nhật nhân viên" });

export const deleteEmployee = (id) =>
    request(`/employees/${id}`, { method: "DELETE", fallback: "Không thể xóa nhân viên" });
