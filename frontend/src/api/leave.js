import { request } from "./http.js";

const LOAD_FAILED = "Không thể tải đơn nghỉ phép";
const DECIDE_FAILED = "Không thể xử lý đơn nghỉ phép";

// Của chính mình: { balance, requests }
export const getMyLeave = (year) => request(`/me/leave?year=${year}`, { fallback: LOAD_FAILED });
export const submitLeave = (dto) => request("/me/leave", { method: "POST", json: dto, fallback: "Không thể gửi đơn nghỉ phép" });
export const withdrawLeave = (id) => request(`/me/leave/${id}/cancel`, { method: "POST", fallback: "Không thể rút đơn nghỉ phép" });

// Trưởng phòng. dto: { approve, note }
export const getTeamLeave = (year) => request(`/team/leave?year=${year}`, { fallback: LOAD_FAILED });
export const decideTeamLeave = (id, dto) => request(`/team/leave/${id}/decision`, { method: "POST", json: dto, fallback: DECIDE_FAILED });

// Nhân sự
export const getLeave = (year) => request(`/leave?year=${year}`, { fallback: LOAD_FAILED });
export const decideLeave = (id, dto) => request(`/leave/${id}/decision`, { method: "POST", json: dto, fallback: DECIDE_FAILED });
export const cancelLeave = (id, note) => request(`/leave/${id}/cancel`, { method: "POST", json: { note }, fallback: "Không thể hủy đơn nghỉ phép" });
export const getLeaveBalances = (year) => request(`/leave/balances?year=${year}`, { fallback: "Không thể tải số phép" });
// days rỗng: quay về số tự tính
export const setLeaveAllowance = (dto) => request("/leave/allowances", { method: "PUT", json: dto, fallback: "Không thể lưu số phép" });
