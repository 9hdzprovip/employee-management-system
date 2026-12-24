import { request } from "./http.js";

const LOAD_FAILED = "Không thể tải đơn tăng ca";
const DECIDE_FAILED = "Không thể xử lý đơn tăng ca";

export const getMyOvertime = (year) => request(`/me/overtime?year=${year}`, { fallback: LOAD_FAILED });
export const submitOvertime = (dto) => request("/me/overtime", { method: "POST", json: dto, fallback: "Không thể gửi đơn tăng ca" });
export const withdrawOvertime = (id) => request(`/me/overtime/${id}/cancel`, { method: "POST", fallback: "Không thể rút đơn tăng ca" });

// Trưởng phòng. dto: { approve, note }
export const getTeamOvertime = (year) => request(`/team/overtime?year=${year}`, { fallback: LOAD_FAILED });
export const decideTeamOvertime = (id, dto) => request(`/team/overtime/${id}/decision`, { method: "POST", json: dto, fallback: DECIDE_FAILED });

// Nhân sự
export const getOvertime = (year) => request(`/overtime?year=${year}`, { fallback: LOAD_FAILED });
export const decideOvertime = (id, dto) => request(`/overtime/${id}/decision`, { method: "POST", json: dto, fallback: DECIDE_FAILED });
export const cancelOvertime = (id, note) => request(`/overtime/${id}/cancel`, { method: "POST", json: { note }, fallback: "Không thể hủy đơn tăng ca" });
