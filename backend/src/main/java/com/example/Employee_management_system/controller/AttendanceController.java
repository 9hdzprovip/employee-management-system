package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.service.AttendanceService;
import com.example.Employee_management_system.util.ExcelReader;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/attendance")
public class AttendanceController {

    private final ExcelReader excelReader;
    private final AttendanceService attendanceService;

    @PostMapping("/upload")
    public ResponseEntity<?> uploadAttendance(
            @RequestParam("file") MultipartFile file,
            @RequestParam("month") String month
    ) throws Exception {

        List<DailyRecord> records = excelReader.readAttendanceExcel(file.getInputStream());

        attendanceService.processAttendance(records, month);

        return ResponseEntity.ok("Upload & xử lý chấm công thành công!");
    }

    @GetMapping
    public ResponseEntity<?> getAttendanceByMonth(@RequestParam String month) {
        return ResponseEntity.ok(attendanceService.getAttendanceByMonth(month));
    }

    @GetMapping("/days")
    public List<AttendanceDay> getDays(@RequestParam Long employeeId, @RequestParam String month) {
        return attendanceService.getDays(employeeId, month);
    }
}
