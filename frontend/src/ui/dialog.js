// src/ui/dialog.js
import { element, html } from "../utils/html.js";
import { icon } from "./icons.js";

/**
 * Hộp thoại có form. onSubmit nhận dữ liệu form dạng object; ném lỗi thì hộp thoại
 * vẫn mở và hiện thông báo. Trả về phần tử <dialog> để gắn thêm sự kiện.
 */
export function openForm({ title, body, submitLabel, danger = false, onSubmit }) {
    const dialog = element(html`
        <dialog class="dialog" aria-label="${title}">
            <form>
                <header class="dialog-header">
                    <h2>${title}</h2>
                    <button type="button" class="icon-btn" data-close aria-label="Đóng">${icon("close")}</button>
                </header>
                <div class="dialog-body">
                    ${body}
                    <p class="form-error" role="alert" hidden></p>
                </div>
                <footer class="dialog-footer">
                    <button type="button" class="btn" data-close>Hủy</button>
                    <button type="submit" class="btn ${danger ? "btn-danger" : "btn-primary"}">${submitLabel}</button>
                </footer>
            </form>
        </dialog>
    `);
    const form = dialog.querySelector("form");
    const error = dialog.querySelector(".form-error");
    const submit = dialog.querySelector("[type=submit]");

    dialog.querySelectorAll("[data-close]").forEach((b) => b.addEventListener("click", () => dialog.close()));
    dialog.addEventListener("close", () => dialog.remove());
    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        error.hidden = true;
        submit.disabled = true;
        try {
            await onSubmit(Object.fromEntries(new FormData(form)));
            dialog.close();
        } catch (err) {
            error.textContent = err.message;
            error.hidden = false;
        } finally {
            submit.disabled = false;
        }
    });

    document.body.append(dialog);
    dialog.showModal();
    return dialog;
}

export function confirmAction({ title, message, submitLabel, danger = true, onConfirm }) {
    return openForm({ title, submitLabel, danger, body: html`<p>${message}</p>`, onSubmit: onConfirm });
}
