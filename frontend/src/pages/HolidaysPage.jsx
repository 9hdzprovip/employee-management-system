import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ChevronLeft, ChevronRight, Copy, Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { copyFixedHolidays, createHoliday, deleteHoliday, getHolidays, updateHoliday } from "../api/holidays.js";
import { Dialog, Field, Panel } from "../components/Form.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { Table } from "../components/Table.jsx";
import { useToast } from "../components/Toast.jsx";
import { formatDate, today } from "../lib/format.js";

// Giới hạn giống HolidayService
const MIN_YEAR = 2000;
const MAX_YEAR = 2100;

const yearOf = (iso) => Number(iso.slice(0, 4));
// "2026-04-30" -> "30/4"
const shortDate = (iso) => `${Number(iso.slice(8))}/${Number(iso.slice(5, 7))}`;
const weekday = (iso) => new Date(`${iso}T00:00`).toLocaleDateString("vi-VN", { weekday: "long" });

function YearPicker({ year, onChange }) {
    const thisYear = yearOf(today());
    return (
        <div className="month-picker">
            <div className="month-bar">
                <button type="button" aria-label="Năm trước" title="Năm trước" disabled={year <= MIN_YEAR} onClick={() => onChange(year - 1)}><ChevronLeft aria-hidden /></button>
                <span className="year-current" aria-live="polite">Năm {year}</span>
                <button type="button" aria-label="Năm sau" title="Năm sau" disabled={year >= MAX_YEAR} onClick={() => onChange(year + 1)}><ChevronRight aria-hidden /></button>
            </div>
            {year !== thisYear && <button type="button" className="button button-text" onClick={() => onChange(thisYear)}>Về năm nay</button>}
        </div>
    );
}

function HolidayPanel({ holiday, onClose, onSaved, onDelete }) {
    async function save({ date, name }) {
        const dto = { date, name };
        if (holiday) await updateHoliday(holiday.id, dto);
        else await createHoliday(dto);
        onSaved(holiday ? "Đã lưu thay đổi" : `Đã thêm ${name}`, yearOf(date));
    }

    return (
        <Panel
            title={holiday ? holiday.name : "Thêm ngày lễ"}
            submitLabel={holiday ? "Lưu thay đổi" : "Thêm ngày lễ"}
            onSubmit={save}
            onClose={onClose}
            extra={holiday && <button type="button" className="button button-text-danger" onClick={() => onDelete(holiday)}><Trash2 aria-hidden />Xóa ngày lễ</button>}
        >
            <Field label="Ngày" hint="Nghỉ nhiều ngày liền thì thêm từng ngày. Tháng đã chốt lương thì không đổi được ngày lễ.">
                <input name="date" type="date" min={`${MIN_YEAR}-01-01`} max={`${MAX_YEAR}-12-31`} required defaultValue={holiday?.date} />
            </Field>
            <Field label="Tên ngày lễ"><input name="name" maxLength={100} required defaultValue={holiday?.name} /></Field>
        </Panel>
    );
}

export function HolidaysPage() {
    const [year, setYear] = useState(() => yearOf(today()));
    const query = useQuery({ queryKey: ["holidays", year], queryFn: () => getHolidays(year) });
    const queryClient = useQueryClient();
    const toast = useToast();
    // null: đóng; "new": thêm mới; số: mã ngày lễ đang sửa
    const [open, setOpen] = useState(null);
    const [deleting, setDeleting] = useState(null);
    const [copying, setCopying] = useState(false);
    const holidays = query.data ?? [];
    const editing = holidays.find((h) => h.id === open);

    function changeYear(next) {
        setYear(next);
        if (open !== "new") setOpen(null);
    }

    // Ngày vừa lưu có thể thuộc năm khác, chuyển sang năm đó để thấy kết quả
    function finish(message, savedYear = year) {
        queryClient.invalidateQueries({ queryKey: ["holidays"] });
        toast(message);
        setOpen(null);
        setYear(savedYear);
    }

    async function copy() {
        setCopying(true);
        try {
            const added = await copyFixedHolidays(year);
            queryClient.invalidateQueries({ queryKey: ["holidays"] });
            toast(`Đã chép ${added.map((h) => shortDate(h.date)).join(", ")} sang năm ${year}`);
        } catch (e) {
            toast(e.message, "error");
        } finally {
            setCopying(false);
        }
    }

    const columns = [
        { label: "Ngày", sort: (h) => h.date, cell: (h) => formatDate(h.date) },
        { label: "Thứ", cell: (h) => weekday(h.date) },
        { label: "Tên ngày lễ", sort: (h) => h.name, cell: (h) => <button type="button" className="row-link" onClick={() => setOpen(h.id)}>{h.name}</button> },
    ];

    return (
        <Page
            title="Ngày lễ"
            picker={<YearPicker year={year} onChange={changeYear} />}
            actions={
                <>
                    <button type="button" className="button" disabled={copying || year <= MIN_YEAR} onClick={copy}><Copy aria-hidden />Chép ngày cố định từ {year - 1}</button>
                    <button type="button" className="button button-primary" onClick={() => setOpen("new")}><Plus aria-hidden />Thêm ngày lễ</button>
                </>
            }
            panel={(open === "new" || editing) && (
                <HolidayPanel key={open} holiday={editing} onClose={() => setOpen(null)} onSaved={finish} onDelete={setDeleting} />
            )}
        >
            <Loaded queries={[query]}>
                {() => holidays.length ? (
                    <Table caption={`Ngày lễ năm ${year}`} columns={columns} rows={holidays} selected={open} />
                ) : (
                    <Empty title={`Chưa có ngày lễ năm ${year}`}>Chép các ngày cố định từ năm trước hoặc thêm từng ngày.</Empty>
                )}
            </Loaded>
            <p className="table-note">
                Nút chép chỉ lấy các ngày cố định theo dương lịch: 1/1, 30/4, 1/5, 27/7, 2/9 và 24/11. Tết Nguyên đán và Giỗ Tổ Hùng Vương tính theo âm lịch,
                ngày nghỉ thứ hai của Quốc khánh do Nhà nước công bố hằng năm, nên bạn cần tự nhập các ngày này.
            </p>
            <p className="table-note">
                24/11 là ngày nghỉ lễ từ năm 2026, 27/7 từ năm 2027. Năm trước đó chưa có để chép, nên bạn cần nhập tay 24/11/2026 và 27/7/2027.
            </p>
            <p className="table-note">Tháng đã nhập từ máy chấm công mà đổi ngày lễ thì cần nhập lại file để ngày công được tính lại.</p>
            {deleting && (
                <Dialog
                    title={`Xóa ${deleting.name}?`}
                    submitLabel="Xóa ngày lễ"
                    danger
                    onClose={() => setDeleting(null)}
                    onSubmit={async () => {
                        await deleteHoliday(deleting.id);
                        finish(`Đã xóa ${deleting.name}`);
                    }}
                >
                    <p>Ngày {formatDate(deleting.date)} sẽ không còn được tính là ngày lễ.</p>
                </Dialog>
            )}
        </Page>
    );
}
