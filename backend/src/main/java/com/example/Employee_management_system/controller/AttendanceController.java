package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.AttendanceDayEditDTO;
import com.example.Employee_management_system.dto.AttendanceReviewDTO;
import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.dto.Punch;
import com.example.Employee_management_system.dto.PunchSummary;
import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.entity.WorkSchedule;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.service.AttendanceService;
import com.example.Employee_management_system.service.PunchImportService;
import com.example.Employee_management_system.util.ExcelReader;
import com.example.Employee_management_system.util.PunchReader;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@RestController
@RequiredArgsConstructor
@RequestMapping("/attendance")
public class AttendanceController {

    private final ExcelReader excelReader;
    private final AttendanceService attendanceService;
    private final PunchReader punchReader;
    private final PunchImportService punchImport;

    @PostMapping("/upload")
    public ResponseEntity<?> uploadAttendance(
            @RequestParam("file") MultipartFile file,
            @RequestParam("month") String month
    ) throws Exception {

        requireSize(file, 5);
        List<DailyRecord> records = excelReader.readAttendanceExcel(file.getInputStream());

        attendanceService.processAttendance(records, month);

        return ResponseEntity.ok("Upload & xử lý chấm công thành công!");
    }

    /** Đọc file của máy chấm công và báo kết quả, chưa lưu gì. */
    @PostMapping("/punches/preview")
    public PunchSummary previewPunches(@RequestParam MultipartFile file, @RequestParam String month) throws IOException {
        return punchImport.preview(readPunches(file, month), month);
    }

    @PostMapping("/punches")
    public PunchSummary importPunches(@RequestParam MultipartFile file, @RequestParam String month) throws IOException {
        return punchImport.importPunches(readPunches(file, month), month);
    }

    private List<Punch> readPunches(MultipartFile file, String month) throws IOException {
        String name = String.valueOf(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
            requireSize(file, 10);
        }
        return punchReader.read(name, file.getInputStream(), attendanceService.parseMonth(month));
    }

    /** File Excel tốn bộ nhớ hơn file chữ nhiều lần nên có giới hạn riêng, thấp hơn max-file-size. */
    private void requireSize(MultipartFile file, int megabytes) {
        if (file.getSize() > megabytes * 1024L * 1024) {
            throw new BadRequestException("File Excel quá lớn, tối đa " + megabytes + " MB");
        }
    }

    @GetMapping
    public ResponseEntity<?> getAttendanceByMonth(@RequestParam String month) {
        return ResponseEntity.ok(attendanceService.getAttendanceByMonth(month));
    }

    @GetMapping("/days")
    public List<AttendanceDay> getDays(@RequestParam Long employeeId, @RequestParam String month) {
        return attendanceService.getDays(employeeId, month);
    }

    @GetMapping("/review")
    public AttendanceReviewDTO getReview(@RequestParam String month) {
        return attendanceService.getReview(month);
    }

    @PutMapping("/days")
    public AttendanceDay saveDay(@Valid @RequestBody AttendanceDayEditDTO dto, Principal principal) {
        return attendanceService.saveDay(dto, principal.getName());
    }

    @DeleteMapping("/days")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDay(@RequestParam Long employeeId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        attendanceService.deleteDay(employeeId, date);
    }

    @PostMapping("/days/confirm")
    public AttendanceDay confirmDay(@RequestParam Long employeeId,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                    Principal principal) {
        return attendanceService.confirmDay(employeeId, date, principal.getName());
    }

    @GetMapping("/schedule")
    public WorkSchedule getSchedule() {
        return attendanceService.getSchedule();
    }

    @PutMapping("/schedule")
    public WorkSchedule saveSchedule(@Valid @RequestBody WorkSchedule schedule) {
        return attendanceService.saveSchedule(schedule);
    }
}
