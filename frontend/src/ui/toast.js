// src/ui/toast.js
import { element, html } from "../utils/html.js";
import { icon } from "./icons.js";

let container;

export function toast(message, type = "success") {
    if (!container) {
        container = element(html`<div class="toasts" role="status" aria-live="polite"></div>`);
        document.body.append(container);
    }
    const item = element(html`
        <div class="toast toast-${type}">${icon(type === "success" ? "check" : "alert")}<span>${message}</span></div>
    `);
    container.append(item);
    setTimeout(() => item.remove(), type === "success" ? 3500 : 6000);
}

export const toastError = (error) => toast(error.message, "error");
