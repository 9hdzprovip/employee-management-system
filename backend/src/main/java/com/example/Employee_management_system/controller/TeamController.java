package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.MyAttendanceDayDTO;
import com.example.Employee_management_system.dto.TeamMemberDTO;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Dành cho trưởng phòng, với bất kỳ Role nào. Quyền do TeamAccessService kiểm tra ở từng request. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/team")
public class TeamController {

    private final TeamService teamService;

    @GetMapping("/members")
    public List<TeamMemberDTO> members(@AuthenticationPrincipal AccountPrincipal principal) {
        return teamService.getMembers(principal.getId());
    }

    @GetMapping("/attendance")
    public List<AttendanceMonthly> attendance(@AuthenticationPrincipal AccountPrincipal principal,
                                              @RequestParam String month) {
        return teamService.getAttendance(principal.getId(), month);
    }

    @GetMapping("/attendance/days")
    public List<MyAttendanceDayDTO> attendanceDays(@AuthenticationPrincipal AccountPrincipal principal,
                                              @RequestParam Long employeeId, @RequestParam String month) {
        return teamService.getAttendanceDays(principal.getId(), employeeId, month);
    }
}
