import { request } from "./http.js";

const LOAD_FAILED = "Không thể tải yêu cầu sửa thông tin";

// Của chính mình. dto: { name, birthDate, phone, profile, note }, chỉ gồm những gì cần sửa
export const getMyProfileRequests = () => request("/me/profile-requests", { fallback: LOAD_FAILED });
export const submitProfileRequest = (dto) => request("/me/profile-requests", { method: "POST", json: dto, fallback: "Không thể gửi yêu cầu" });
export const withdrawProfileRequest = (id) => request(`/me/profile-requests/${id}/cancel`, { method: "POST", fallback: "Không thể rút yêu cầu" });

// Nhân sự. dto: { approve, note }
export const getProfileRequests = () => request("/profile-requests", { fallback: LOAD_FAILED });
// Tên những người đang chờ, không có nội dung
export const getWaitingProfileRequests = () => request("/profile-requests/waiting", { fallback: LOAD_FAILED });
export const decideProfileRequest = (id, dto) => request(`/profile-requests/${id}/decision`, { method: "POST", json: dto, fallback: "Không thể xử lý yêu cầu" });
