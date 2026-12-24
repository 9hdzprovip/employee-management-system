package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.*;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.ForbiddenException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.mail.Notice;
import com.example.Employee_management_system.repository.*;
import com.example.Employee_management_system.service.TeamAccessService.SelfAccess;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Đơn nghỉ phép năm và số phép còn lại.
 *
 * <p>Thứ tự khóa khi duyệt và hủy: đơn, rồi các tháng, rồi nhân viên. Việc nhập chấm công khóa tháng trước
 * rồi mới chạm đến nhân viên, nên làm ngược lại thì hai bên có thể chờ lẫn nhau.
 */
@Service
@RequiredArgsConstructor
public class LeaveService {

    /** Khoản 1 Điều 113 Bộ luật Lao động, điều kiện bình thường. Công việc nặng nhọc thì nhân sự đặt riêng. */
    private static final int BASE_DAYS = 12;
    /** Điều 114: cứ đủ số năm này thì thêm một ngày. */
    private static final int YEARS_PER_EXTRA_DAY = 5;

    private final LeaveRequestRepository requestRepo;
    private final LeaveDayRepository leaveDayRepo;
    private final LeaveAllowanceRepository allowanceRepo;
    private final EmployeeRepository employeeRepo;
    private final AttendanceDayRepository dayRepo;
    private final AttendanceService attendance;
    private final HolidayService holidays;
    private final PayrollMonthService payrollMonths;
    private final TeamAccessService teamAccess;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    // Xem

    @Transactional(readOnly = true)
    public MyLeaveDTO getOwn(Long employeeId, int year) {
        return new MyLeaveDTO(balance(findEmployee(employeeId), year),
                toDTOs(requestRepo.findByEmployeeIdInAndFromDateBetweenOrderByIdDesc(List.of(employeeId), firstDay(year), lastDay(year))));
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestDTO> getAll(int year) {
        return toDTOs(requestRepo.findByFromDateBetweenOrderByIdDesc(firstDay(year), lastDay(year)));
    }

    /** Đơn của người trong các phòng tài khoản này quản lý, không có đơn của chính họ. */
    @Transactional(readOnly = true)
    public List<LeaveRequestDTO> getTeam(Long accountId, int year) {
        List<Long> ids = teamAccess.getManagedEmployees(accountId, SelfAccess.DENIED).stream().map(Employee::getId).toList();
        return toDTOs(requestRepo.findByEmployeeIdInAndFromDateBetweenOrderByIdDesc(ids, firstDay(year), lastDay(year)));
    }

    /** Số phép của mọi người có làm việc trong năm. */
    @Transactional(readOnly = true)
    public List<LeaveBalanceDTO> getBalances(int year) {
        return balances(employeeRepo.findAllByOrderByIdAsc().stream()
                .filter(e -> !e.getHireDate().isAfter(lastDay(year)))
                .filter(e -> e.getLastWorkDate() == null || !e.getLastWorkDate().isBefore(firstDay(year)))
                .toList(), year);
    }

    // Gửi và rút đơn

    @Transactional
    public LeaveRequestDTO submit(Long employeeId, LeaveRequestCreateDTO dto) {
        LocalDate from = dto.fromDate();
        LocalDate to = dto.toDate();
        if (from.isAfter(to)) {
            throw new BadRequestException("Ngày nghỉ cuối cùng không được trước ngày bắt đầu");
        }
        if (from.getYear() != to.getYear()) {
            throw new BadRequestException("Phép tính theo từng năm. Hãy tách thành hai đơn, mỗi đơn trong một năm.");
        }
        if (to.getYear() > today().getYear() + 1) {
            throw new BadRequestException("Chỉ gửi được đơn đến hết năm sau");
        }
        // Khóa để hai đơn gửi cùng lúc không cùng dùng số phép còn lại
        Employee employee = lockEmployee(employeeId);
        List<LocalDate> dates = leaveDates(employee, from, to);
        monthsOf(from, to).forEach(month -> payrollMonths.requireOpen(month.toString()));
        requestRepo.findOverlapping(employeeId, from, to, List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED)).stream().findFirst()
                .ifPresent(other -> {
                    throw new BadRequestException("Bạn đã có đơn nghỉ " + range(other) + ". Hãy chọn ngày khác hoặc rút đơn đó.");
                });
        LeaveBalanceDTO balance = balance(employee, from.getYear());
        int available = balance.getRemaining() - balance.pending();
        if (dates.size() > available) {
            throw new BadRequestException("Đơn này cần " + dates.size() + " ngày phép, bạn chỉ còn " + Math.max(0, available) + " ngày"
                    + (balance.pending() > 0 ? " sau khi trừ các đơn đang chờ duyệt" : ""));
        }
        LeaveRequest saved = requestRepo.save(LeaveRequest.builder().employeeId(employeeId).fromDate(from).toDate(to)
                .reason(dto.reason().trim()).status(LeaveStatus.PENDING).createdAt(Instant.now()).build());
        return LeaveRequestDTO.from(saved, employee.getName(), dates.size());
    }

    /** Đơn đã duyệt chỉ tự rút được khi chưa đến ngày nghỉ, sau đó phải nhờ nhân sự. */
    @Transactional
    public void withdraw(Long employeeId, Long requestId, String username) {
        LeaveRequest request = requestRepo.findForUpdate(requestId)
                .filter(r -> r.getEmployeeId().equals(employeeId))
                .orElseThrow(LeaveService::notFound);
        if (request.getStatus() == LeaveStatus.APPROVED && !request.getFromDate().isAfter(today())) {
            throw new BadRequestException("Đơn đã duyệt và đã đến ngày nghỉ. Hãy báo bộ phận nhân sự để hủy.");
        }
        cancel(request, username, null);
    }

    // Duyệt

    /** Trưởng phòng duyệt đơn của người trong phòng mình. */
    @Transactional
    public void decideAsManager(Long accountId, Long requestId, LeaveDecisionDTO dto, String username) {
        teamAccess.requireManagedDepartments(accountId);
        LeaveRequest request = requestRepo.findForUpdate(requestId).orElseThrow(LeaveService::notFound);
        try {
            teamAccess.requireManagedEmployee(accountId, request.getEmployeeId(), SelfAccess.DENIED);
        } catch (NotFoundException e) {
            // Đơn của phòng khác phải trông như đơn không tồn tại
            throw notFound();
        }
        decide(request, dto, username);
    }

    /** Nhân sự và quản trị viên duyệt đơn của mọi người, trừ đơn của chính mình. Quyền kiểm tra trong SecurityConfig. */
    @Transactional
    public void decideAsHr(Long ownEmployeeId, Long requestId, LeaveDecisionDTO dto, String username) {
        LeaveRequest request = requestRepo.findForUpdate(requestId).orElseThrow(LeaveService::notFound);
        if (request.getEmployeeId().equals(ownEmployeeId)) {
            throw new ForbiddenException("Bạn không thể tự duyệt đơn của chính mình");
        }
        decide(request, dto, username);
    }

    @Transactional
    public void cancelAsHr(Long requestId, String note, String username) {
        LeaveRequest request = requestRepo.findForUpdate(requestId).orElseThrow(LeaveService::notFound);
        cancel(request, username, note.trim());
        notifyOwner(request, "đã bị nhân sự hủy");
    }

    private void decide(LeaveRequest request, LeaveDecisionDTO dto, String username) {
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new BadRequestException("Đơn này đã được xử lý. Hãy tải lại trang.");
        }
        String note = dto.note() == null || dto.note().isBlank() ? null : dto.note().trim();
        if (!dto.approve()) {
            if (note == null) {
                throw new BadRequestException("Cần ghi lý do từ chối");
            }
            close(request, LeaveStatus.REJECTED, username, note);
            notifyOwner(request, "bị từ chối");
            return;
        }

        List<YearMonth> months = monthsOf(request.getFromDate(), request.getToDate());
        lockMonths(months);
        Employee employee = lockEmployee(request.getEmployeeId());
        List<LocalDate> dates = leaveDates(employee, request.getFromDate(), request.getToDate());
        int remaining = balance(employee, request.getFromDate().getYear()).getRemaining();
        if (dates.size() > remaining) {
            throw new BadRequestException("Đơn này cần " + dates.size() + " ngày phép, " + employee.getName() + " chỉ còn "
                    + Math.max(0, remaining) + " ngày");
        }
        close(request, LeaveStatus.APPROVED, username, note);
        leaveDayRepo.saveAll(dates.stream().map(date -> LeaveDay.builder().requestId(request.getId())
                .employeeId(employee.getId()).leaveDate(date).build()).toList());
        months.forEach(month -> addToAttendance(employee.getId(), month, dates));
        notifyOwner(request, "đã được duyệt");
        audit.record(AuditAction.LEAVE_APPROVED, employee.getId(), AuditService.nameOf(employee),
                "Nghỉ phép " + range(request) + ", " + dates.size() + " ngày");
    }

    private void cancel(LeaveRequest request, String username, String note) {
        if (request.getStatus() != LeaveStatus.PENDING && request.getStatus() != LeaveStatus.APPROVED) {
            throw new BadRequestException("Đơn này đã bị từ chối hoặc đã hủy");
        }
        if (request.getStatus() == LeaveStatus.APPROVED) {
            List<YearMonth> months = monthsOf(request.getFromDate(), request.getToDate());
            lockMonths(months);
            Set<LocalDate> dates = leaveDayRepo.findByRequestIdIn(List.of(request.getId())).stream()
                    .map(LeaveDay::getLeaveDate).collect(Collectors.toSet());
            leaveDayRepo.deleteByRequest(request.getId());
            months.forEach(month -> removeFromAttendance(request.getEmployeeId(), month, dates));
            audit.record(AuditAction.LEAVE_CANCELLED, request.getEmployeeId(),
                    AuditService.nameOf(findEmployee(request.getEmployeeId())),
                    "Hủy đơn nghỉ phép đã duyệt " + range(request) + ", trả lại " + dates.size() + " ngày");
        }
        close(request, LeaveStatus.CANCELLED, username, note);
    }

    private void notifyOwner(LeaveRequest request, String result) {
        events.publishEvent(new Notice(request.getEmployeeId(), "Đơn nghỉ phép " + result,
                "Đơn nghỉ phép " + range(request) + " của bạn " + result + ".", "/nghi-phep-cua-toi"));
    }

    private void close(LeaveRequest request, LeaveStatus status, String username, String note) {
        request.setStatus(status);
        request.setDecidedBy(username);
        request.setDecidedAt(Instant.now());
        request.setDecisionNote(note);
    }

    // Chấm công

    /** Tháng chưa nhập chấm công thì thôi, đơn được ghép vào lúc nhập. */
    private void addToAttendance(Long employeeId, YearMonth month, List<LocalDate> dates) {
        if (!attendance.hasDays(month)) return;
        Map<Long, Set<LocalDate>> approved = Map.of(employeeId, dates.stream()
                .filter(d -> YearMonth.from(d).equals(month)).collect(Collectors.toSet()));
        List<AttendanceDay> days = daysOf(employeeId, month);
        days.stream().filter(d -> LeaveAttendance.covers(approved, d)).forEach(LeaveAttendance::apply);
        dayRepo.saveAll(LeaveAttendance.missing(approved, days));
        attendance.refreshTotals(month, Set.of(employeeId));
    }

    private void removeFromAttendance(Long employeeId, YearMonth month, Set<LocalDate> dates) {
        Set<LocalDate> holidayDates = holidays.datesIn(month);
        for (AttendanceDay day : daysOf(employeeId, month)) {
            if (!dates.contains(day.getWorkDate()) || holidayDates.contains(day.getWorkDate())) continue;
            if (day.getSource() == DaySource.REQUEST && day.getWorkDate().isAfter(today())) {
                dayRepo.delete(day);
            } else if (day.getSource() == DaySource.REQUEST) {
                // Không còn đơn thì là vắng, nhưng để nhân sự xem lại trước khi trừ lương
                day.setStatus(AttendanceStatus.ABSENT);
                day.setSource(DaySource.MACHINE);
                day.setIssue(DayIssue.NO_PUNCH);
                day.setNote(null);
            } else if (day.getIssue() == DayIssue.LEAVE_CONFLICT) {
                day.setIssue(null);
            } else if (day.getStatus() == AttendanceStatus.LEAVE && day.getSource() == DaySource.EXCEL) {
                day.setIssue(DayIssue.LEAVE_NO_REQUEST);
            }
        }
        if (attendance.hasDays(month)) {
            attendance.refreshTotals(month, Set.of(employeeId));
        }
    }

    private List<AttendanceDay> daysOf(Long employeeId, YearMonth month) {
        return dayRepo.findByEmployeeIdInAndWorkDateBetween(List.of(employeeId), month.atDay(1), month.atEndOfMonth());
    }

    /** Luôn khóa từ tháng nhỏ đến tháng lớn. Tháng chỉ có số tổng thì không ghép đơn vào được. */
    private void lockMonths(List<YearMonth> months) {
        for (YearMonth month : months) {
            payrollMonths.lockOpenMonth(month.toString());
            attendance.requireDays(month);
        }
    }

    // Số phép

    /** Đặt riêng số phép của một người trong một năm, hoặc quay về số tự tính. */
    @Transactional
    public LeaveBalanceDTO setAllowance(LeaveAllowanceDTO dto) {
        checkYear(dto.year());
        Employee employee = lockEmployee(dto.employeeId());
        int before = balance(employee, dto.year()).allowance();
        Optional<LeaveAllowance> old = allowanceRepo.findByEmployeeIdAndYear(employee.getId(), dto.year());
        if (dto.days() == null) {
            old.ifPresent(allowanceRepo::delete);
        } else {
            LeaveAllowance row = old.orElseGet(() -> LeaveAllowance.builder().employeeId(employee.getId()).year(dto.year()).build());
            row.setDays(dto.days());
            allowanceRepo.save(row);
        }
        allowanceRepo.flush();
        LeaveBalanceDTO after = balance(employee, dto.year());
        audit.record(AuditAction.LEAVE_ALLOWANCE_CHANGED, employee.getId(), AuditService.nameOf(employee),
                "Phép năm " + dto.year() + ": " + AuditService.change(before, after.allowance()) + " ngày"
                        + (after.custom() ? "" : ", tự tính"));
        return after;
    }

    private LeaveBalanceDTO balance(Employee employee, int year) {
        return balances(List.of(employee), year).get(0);
    }

    private List<LeaveBalanceDTO> balances(List<Employee> employees, int year) {
        LocalDate from = firstDay(year);
        LocalDate to = lastDay(year);
        List<Long> ids = employees.stream().map(Employee::getId).toList();
        Set<LocalDate> holidayDates = holidays.datesBetween(from, to);
        WorkSchedule schedule = attendance.getSchedule();
        Map<Long, Integer> custom = allowanceRepo.findByYear(year).stream()
                .collect(Collectors.toMap(LeaveAllowance::getEmployeeId, LeaveAllowance::getDays));
        Map<Long, List<LeaveDay>> approved = leaveDayRepo.findByEmployeeIdInAndLeaveDateBetween(ids, from, to).stream()
                .collect(Collectors.groupingBy(LeaveDay::getEmployeeId));
        // Nhân sự đã xác nhận là không nghỉ phép: ngày phép được trả lại
        Set<String> returned = approved.isEmpty() ? Set.of()
                : dayRepo.findByEmployeeIdInAndWorkDateBetween(approved.keySet(), from, to).stream()
                        .filter(d -> d.getStatus() != AttendanceStatus.LEAVE && d.getIssue() == null)
                        .map(d -> d.getEmployeeId() + "|" + d.getWorkDate()).collect(Collectors.toSet());
        Map<Long, List<LeaveRequest>> pending = requestRepo.findByEmployeeIdInAndFromDateBetweenOrderByIdDesc(ids, from, to).stream()
                .filter(r -> r.getStatus() == LeaveStatus.PENDING).collect(Collectors.groupingBy(LeaveRequest::getEmployeeId));
        return employees.stream().map(e -> new LeaveBalanceDTO(e.getId(), year,
                custom.getOrDefault(e.getId(), defaultAllowance(e, year)), custom.containsKey(e.getId()),
                (int) approved.getOrDefault(e.getId(), List.of()).stream().map(LeaveDay::getLeaveDate)
                        .filter(d -> !holidayDates.contains(d) && e.isEmployedOn(d) && !returned.contains(e.getId() + "|" + d)).count(),
                pending.getOrDefault(e.getId(), List.of()).stream()
                        .mapToInt(r -> workingDates(r.getFromDate(), r.getToDate(), schedule, holidayDates).size()).sum())).toList();
    }

    /**
     * Điều 66 Nghị định 145/2020/NĐ-CP: (12 + ngày thêm theo thâm niên) / 12 × số tháng làm việc trong năm. Tháng làm từ
     * một nửa trở lên được tính tròn tháng; ở đây xét theo ngày dương lịch. Nghị định không nói cách làm tròn
     * số lẻ, nên làm tròn từ nửa ngày trở lên.
     */
    static int defaultAllowance(Employee employee, int year) {
        long months = 0;
        for (int m = 1; m <= 12; m++) {
            YearMonth month = YearMonth.of(year, m);
            long employed = month.atDay(1).datesUntil(month.atEndOfMonth().plusDays(1)).filter(employee::isEmployedOn).count();
            if (employed * 2 >= month.lengthOfMonth()) months++;
        }
        LocalDate end = lastDay(year);
        if (employee.getLastWorkDate() != null && employee.getLastWorkDate().isBefore(end)) end = employee.getLastWorkDate();
        long years = Math.max(0, ChronoUnit.YEARS.between(employee.getHireDate(), end.plusDays(1)));
        return (int) Math.round((BASE_DAYS + years / YEARS_PER_EXTRA_DAY) * months / 12.0);
    }

    // Ngày

    /** Các ngày phải dùng phép. Báo lỗi nếu có ngày ngoài thời gian làm việc ở công ty, hoặc không có ngày nào. */
    private List<LocalDate> leaveDates(Employee employee, LocalDate from, LocalDate to) {
        if (!employee.isEmployedOn(from) || !employee.isEmployedOn(to)) {
            throw new BadRequestException("Có ngày nghỉ nằm ngoài thời gian làm việc ở công ty của " + employee.getName());
        }
        List<LocalDate> dates = workingDates(from, to, attendance.getSchedule(), holidays.datesBetween(from, to));
        if (dates.isEmpty()) {
            throw new BadRequestException("Các ngày này đều là ngày lễ hoặc ngày nghỉ trong tuần, không cần xin phép");
        }
        return dates;
    }

    private static List<LocalDate> workingDates(LocalDate from, LocalDate to, WorkSchedule schedule, Set<LocalDate> holidayDates) {
        return from.datesUntil(to.plusDays(1)).filter(d -> schedule.isWorkingDay(d) && !holidayDates.contains(d)).toList();
    }

    private static List<YearMonth> monthsOf(LocalDate from, LocalDate to) {
        List<YearMonth> months = new ArrayList<>();
        for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) months.add(m);
        return months;
    }

    private List<LeaveRequestDTO> toDTOs(List<LeaveRequest> requests) {
        if (requests.isEmpty()) return List.of();
        int year = requests.get(0).getFromDate().getYear();
        Set<LocalDate> holidayDates = holidays.datesBetween(firstDay(year), lastDay(year));
        WorkSchedule schedule = attendance.getSchedule();
        Map<Long, String> names = employeeRepo.findAllById(requests.stream().map(LeaveRequest::getEmployeeId).toList()).stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getName));
        Map<Long, Long> approvedDays = leaveDayRepo.findByRequestIdIn(requests.stream().map(LeaveRequest::getId).toList()).stream()
                .filter(d -> !holidayDates.contains(d.getLeaveDate()))
                .collect(Collectors.groupingBy(LeaveDay::getRequestId, Collectors.counting()));
        return requests.stream().map(r -> LeaveRequestDTO.from(r, names.get(r.getEmployeeId()), r.getStatus() == LeaveStatus.APPROVED
                ? approvedDays.getOrDefault(r.getId(), 0L).intValue()
                : workingDates(r.getFromDate(), r.getToDate(), schedule, holidayDates).size())).toList();
    }

    private Employee lockEmployee(Long id) {
        return employeeRepo.findForUpdate(id).orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
    }

    private Employee findEmployee(Long id) {
        return employeeRepo.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Không tìm thấy đơn nghỉ phép này");
    }

    private static String range(LeaveRequest r) {
        return r.getFromDate().equals(r.getToDate()) ? "ngày " + PayrollText.date(r.getFromDate())
                : "từ " + PayrollText.date(r.getFromDate()) + " đến " + PayrollText.date(r.getToDate());
    }

    private static LocalDate today() {
        return LocalDate.now(PayrollText.ZONE);
    }

    private static LocalDate firstDay(int year) {
        checkYear(year);
        return LocalDate.of(year, 1, 1);
    }

    private static LocalDate lastDay(int year) {
        return LocalDate.of(year, 12, 31);
    }

    private static void checkYear(int year) {
        if (year < 2000 || year > 2100) {
            throw new BadRequestException("Năm phải từ 2000 đến 2100");
        }
    }
}
