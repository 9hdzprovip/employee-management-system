import { useQuery } from "@tanstack/react-query";
import { getMyDependents, getMyPersonalInfo } from "../api/me.js";
import { formatDate, monthName, RELATIONSHIP_LABELS } from "../lib/format.js";
import { Figures, Loaded } from "./Page.jsx";
import { MyProfileRequests } from "./MyProfileRequests.jsx";
import { Table } from "./Table.jsx";

const columns = [
    { label: "Họ tên", cell: (d) => <strong>{d.name}</strong> },
    { label: "Quan hệ", cell: (d) => RELATIONSHIP_LABELS[d.relationship] },
    { label: "Ngày sinh", minor: true, cell: (d) => formatDate(d.birthDate) },
    { label: "Mã số thuế, số định danh", minor: true, cell: (d) => d.taxCode ?? "Chưa có" },
    { label: "Giảm trừ", cell: (d) => (d.endMonth ? `Từ ${monthName(d.startMonth)} đến hết ${monthName(d.endMonth)}` : `Từ ${monthName(d.startMonth)}`) },
];

/** Giấy tờ, tài khoản ngân hàng và người phụ thuộc của chính mình, muốn sửa thì gửi yêu cầu. Backend chỉ gửi 4 số cuối. */
export function MyPersonalInfo({ onRequest }) {
    const infoQuery = useQuery({ queryKey: ["me", "personal-info"], queryFn: getMyPersonalInfo });
    const dependentsQuery = useQuery({ queryKey: ["me", "dependents"], queryFn: getMyDependents });

    return (
        <div className="personal">
            <section>
                <h2>Giấy tờ và tài khoản nhận lương</h2>
                <Loaded queries={[infoQuery]}>
                    {(info) => (
                        <Figures items={[
                            ["Email", info.email ?? "Chưa có"],
                            ["Số CCCD", info.citizenId ?? "Chưa có"],
                            ["Ngày cấp", formatDate(info.citizenIdIssueDate)],
                            ["Nơi cấp", info.citizenIdIssuePlace ?? "—"],
                            ["Mã số thuế", info.taxCode ?? "Chưa có"],
                            ["Ngân hàng", info.bankName ?? "Chưa có"],
                            ["Số tài khoản", info.bankAccountNumber ?? "Chưa có"],
                            ["Chủ tài khoản", info.bankAccountHolder ?? "—"],
                        ]} />
                    )}
                </Loaded>
                <p className="table-note">Số giấy tờ và số tài khoản chỉ hiện 4 số cuối.</p>
                <p><button type="button" className="button" onClick={onRequest}>Yêu cầu sửa thông tin</button></p>
            </section>
            <MyProfileRequests />
            <section>
                <h2>Người phụ thuộc</h2>
                <Loaded queries={[dependentsQuery]}>
                    {(dependents) => dependents.length
                        ? <Table caption="Người phụ thuộc" columns={columns} rows={dependents} />
                        : <p className="table-note">Chưa khai người phụ thuộc nào.</p>}
                </Loaded>
            </section>
        </div>
    );
}
