import { request } from "./http.js";

export const getDepartments = () => request("/departments", { fallback: "Không thể tải danh sách phòng ban" });

export const createDepartment = (dto) =>
    request("/departments", { method: "POST", json: dto, fallback: "Không thể thêm phòng ban" });

export const updateDepartment = (id, dto) =>
    request(`/departments/${id}`, { method: "PUT", json: dto, fallback: "Không thể cập nhật phòng ban" });

export const deleteDepartment = (id) =>
    request(`/departments/${id}`, { method: "DELETE", fallback: "Không thể xóa phòng ban" });
