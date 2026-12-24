import { useQuery } from "@tanstack/react-query";
import { requestYear } from "../lib/waiting.js";

/** Nhắc đơn chờ duyệt nằm ở năm khác với năm đang xem. waiting: một truy vấn đơn trong WAITING */
export function OtherYears({ waiting, year, onChange }) {
    const { data = [] } = useQuery({ ...waiting, staleTime: 0 });
    const others = [...Map.groupBy(data.filter((r) => requestYear(r) !== year), requestYear)].sort(([a], [b]) => a - b);
    return others.map(([other, requests]) => (
        <p key={other} className="notice">
            Còn {requests.length} đơn chờ duyệt của năm {other}. <button type="button" className="row-link" onClick={() => onChange(other)}>Xem năm {other}</button>
        </p>
    ));
}
