import { request } from "./http.js";

export const getEmployees = () => request("/employees", { fallback: "Không thể tải danh sách nhân viên" });

export const createEmployee = (dto) =>
    request("/employees", { method: "POST", json: dto, fallback: "Không thể tạo nhân viên" });

export const updateEmployee = (id, dto) =>
    request(`/employees/${id}`, { method: "PUT", json: dto, fallback: "Không thể cập nhật nhân viên" });

export const deleteEmployee = (id) =>
    request(`/employees/${id}`, { method: "DELETE", fallback: "Không thể xóa nhân viên" });

export const resignEmployee = (id, lastWorkDate) =>
    request(`/employees/${id}/resign`, { method: "POST", json: { lastWorkDate }, fallback: "Không thể cho nghỉ việc" });

export const reinstateEmployee = (id, status) =>
    request(`/employees/${id}/reinstate`, { method: "POST", json: { status }, fallback: "Không thể nhận lại nhân viên" });

export const getBaseSalaries = (id) =>
    request(`/employees/${id}/base-salaries`, { fallback: "Không thể tải lịch sử lương cơ bản" });

export const saveBaseSalary = (id, effectiveMonth, amount) =>
    request(`/employees/${id}/base-salaries`, { method: "PUT", json: { effectiveMonth, amount }, fallback: "Không thể lưu lương cơ bản" });

export const deleteBaseSalary = (id, effectiveMonth) =>
    request(`/employees/${id}/base-salaries/${effectiveMonth}`, { method: "DELETE", fallback: "Không thể xóa mức lương" });

export const getEmployeeProfile = (id) =>
    request(`/employees/${id}/profile`, { fallback: "Không thể tải hồ sơ" });

/** Thay toàn bộ hồ sơ: trường bỏ trống hoặc không gửi sẽ bị xóa trắng */
export const replaceEmployeeProfile = (id, profile) =>
    request(`/employees/${id}/profile`, { method: "PUT", json: profile, fallback: "Không thể lưu hồ sơ" });

export const getDependents = (id) =>
    request(`/employees/${id}/dependents`, { fallback: "Không thể tải người phụ thuộc" });

export const createDependent = (id, dependent) =>
    request(`/employees/${id}/dependents`, { method: "POST", json: dependent, fallback: "Không thể thêm người phụ thuộc" });

export const updateDependent = (id, dependentId, dependent) =>
    request(`/employees/${id}/dependents/${dependentId}`, { method: "PUT", json: dependent, fallback: "Không thể sửa người phụ thuộc" });

export const deleteDependent = (id, dependentId) =>
    request(`/employees/${id}/dependents/${dependentId}`, { method: "DELETE", fallback: "Không thể xóa người phụ thuộc" });
