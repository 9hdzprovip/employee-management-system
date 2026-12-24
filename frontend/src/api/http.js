// src/api/http.js

export class ApiError extends Error {
    constructor(message, status) {
        super(message);
        this.status = status;
    }
}

function csrfToken() {
    const match = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/);
    return match ? decodeURIComponent(match[1]) : "";
}

// Lấy thông báo lỗi: backend trả JSON { error }, trang lỗi của proxy thì dùng câu mặc định
async function readError(res, fallback) {
    try {
        return (await res.json()).error || fallback;
    } catch {
        return fallback;
    }
}

/**
 * Gọi API. Trả về JSON, chuỗi, hoặc null khi response rỗng.
 * Khi phiên đăng nhập hết hạn, phát sự kiện "session-expired" để main.js đưa về trang đăng nhập.
 */
export async function request(url, { method = "GET", json, body, fallback = "Có lỗi xảy ra, vui lòng thử lại" } = {}) {
    const headers = {};
    if (json !== undefined) {
        headers["Content-Type"] = "application/json";
        body = JSON.stringify(json);
    }

    let res;
    try {
        if (method !== "GET") {
            // Đăng xuất làm mất cookie CSRF; một request GET bất kỳ sẽ được cấp lại
            if (!csrfToken()) await fetch("/auth/me");
            headers["X-XSRF-TOKEN"] = csrfToken();
        }
        res = await fetch(url, { method, headers, body });
    } catch {
        throw new ApiError("Không kết nối được máy chủ", 0);
    }
    if (!res.ok) {
        const error = new ApiError(await readError(res, fallback), res.status);
        if (res.status === 401 && !url.startsWith("/auth/")) window.dispatchEvent(new Event("session-expired"));
        throw error;
    }
    if (res.status === 204) return null;
    return res.headers.get("Content-Type")?.includes("json") ? res.json() : res.text();
}
