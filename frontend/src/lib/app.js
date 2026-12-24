import { useEffect } from "react";

// Tên gửi thư ở Mailer.java cũng phải khớp với tên này
export const APP_NAME = "StaffRoll";
export const APP_TAGLINE = "Nhân sự, chấm công và tiền lương";

/** Tên trang trên thẻ của trình duyệt */
export const usePageTitle = (title) => useEffect(() => {
    document.title = `${title} – ${APP_NAME}`;
}, [title]);
