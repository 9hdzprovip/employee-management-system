package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.LeaveDecisionDTO;
import com.example.Employee_management_system.dto.OvertimeRequestCreateDTO;
import com.example.Employee_management_system.dto.OvertimeRequestDTO;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.ForbiddenException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.mail.Notice;
import com.example.Employee_management_system.repository.AttendanceDayRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.LeaveRequestRepository;
import com.example.Employee_management_system.repository.OvertimeRequestRepository;
import com.example.Employee_management_system.service.TeamAccessService.SelfAccess;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Đơn tăng ca. Cách duyệt giống đơn nghỉ phép ({@link LeaveService}): trưởng phòng duyệt cho phòng mình,
 * nhân sự duyệt cho mọi người, không ai tự duyệt đơn của mình. Khi duyệt và hủy thì khóa đơn trước, rồi đến tháng.
 */
@Service
@RequiredArgsConstructor
public class OvertimeService {

    // Giờ làm thêm tối đa: Điều 107 Bộ luật Lao động, Điều 60 Nghị định 145/2020/NĐ-CP. Vượt thì chỉ cảnh báo, vì một số
    // ngành được làm đến 300 giờ mỗi năm. Mức 60 giờ mỗi tháng của Nghị quyết 17/2022 chỉ áp dụng đến hết năm 2022.
    /** Một nửa của 8 giờ làm việc bình thường */
    private static final int MAX_WORKING_DAY = 4;
    private static final int MAX_DAY_OFF = 12;
    private static final int MAX_MONTH = 40;
    private static final int MAX_YEAR = 200;

    private static final List<LeaveStatus> ACTIVE = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final OvertimeRequestRepository requestRepo;
    private final LeaveRequestRepository leaveRepo;
    private final EmployeeRepository employeeRepo;
    private final AttendanceDayRepository dayRepo;
    private final AttendanceService attendance;
    private final LeaveAttendance leave;
    private final OvertimeAttendance overtime;
    private final HolidayService holidays;
    private final PayrollMonthService payrollMonths;
    private final TeamAccessService teamAccess;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    // Xem

    @Transactional(readOnly = true)
    public List<OvertimeRequestDTO> getOwn(Long employeeId, int year) {
        return ofEmployees(List.of(employeeId), year);
    }

    @Transactional(readOnly = true)
    public List<OvertimeRequestDTO> getAll(int year) {
        return toDTOs(requestRepo.findByWorkDateBetweenOrderByIdDesc(firstDay(year), lastDay(year)));
    }

    /** Đơn của người trong các phòng tài khoản này quản lý, không có đơn của chính họ. */
    @Transactional(readOnly = true)
    public List<OvertimeRequestDTO> getTeam(Long accountId, int year) {
        return ofEmployees(teamAccess.getManagedEmployees(accountId, SelfAccess.DENIED).stream().map(Employee::getId).toList(), year);
    }

    private List<OvertimeRequestDTO> ofEmployees(List<Long> ids, int year) {
        return toDTOs(requestRepo.findByEmployeeIdInAndWorkDateBetweenOrderByIdDesc(ids, firstDay(year), lastDay(year)));
    }

    // Gửi và rút đơn

    /** Gửi được cả sau khi đã làm, miễn là tháng đó chưa chốt lương. */
    @Transactional
    public OvertimeRequestDTO submit(Long employeeId, OvertimeRequestCreateDTO dto) {
        LocalDate date = dto.workDate();
        if (dto.hours() * 2 % 1 != 0) {
            throw new BadRequestException("Số giờ tăng ca tính theo nửa giờ, ví dụ 1,5 hoặc 2");
        }
        if (YearMonth.from(date).isAfter(YearMonth.from(today()).plusMonths(1))) {
            throw new BadRequestException("Chỉ gửi được đơn tăng ca đến hết tháng sau");
        }
        // Khóa để hai lần bấm gửi không tạo hai đơn cho cùng một ngày
        Employee employee = employeeRepo.findForUpdate(employeeId).orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
        requireEmployed(employee, date);
        payrollMonths.requireOpen(YearMonth.from(date).toString());
        if (requestRepo.existsByEmployeeIdAndWorkDateAndStatusIn(employeeId, date, ACTIVE)) {
            throw new BadRequestException("Bạn đã có đơn tăng ca ngày " + PayrollText.date(date) + ". Muốn đổi số giờ thì rút đơn đó trước.");
        }
        if (!isDayOff(date) && !leaveRepo.findOverlapping(employeeId, date, date, ACTIVE).isEmpty()) {
            throw new BadRequestException("Bạn đã xin nghỉ phép ngày " + PayrollText.date(date));
        }
        OvertimeRequest saved = requestRepo.save(OvertimeRequest.builder().employeeId(employeeId).workDate(date).hours(dto.hours())
                .reason(dto.reason().trim()).status(LeaveStatus.PENDING).createdAt(Instant.now()).build());
        return toDTOs(List.of(saved)).get(0);
    }

    /** Đơn đã duyệt chỉ tự rút được khi chưa đến ngày tăng ca, sau đó phải nhờ nhân sự. */
    @Transactional
    public void withdraw(Long employeeId, Long requestId, String username) {
        OvertimeRequest request = requestRepo.findForUpdate(requestId)
                .filter(r -> r.getEmployeeId().equals(employeeId))
                .orElseThrow(OvertimeService::notFound);
        if (request.getStatus() == LeaveStatus.APPROVED && !request.getWorkDate().isAfter(today())) {
            throw new BadRequestException("Đơn đã duyệt và đã đến ngày tăng ca. Hãy báo bộ phận nhân sự để hủy.");
        }
        cancel(request, username, null);
    }

    // Duyệt

    @Transactional
    public void decideAsManager(Long accountId, Long requestId, LeaveDecisionDTO dto, String username) {
        teamAccess.requireManagedDepartments(accountId);
        OvertimeRequest request = findForUpdate(requestId);
        try {
            teamAccess.requireManagedEmployee(accountId, request.getEmployeeId(), SelfAccess.DENIED);
        } catch (NotFoundException e) {
            // Đơn của phòng khác phải trông như đơn không tồn tại
            throw notFound();
        }
        decide(request, dto, username);
    }

    /** Quyền nhân sự được kiểm tra trong SecurityConfig. */
    @Transactional
    public void decideAsHr(Long ownEmployeeId, Long requestId, LeaveDecisionDTO dto, String username) {
        OvertimeRequest request = findForUpdate(requestId);
        if (request.getEmployeeId().equals(ownEmployeeId)) {
            throw new ForbiddenException("Bạn không thể tự duyệt đơn của chính mình");
        }
        decide(request, dto, username);
    }

    @Transactional
    public void cancelAsHr(Long requestId, String note, String username) {
        OvertimeRequest request = findForUpdate(requestId);
        cancel(request, username, note.trim());
        notifyOwner(request, "đã bị nhân sự hủy");
    }

    private void decide(OvertimeRequest request, LeaveDecisionDTO dto, String username) {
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
        YearMonth month = lockMonth(request);
        Employee employee = employeeRepo.findById(request.getEmployeeId()).orElseThrow();
        requireEmployed(employee, request.getWorkDate());
        close(request, LeaveStatus.APPROVED, username, note);
        updateDay(request, month, day -> {
            overtime.apply(day, request.getHours(), attendance.getSchedule(), isHoliday(day.getWorkDate()));
            // Mỗi ngày chỉ giữ một lý do kiểm tra: lý do về tăng ca vừa hết thì xét tiếp đơn nghỉ phép
            if (day.getIssue() == null && day.getEditedBy() == null && day.getSource() != DaySource.MANUAL
                    && LeaveAttendance.covers(leave.approvedIn(month), day)) {
                LeaveAttendance.apply(day);
            }
        });
        notifyOwner(request, "đã được duyệt");
        audit.record(AuditAction.OVERTIME_APPROVED, employee.getId(), AuditService.nameOf(employee), "Tăng ca " + describe(request));
    }

    private void cancel(OvertimeRequest request, String username, String note) {
        if (!ACTIVE.contains(request.getStatus())) {
            throw new BadRequestException("Đơn này đã bị từ chối hoặc đã hủy");
        }
        if (request.getStatus() == LeaveStatus.APPROVED) {
            YearMonth month = lockMonth(request);
            updateDay(request, month, day -> overtime.remove(day, attendance.getSchedule(), isHoliday(day.getWorkDate())));
            audit.record(AuditAction.OVERTIME_CANCELLED, request.getEmployeeId(),
                    AuditService.nameOf(employeeRepo.findById(request.getEmployeeId()).orElseThrow()),
                    "Hủy đơn tăng ca đã duyệt " + describe(request));
        }
        close(request, LeaveStatus.CANCELLED, username, note);
    }

    private void notifyOwner(OvertimeRequest request, String result) {
        events.publishEvent(new Notice(request.getEmployeeId(), "Đơn tăng ca " + result,
                "Đơn tăng ca " + describe(request) + " của bạn " + result + ".", "/tang-ca-cua-toi"));
    }

    private void close(OvertimeRequest request, LeaveStatus status, String username, String note) {
        request.setStatus(status);
        request.setDecidedBy(username);
        request.setDecidedAt(Instant.now());
        request.setDecisionNote(note);
    }

    /** Ngày chưa có chấm công thì thôi, đơn được ghép vào lúc nhập. */
    private void updateDay(OvertimeRequest request, YearMonth month, Consumer<AttendanceDay> change) {
        dayRepo.findByEmployeeIdAndWorkDate(request.getEmployeeId(), request.getWorkDate()).ifPresent(day -> {
            change.accept(day);
            attendance.refreshTotals(month, Set.of(request.getEmployeeId()));
        });
    }

    /** Tháng chỉ có số tổng thì không ghép đơn vào được. */
    private YearMonth lockMonth(OvertimeRequest request) {
        YearMonth month = YearMonth.from(request.getWorkDate());
        payrollMonths.lockOpenMonth(month.toString());
        attendance.requireDays(month);
        return month;
    }

    // Hiển thị

    /** Các đơn phải cùng một năm. */
    private List<OvertimeRequestDTO> toDTOs(List<OvertimeRequest> requests) {
        if (requests.isEmpty()) return List.of();
        int year = requests.get(0).getWorkDate().getYear();
        Set<Long> ids = requests.stream().map(OvertimeRequest::getEmployeeId).collect(Collectors.toSet());
        Map<Long, String> names = employeeRepo.findAllById(ids).stream().collect(Collectors.toMap(Employee::getId, Employee::getName));
        Map<String, AttendanceDay> days = dayRepo.findByEmployeeIdInAndWorkDateIn(ids,
                        requests.stream().map(OvertimeRequest::getWorkDate).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(d -> key(d.getEmployeeId(), d.getWorkDate()), Function.identity()));
        Set<LocalDate> holidayDates = holidays.datesBetween(firstDay(year), lastDay(year));
        WorkSchedule schedule = attendance.getSchedule();
        Map<Long, Map<LocalDate, Double>> used = usedHours(requests, year);
        return requests.stream().map(r -> {
            boolean dayOff = !schedule.isWorkingDay(r.getWorkDate()) || holidayDates.contains(r.getWorkDate());
            return OvertimeRequestDTO.from(r, names.get(r.getEmployeeId()),
                    counted(r, days.get(key(r.getEmployeeId(), r.getWorkDate())), schedule),
                    r.getStatus() == LeaveStatus.PENDING ? warnings(r, used.getOrDefault(r.getEmployeeId(), Map.of()), dayOff) : List.of());
        }).toList();
    }

    private static Double counted(OvertimeRequest request, AttendanceDay day, WorkSchedule schedule) {
        if (request.getStatus() != LeaveStatus.APPROVED || day == null || day.getIssue() != null) return null;
        // Ngày nghỉ trong tuần không có giờ tăng ca là đã được trả bằng một ngày công
        return day.getOvertimeHours() == 0 && !schedule.isWorkingDay(day.getWorkDate()) ? null : day.getOvertimeHours();
    }

    /**
     * Giờ tăng ca theo ngày trong năm của những người có đơn chờ duyệt: số đã duyệt hoặc số đã ghi trong chấm công, lấy số lớn hơn.
     */
    private Map<Long, Map<LocalDate, Double>> usedHours(List<OvertimeRequest> requests, int year) {
        Set<Long> ids = requests.stream().filter(r -> r.getStatus() == LeaveStatus.PENDING)
                .map(OvertimeRequest::getEmployeeId).collect(Collectors.toSet());
        if (ids.isEmpty()) return Map.of();
        Map<Long, Map<LocalDate, Double>> used = new HashMap<>();
        requestRepo.findByEmployeeIdInAndWorkDateBetweenOrderByIdDesc(ids, firstDay(year), lastDay(year)).stream()
                .filter(r -> r.getStatus() == LeaveStatus.APPROVED)
                .forEach(r -> used.computeIfAbsent(r.getEmployeeId(), id -> new HashMap<>()).merge(r.getWorkDate(), r.getHours(), Math::max));
        dayRepo.findByEmployeeIdInAndWorkDateBetweenAndOvertimeHoursGreaterThan(ids, firstDay(year), lastDay(year), 0.0)
                .forEach(d -> used.computeIfAbsent(d.getEmployeeId(), id -> new HashMap<>()).merge(d.getWorkDate(), d.getOvertimeHours(), Math::max));
        return used;
    }

    private static List<String> warnings(OvertimeRequest request, Map<LocalDate, Double> used, boolean dayOff) {
        LocalDate date = request.getWorkDate();
        List<String> warnings = new ArrayList<>();
        int maxDay = dayOff ? MAX_DAY_OFF : MAX_WORKING_DAY;
        if (request.getHours() > maxDay) {
            warnings.add(number(request.getHours()) + " giờ trong một ngày" + (dayOff ? " nghỉ" : " làm việc") + ", luật cho tối đa " + maxDay + " giờ");
        }
        double month = totalWith(request, used, d -> YearMonth.from(d).equals(YearMonth.from(date)));
        if (month > MAX_MONTH) {
            warnings.add("Tháng " + date.getMonthValue() + "/" + date.getYear() + " sẽ có " + number(month) + " giờ tăng ca, luật cho tối đa " + MAX_MONTH + " giờ");
        }
        double year = totalWith(request, used, d -> true);
        if (year > MAX_YEAR) {
            warnings.add("Năm " + date.getYear() + " sẽ có " + number(year) + " giờ tăng ca, luật cho tối đa " + MAX_YEAR
                    + " giờ (300 giờ với một số ngành)");
        }
        return warnings;
    }

    private static double totalWith(OvertimeRequest request, Map<LocalDate, Double> used, Predicate<LocalDate> in) {
        return Math.max(request.getHours(), used.getOrDefault(request.getWorkDate(), 0.0)) + used.entrySet().stream()
                .filter(e -> in.test(e.getKey()) && !e.getKey().equals(request.getWorkDate()))
                .mapToDouble(Map.Entry::getValue).sum();
    }

    private static String key(Long employeeId, LocalDate date) {
        return employeeId + "|" + date;
    }

    private boolean isDayOff(LocalDate date) {
        return !attendance.getSchedule().isWorkingDay(date) || isHoliday(date);
    }

    private boolean isHoliday(LocalDate date) {
        return holidays.datesIn(YearMonth.from(date)).contains(date);
    }

    private static void requireEmployed(Employee employee, LocalDate date) {
        if (!employee.isEmployedOn(date)) {
            throw new BadRequestException("Ngày này nằm ngoài thời gian làm việc ở công ty của " + employee.getName());
        }
    }

    private OvertimeRequest findForUpdate(Long id) {
        return requestRepo.findForUpdate(id).orElseThrow(OvertimeService::notFound);
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Không tìm thấy đơn tăng ca này");
    }

    private static String describe(OvertimeRequest r) {
        return "ngày " + PayrollText.date(r.getWorkDate()) + ", tối đa " + number(r.getHours()) + " giờ";
    }

    private static String number(double hours) {
        return PayrollText.number(BigDecimal.valueOf(hours));
    }

    private static LocalDate today() {
        return LocalDate.now(PayrollText.ZONE);
    }

    private static LocalDate firstDay(int year) {
        if (year < 2000 || year > 2100) {
            throw new BadRequestException("Năm phải từ 2000 đến 2100");
        }
        return LocalDate.of(year, 1, 1);
    }

    private static LocalDate lastDay(int year) {
        return LocalDate.of(year, 12, 31);
    }
}
