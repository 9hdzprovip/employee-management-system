import { useQuery, useQueryClient } from "@tanstack/react-query";
import { getEmployeeProfile, replaceEmployeeProfile } from "../api/employees.js";
import { today } from "../lib/format.js";
import { Dialog, Field } from "./Form.jsx";
import { Loaded } from "./Page.jsx";
import { useToast } from "./Toast.jsx";

/** Giấy tờ, mã số thuế và tài khoản ngân hàng của một nhân viên */
export function ProfileDialog({ employee, onClose }) {
    const queryClient = useQueryClient();
    const toast = useToast();
    // Dữ liệu nhạy cảm nên không giữ lại sau khi đóng, và không tạm hiện hồ sơ của người vừa xem trước đó
    const query = useQuery({
        queryKey: ["employee-profile", employee.id],
        queryFn: () => getEmployeeProfile(employee.id),
        placeholderData: undefined,
        gcTime: 0,
        // Đang gõ dở thì không tải lại
        refetchOnWindowFocus: false,
        refetchOnReconnect: false,
    });

    return (
        <Dialog
            title={`Giấy tờ và tài khoản của ${employee.name}`}
            submitLabel="Lưu hồ sơ"
            onClose={onClose}
            onSubmit={async (data) => {
                // Lưu là thay toàn bộ, nên lưu khi chưa có ô nào sẽ xóa trắng hồ sơ
                if (!query.data) throw new Error("Hồ sơ chưa tải xong, chưa lưu được");
                await replaceEmployeeProfile(employee.id, { ...data, citizenIdIssueDate: data.citizenIdIssueDate || null });
                await queryClient.invalidateQueries({ queryKey: ["me", "personal-info"] });
                toast(`Đã lưu hồ sơ của ${employee.name}`);
            }}
        >
            <Loaded queries={[query]}>
                {(profile) => (
                    <div className="personal-form">
                        <Field label="Email"><input name="email" type="email" maxLength={100} autoFocus autoComplete="off" defaultValue={profile.email ?? ""} /></Field>
                        <div className="field-row">
                            <Field label="Số CCCD"><input name="citizenId" inputMode="numeric" pattern="[0-9]{12}" title="12 chữ số, không có khoảng trắng" autoComplete="off" defaultValue={profile.citizenId ?? ""} /></Field>
                            <Field label="Ngày cấp"><input name="citizenIdIssueDate" type="date" max={today()} defaultValue={profile.citizenIdIssueDate ?? ""} /></Field>
                        </div>
                        <Field label="Nơi cấp"><input name="citizenIdIssuePlace" maxLength={100} autoComplete="off" defaultValue={profile.citizenIdIssuePlace ?? ""} /></Field>
                        <Field label="Mã số thuế" hint="10 chữ số, hoặc chính là số CCCD nếu đã dùng số định danh.">
                            <input name="taxCode" inputMode="numeric" pattern="[0-9]{10}|[0-9]{12}" title="10 hoặc 12 chữ số, không có khoảng trắng" autoComplete="off" defaultValue={profile.taxCode ?? ""} />
                        </Field>
                        <div className="field-row">
                            <Field label="Ngân hàng"><input name="bankName" maxLength={100} autoComplete="off" defaultValue={profile.bankName ?? ""} /></Field>
                            <Field label="Số tài khoản"><input name="bankAccountNumber" pattern="[0-9A-Za-z]{3,30}" title="3–30 chữ số hoặc chữ cái, không có khoảng trắng" autoComplete="off" defaultValue={profile.bankAccountNumber ?? ""} /></Field>
                        </div>
                        <Field label="Tên chủ tài khoản"><input name="bankAccountHolder" maxLength={100} autoComplete="off" defaultValue={profile.bankAccountHolder ?? ""} /></Field>
                        <p className="muted">Ô nào để trống thì thông tin đó được xóa khỏi hồ sơ.</p>
                    </div>
                )}
            </Loaded>
        </Dialog>
    );
}
