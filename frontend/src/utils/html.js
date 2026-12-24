// src/utils/html.js

const ENTITIES = { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" };

// Dùng cho mọi dữ liệu do người dùng nhập trước khi đưa vào innerHTML
export function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, (c) => ENTITIES[c]);
}
