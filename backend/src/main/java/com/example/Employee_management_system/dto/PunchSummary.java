package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.entity.DayIssue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Kết quả đọc file máy chấm công, dùng chung cho xem trước và nhập.
 *
 * @param people             số người khớp với file
 * @param days               số ngày công sẽ ghi
 * @param replacedExcelDays  số ngày đã nhập bằng Excel sẽ bị thay
 * @param notInFile          mã nhân viên đang làm việc nhưng không có trong file, không bị tính vắng
 * @param closedDates        ngày không ai chấm công
 * @param keptManualDays     ngày đã sửa tay nên giữ nguyên
 * @param outsideEmployment  ngày có chấm công nhưng chưa vào làm hoặc đã nghỉ việc, không lưu
 * @param review             các ngày cần kiểm tra
 */
public record PunchSummary(
        LocalDate from, LocalDate to, int people, int days,
        Map<DayIssue, Long> issues,
        List<UnknownCode> unknownCodes,
        List<Long> notInFile,
        List<LocalDate> closedDates,
        List<DayRef> keptManualDays,
        List<DayRef> outsideEmployment,
        long replacedExcelDays,
        List<AttendanceDay> review) {

    public record UnknownCode(String code, int punches) {
    }

    public record DayRef(Long employeeId, LocalDate workDate) {
    }
}
