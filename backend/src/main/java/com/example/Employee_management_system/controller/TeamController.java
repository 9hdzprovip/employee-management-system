package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.LeaveDecisionDTO;
import com.example.Employee_management_system.dto.LeaveRequestDTO;
import com.example.Employee_management_system.dto.MyAttendanceDayDTO;
import com.example.Employee_management_system.dto.OvertimeRequestDTO;
import com.example.Employee_management_system.dto.TeamMemberDTO;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.LeaveService;
import com.example.Employee_management_system.service.OvertimeService;
import com.example.Employee_management_system.service.TeamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Dành cho trưởng phòng, với bất kỳ Role nào. Quyền do TeamAccessService kiểm tra ở từng request. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/team")
public class TeamController {

    private final TeamService teamService;
    private final LeaveService leaveService;
    private final OvertimeService overtimeService;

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

    /** Đơn nghỉ phép của người trong phòng, không có đơn của chính trưởng phòng. */
    @GetMapping("/leave")
    public List<LeaveRequestDTO> leave(@AuthenticationPrincipal AccountPrincipal principal, @RequestParam int year) {
        return leaveService.getTeam(principal.getId(), year);
    }

    @PostMapping("/leave/{id}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decideLeave(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id,
                            @Valid @RequestBody LeaveDecisionDTO dto) {
        leaveService.decideAsManager(principal.getId(), id, dto, principal.getUsername());
    }

    /** Đơn tăng ca của người trong phòng, không có đơn của chính trưởng phòng. */
    @GetMapping("/overtime")
    public List<OvertimeRequestDTO> overtime(@AuthenticationPrincipal AccountPrincipal principal, @RequestParam int year) {
        return overtimeService.getTeam(principal.getId(), year);
    }

    @PostMapping("/overtime/{id}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decideOvertime(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id,
                               @Valid @RequestBody LeaveDecisionDTO dto) {
        overtimeService.decideAsManager(principal.getId(), id, dto, principal.getUsername());
    }
}
