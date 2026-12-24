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

export const reinstateEmployee = (id) =>
    request(`/employees/${id}/reinstate`, { method: "POST", fallback: "Không thể nhận lại nhân viên" });
