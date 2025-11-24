package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.DailyRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AttendanceService {
    public void processAttendance(List<DailyRecord> records, String month) {
        // Ngày 5 xử lý tiếp (nhóm theo nhân viên, tổng work_days, leave_days,...)
    }
}