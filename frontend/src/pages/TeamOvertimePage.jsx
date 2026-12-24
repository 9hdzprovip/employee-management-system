import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { decideTeamOvertime, getTeamOvertime } from "../api/overtime.js";
import { OvertimePanel, OvertimeTable } from "../components/OvertimeRequests.jsx";
import { Empty, Loaded, Page } from "../components/Page.jsx";
import { OtherYears } from "../components/OtherYears.jsx";
import { useToast } from "../components/Toast.jsx";
import { YearPicker, yearOf } from "../components/YearPicker.jsx";
import { today } from "../lib/format.js";
import { WAITING } from "../lib/waiting.js";

/** Trưởng phòng duyệt đơn của người trong phòng. Đơn của chính trưởng phòng do nhân sự duyệt. */
export function TeamOvertimePage() {
    const [year, setYear] = useState(() => yearOf(today()));
    const [open, setOpen] = useState(null);
    const query = useQuery({ queryKey: ["team", "overtime", year], queryFn: () => getTeamOvertime(year), staleTime: 0 });
    const queryClient = useQueryClient();
    const toast = useToast();
    const viewing = query.data?.find((r) => r.id === open);

    // Vừa thôi làm trưởng phòng: bỏ cả dữ liệu đã tải trước đó
    if (query.error?.status === 403) {
        return <Page title="Duyệt tăng ca"><Empty title="Bạn không quản lý phòng ban nào">Trưởng phòng do bộ phận nhân sự chọn ở trang Phòng ban.</Empty></Page>;
    }

    async function decide(decision) {
        await decideTeamOvertime(open, decision);
        for (const key of ["team", "overtime", "attendance"]) queryClient.invalidateQueries({ queryKey: [key] });
        toast(`${decision.approve ? "Đã duyệt" : "Đã từ chối"} đơn của ${viewing.employeeName}`);
        setOpen(null);
    }

    return (
        <Page
            title="Duyệt tăng ca"
            picker={<YearPicker year={year} onChange={(next) => { setOpen(null); setYear(next); }} />}
            panel={viewing && <OvertimePanel key={open} request={viewing} onDecide={decide} onClose={() => setOpen(null)} />}
        >
            <OtherYears waiting={WAITING.teamOvertime} year={year} onChange={(next) => { setOpen(null); setYear(next); }} />
            <Loaded queries={[query]}>
                {(requests) => <OvertimeTable key={year} requests={requests} year={year} selected={open} onOpen={setOpen} />}
            </Loaded>
        </Page>
    );
}
