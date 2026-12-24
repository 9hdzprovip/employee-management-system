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
