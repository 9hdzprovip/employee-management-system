package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.entity.DayIssue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Kết quả đọc file máy chấm công, dùng chung cho xem trước và nhập.
 *
 * @param from, to          ngày chấm đầu tiên và cuối cùng trong tháng; ngoài khoảng này chỉ ghi ngày lễ liền kề
 * @param skippedPunches    số lần chấm ngoài tháng, bị bỏ qua
 * @param people             số người khớp với file
 * @param days               số ngày công sẽ ghi
 * @param replacedExcelDays  số ngày đã nhập bằng Excel sẽ bị thay
 * @param notInFile          mã nhân viên đang làm việc nhưng không có trong file, không bị tính vắng
 * @param machinePeopleNotInFile người đã có ngày công từ máy trong khoảng này nhưng không có trong file, giữ nguyên
 * @param closedDates        ngày làm việc mà không ai chấm công
 * @param holidays           ngày lễ trong khoảng của file hoặc liền kề, và tên
 * @param uncoveredHolidays  ngày lễ rơi vào ngày làm việc nhưng không nằm trong hoặc liền kề khoảng của file, còn người trong file chưa có ngày công
 * @param keptManualDays     ngày đã sửa tay nên giữ nguyên
 * @param outsideEmployment  ngày có chấm công nhưng chưa vào làm hoặc đã nghỉ việc, không lưu
 * @param review             các ngày cần kiểm tra
 */
public record PunchSummary(
        LocalDate from, LocalDate to, int skippedPunches, int people, int days,
        Map<DayIssue, Long> issues,
        List<UnknownCode> unknownCodes,
        List<Long> notInFile,
        List<Long> machinePeopleNotInFile,
        List<LocalDate> closedDates,
        Map<LocalDate, String> holidays,
        Map<LocalDate, String> uncoveredHolidays,
        List<DayRef> keptManualDays,
        List<DayRef> outsideEmployment,
        long replacedExcelDays,
        List<AttendanceDay> review) {

    public record UnknownCode(String code, int punches) {
    }

    public record DayRef(Long employeeId, LocalDate workDate) {
    }
}
