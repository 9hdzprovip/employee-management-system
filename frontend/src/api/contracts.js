import { request } from "./http.js";

export const getContracts = () => request("/contracts", { fallback: "Không thể tải danh sách hợp đồng" });

/** Sắp hết hạn trong 30 ngày tới, và đã quá hạn mà chưa ký mới */
export const getExpiringContracts = () => request("/contracts/expiring", { fallback: "Không thể tải hợp đồng sắp hết hạn" });

/** Đã chấm dứt mà người đó vẫn làm việc và chưa ký mới */
export const getTerminatedContracts = () =>
    request("/contracts/terminated-without-successor", { fallback: "Không thể tải hợp đồng đã chấm dứt" });

export const createContract = (dto) =>
    request("/contracts", { method: "POST", json: dto, fallback: "Không thể thêm hợp đồng" });

export const updateContract = (id, dto) =>
    request(`/contracts/${id}`, { method: "PUT", json: dto, fallback: "Không thể cập nhật hợp đồng" });

export const deleteContract = (id) =>
    request(`/contracts/${id}`, { method: "DELETE", fallback: "Không thể xóa hợp đồng" });
