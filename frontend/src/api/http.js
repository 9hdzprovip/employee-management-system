// src/api/http.js

// Lấy thông báo lỗi từ response: backend trả JSON { error }, các lỗi khác có thể là text
export async function readError(res, fallback) {
    const body = await res.text().catch(() => "");
    try {
        return JSON.parse(body).error || fallback;
    } catch {
        // Trang lỗi HTML của proxy không có ích cho người dùng
        return body && !body.trimStart().startsWith("<") ? body : fallback;
    }
}
