// src/utils/html.js

const ENTITIES = { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" };

class SafeHtml {
    constructor(value) {
        this.value = value;
    }
    toString() {
        return this.value;
    }
}

function render(value) {
    if (value instanceof SafeHtml) return value.value;
    if (Array.isArray(value)) return value.map(render).join("");
    if (value == null || value === false) return "";
    return String(value).replace(/[&<>"']/g, (c) => ENTITIES[c]);
}

// Dùng cho mọi đoạn HTML: html`<td>${name}</td>`.
// Giá trị chèn vào được escape tự động, trừ kết quả của một html`` khác.
export function html(strings, ...values) {
    return new SafeHtml(strings.reduce((out, s, i) => out + s + (i < values.length ? render(values[i]) : ""), ""));
}

// Chỉ dùng cho HTML viết sẵn trong code (ví dụ icon), không dùng cho dữ liệu
export function trusted(markup) {
    return new SafeHtml(markup);
}

// Tạo một phần tử DOM từ html``
export function element(markup) {
    const template = document.createElement("template");
    template.innerHTML = String(markup).trim();
    return template.content.firstElementChild;
}
