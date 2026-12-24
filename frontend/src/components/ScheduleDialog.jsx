import { useQuery, useQueryClient } from "@tanstack/react-query";
import { getSchedule, saveSchedule } from "../api/attendance.js";
import { WEEKDAYS } from "../lib/format.js";
import { Dialog, Field } from "./Form.jsx";
import { Loaded } from "./Page.jsx";
import { useToast } from "./Toast.jsx";

/** Giờ làm việc chung, dùng để tính đi muộn, về sớm và ngày vắng khi nhập từ máy */
export function ScheduleDialog({ onClose }) {
    const queryClient = useQueryClient();
    const toast = useToast();
    const query = useQuery({ queryKey: ["attendance-schedule"], queryFn: getSchedule });

    return (
        <Dialog
            title="Giờ làm việc"
            submitLabel="Lưu giờ làm việc"
            onClose={onClose}
            onSubmit={async (data) => {
                await saveSchedule({
                    startTime: data.startTime,
                    endTime: data.endTime,
                    lateTolerance: Number(data.lateTolerance),
                    // Backend lưu các thứ thành chuỗi, 1 là thứ hai
                    workingDays: WEEKDAYS.map((_, i) => i + 1).filter((i) => data[`day${i}`]).join(""),
                });
                await queryClient.invalidateQueries({ queryKey: ["attendance-schedule"] });
                toast("Đã lưu giờ làm việc");
            }}
        >
            <Loaded queries={[query]}>
                {(schedule) => (
                    <div className="schedule">
                        <div className="field-row">
                            <Field label="Bắt đầu"><input name="startTime" type="time" required defaultValue={schedule.startTime.slice(0, 5)} /></Field>
                            <Field label="Kết thúc"><input name="endTime" type="time" required defaultValue={schedule.endTime.slice(0, 5)} /></Field>
                        </div>
                        <Field label="Được muộn hoặc sớm (phút)"><input name="lateTolerance" type="number" min="0" max="120" required defaultValue={schedule.lateTolerance} /></Field>
                        <fieldset className="weekdays">
                            <legend>Ngày làm việc</legend>
                            {WEEKDAYS.map(([short, full], i) => (
                                <label key={short} className="check">
                                    <input type="checkbox" name={`day${i + 1}`} defaultChecked={schedule.workingDays.includes(i + 1)} />
                                    <abbr title={full}>{short}</abbr>
                                </label>
                            ))}
                        </fieldset>
                    </div>
                )}
            </Loaded>
            <p className="muted">Áp dụng cho lần nhập và sửa sau này. Ngày công đã lưu không đổi, nhưng đổi ngày làm việc trong tuần thì tháng chưa chốt sẽ tính lương theo lịch mới. Đi muộn, về sớm chỉ để theo dõi, không trừ lương.</p>
        </Dialog>
    );
}
