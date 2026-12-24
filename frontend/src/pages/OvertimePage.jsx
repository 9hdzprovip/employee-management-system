import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { cancelOvertime, decideOvertime, getOvertime } from "../api/overtime.js";
import { OvertimePanel, OvertimeTable } from "../components/OvertimeRequests.jsx";
import { Loaded, Page } from "../components/Page.jsx";
import { OtherYears } from "../components/OtherYears.jsx";
import { useToast } from "../components/Toast.jsx";
import { YearPicker, yearOf } from "../components/YearPicker.jsx";
import { today } from "../lib/format.js";
import { useUser } from "../lib/session.jsx";
import { WAITING } from "../lib/waiting.js";

export function OvertimePage() {
    const user = useUser();
    const [year, setYear] = useState(() => yearOf(today()));
    const [open, setOpen] = useState(null);
    // staleTime 0: trưởng phòng có thể vừa duyệt
    const query = useQuery({ queryKey: ["overtime", year], queryFn: () => getOvertime(year), staleTime: 0 });
    const queryClient = useQueryClient();
    const toast = useToast();
    const viewing = query.data?.find((r) => r.id === open);

    function finish(message) {
        for (const key of ["overtime", "team", "me", "attendance"]) queryClient.invalidateQueries({ queryKey: [key] });
        toast(message);
        setOpen(null);
    }

    return (
        <Page
            title="Tăng ca"
            picker={<YearPicker year={year} onChange={(next) => { setOpen(null); setYear(next); }} />}
            panel={viewing && (
                <OvertimePanel
                    key={open}
                    request={viewing}
                    own={viewing.employeeId === user.employeeId}
                    onClose={() => setOpen(null)}
                    onDecide={async (decision) => {
                        await decideOvertime(open, decision);
                        finish(`${decision.approve ? "Đã duyệt" : "Đã từ chối"} đơn của ${viewing.employeeName}`);
                    }}
                    onCancel={async (note) => {
                        await cancelOvertime(open, note);
                        finish(`Đã thu hồi đơn của ${viewing.employeeName}`);
                    }}
                />
            )}
        >
            <OtherYears waiting={WAITING.overtime} year={year} onChange={(next) => { setOpen(null); setYear(next); }} />
            <Loaded queries={[query]}>
                {(requests) => <OvertimeTable key={year} requests={requests} year={year} selected={open} onOpen={setOpen} />}
            </Loaded>
        </Page>
    );
}
