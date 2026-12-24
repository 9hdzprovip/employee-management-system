package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.util.TextUtils;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import java.time.LocalDate;

/** Khi lưu, cả hồ sơ được thay bằng nội dung này: trường nào null, để trống hoặc không gửi thì bị xóa trắng. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeProfileDTO {
    /** Từ 01/7/2025 số định danh 12 chữ số là mã số thuế của công dân; người chưa có số định danh dùng mã 10 chữ số */
    public static final String TAX_CODE = "^([0-9]{10}|[0-9]{12})$";

    @Size(max = 100, message = "Email dài tối đa 100 ký tự")
    @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "Email không đúng định dạng")
    private String email;

    @Pattern(regexp = "^[0-9]{12}$", message = "Số CCCD phải có đúng 12 chữ số")
    private String citizenId;

    @PastOrPresent(message = "Ngày cấp CCCD không được ở tương lai")
    private LocalDate citizenIdIssueDate;

    @Size(max = 100, message = "Nơi cấp dài tối đa 100 ký tự")
    private String citizenIdIssuePlace;

    @Size(max = 100, message = "Tên ngân hàng dài tối đa 100 ký tự")
    private String bankName;

    // Nhiều ngân hàng cho đặt số tài khoản ngắn hoặc có chữ cái
    @Pattern(regexp = "^[0-9A-Za-z]{3,30}$", message = "Số tài khoản phải gồm 3–30 chữ số hoặc chữ cái không dấu")
    private String bankAccountNumber;

    @Size(max = 100, message = "Tên chủ tài khoản dài tối đa 100 ký tự")
    private String bankAccountHolder;

    @Pattern(regexp = TAX_CODE, message = "Mã số thuế phải có 10 chữ số, hoặc 12 chữ số nếu dùng số định danh")
    private String taxCode;

    // Ô bỏ trống trên form gửi lên chuỗi rỗng
    public void setEmail(String value) { email = TextUtils.clean(value); }
    public void setCitizenId(String value) { citizenId = TextUtils.cleanCode(value); }
    public void setCitizenIdIssuePlace(String value) { citizenIdIssuePlace = TextUtils.clean(value); }
    public void setBankName(String value) { bankName = TextUtils.clean(value); }
    public void setBankAccountNumber(String value) { bankAccountNumber = TextUtils.cleanCode(value); }
    public void setBankAccountHolder(String value) { bankAccountHolder = TextUtils.clean(value); }
    public void setTaxCode(String value) { taxCode = TextUtils.cleanCode(value); }
}
