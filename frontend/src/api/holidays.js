import { request } from "./http.js";

export const getHolidays = (year) => request(`/holidays?year=${year}`, { fallback: "Không thể tải danh sách ngày lễ" });

export const createHoliday = (dto) =>
    request("/holidays", { method: "POST", json: dto, fallback: "Không thể thêm ngày lễ" });

export const updateHoliday = (id, dto) =>
    request(`/holidays/${id}`, { method: "PUT", json: dto, fallback: "Không thể cập nhật ngày lễ" });

export const deleteHoliday = (id) =>
    request(`/holidays/${id}`, { method: "DELETE", fallback: "Không thể xóa ngày lễ" });

// Chép 1/1, 30/4, 1/5, 2/9 và 24/11 (từ năm 2026) từ năm trước sang năm year; trả về các ngày vừa thêm
export const copyFixedHolidays = (year) =>
    request(`/holidays/copy-fixed?year=${year}`, { method: "POST", fallback: "Không thể chép ngày lễ" });
