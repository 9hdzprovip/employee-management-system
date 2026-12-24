/**
 * Nhãn tình trạng: dấu tròn kèm chữ. Chỉ "warn" (cần xử lý) và "bad" (bất lợi) có nền màu,
 * để lướt một bảng dài là thấy ngay dòng cần xem.
 * tone: "good" đang ổn, "idle" đã xong hoặc chưa bắt đầu, "warn", "bad"
 */
export const Tag = ({ tone, children }) => <span className={`tag tag-${tone}`}>{children}</span>;

const REQUEST_TONES = { PENDING: "warn", APPROVED: "good", REJECTED: "bad", CANCELLED: "idle" };

/** Tình trạng của một đơn hoặc yêu cầu. labels: tên từng tình trạng */
export const RequestTag = ({ status, labels }) => <Tag tone={REQUEST_TONES[status]}>{labels[status]}</Tag>;
