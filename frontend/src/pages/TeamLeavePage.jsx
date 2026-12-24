import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { decideTeamLeave, getTeamLeave } from "../api/leave.js";
import { LeavePanel, LeaveTable } from "../components/LeaveRequests.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { OtherYears } from "../components/OtherYears.jsx";
import { useToast } from "../components/Toast.jsx";
import { YearPicker, yearOf } from "../components/YearPicker.jsx";
import { today } from "../lib/format.js";
import { WAITING } from "../lib/waiting.js";

/** Trưởng phòng duyệt đơn của người trong phòng. Đơn của chính trưởng phòng do nhân sự duyệt. */
export function TeamLeavePage() {
    const [year, setYear] = useState(() => yearOf(today()));
    const [open, setOpen] = useState(null);
    const query = useQuery({ queryKey: ["team", "leave", year], queryFn: () => getTeamLeave(year), staleTime: 0 });
    const queryClient = useQueryClient();
    const toast = useToast();
    const viewing = query.data?.find((r) => r.id === open);

    // Vừa thôi làm trưởng phòng: bỏ cả dữ liệu đã tải trước đó
    if (query.error?.status === 403) {
        return <Page title="Duyệt nghỉ phép"><Empty title="Bạn không quản lý phòng ban nào">Trưởng phòng do bộ phận nhân sự chọn ở trang Phòng ban.</Empty></Page>;
    }

    async function decide(decision) {
        await decideTeamLeave(open, decision);
        for (const key of ["team", "leave", "attendance"]) queryClient.invalidateQueries({ queryKey: [key] });
        toast(`${decision.approve ? "Đã duyệt" : "Đã từ chối"} đơn của ${viewing.employeeName}`);
        setOpen(null);
    }

    return (
        <Page
            title="Duyệt nghỉ phép"
            picker={<YearPicker year={year} onChange={(next) => { setOpen(null); setYear(next); }} />}
            panel={viewing && <LeavePanel key={open} request={viewing} onDecide={decide} onClose={() => setOpen(null)} />}
        >
            <OtherYears waiting={WAITING.teamLeave} year={year} onChange={(next) => { setOpen(null); setYear(next); }} />
            <Loaded queries={[query]}>
                {(requests) => <LeaveTable requests={requests} year={year} selected={open} onOpen={setOpen} />}
            </Loaded>
        </Page>
    );
}
