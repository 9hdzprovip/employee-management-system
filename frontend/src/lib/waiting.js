import { getLeave, getTeamLeave } from "../api/leave.js";
import { getOvertime, getTeamOvertime } from "../api/overtime.js";
import { getWaitingProfileRequests } from "../api/profileRequests.js";
import { today } from "./format.js";

/** Năm của một đơn nghỉ phép hoặc tăng ca */
export const requestYear = (r) => Number((r.fromDate ?? r.workDate).slice(0, 4));

/**
 * Đơn chờ duyệt của năm trước, năm nay và năm sau. API trả đơn theo năm, mà quanh Tết Dương lịch thì đơn của
 * tháng 12 và tháng 1 cùng chờ duyệt.
 */
async function pendingAround(getRequests) {
    const year = Number(today().slice(0, 4));
    const lists = await Promise.all([year - 1, year, year + 1].map(getRequests));
    return lists.flat().filter((r) => r.status === "PENDING");
}

/** Truy vấn các việc đang chờ duyệt. Khóa bắt đầu giống khóa của trang tương ứng, nên duyệt xong là số tự đổi. */
export const WAITING = {
    leave: { queryKey: ["leave", "waiting"], queryFn: () => pendingAround(getLeave) },
    overtime: { queryKey: ["overtime", "waiting"], queryFn: () => pendingAround(getOvertime) },
    profile: { queryKey: ["profile-requests", "waiting"], queryFn: getWaitingProfileRequests },
    teamLeave: { queryKey: ["team", "leave", "waiting"], queryFn: () => pendingAround(getTeamLeave) },
    teamOvertime: { queryKey: ["team", "overtime", "waiting"], queryFn: () => pendingAround(getTeamOvertime) },
};
