package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.ContractTerms;
import com.example.Employee_management_system.dto.PayInput;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.mail.Notice;
import com.example.Employee_management_system.repository.AttendanceDayRepository;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import com.example.Employee_management_system.repository.WorkScheduleRepository;
import com.example.Employee_management_system.util.PayCalculator;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class SalaryService {

    private final AttendanceMonthlyRepository attendanceRepo;
    private final AttendanceDayRepository dayRepo;
    private final SalaryMonthlyRepository salaryRepo;
    private final BaseSalaryService baseSalaryService;
    private final PayrollMonthService payrollMonths;
    private final PayrollSettingService payrollSettings;
    private final PayItemService payItems;
    private final ContractService contractService;
    private final DependentService dependentService;
    private final HolidayService holidayService;
    private final WorkScheduleRepository scheduleRepo;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    // Lỗi giữa chừng thì hoàn tác toàn bộ, không làm mất bảng lương cũ của tháng
    @Transactional
    public void calculateSalaryMonthly(String month) {
        PayrollMonth row = payrollMonths.lockOpenMonth(month);
        List<SalaryMonthly> salaries = compute(month, workingDaysOf(row));
        if (salaries.isEmpty()) {
            throw new RuntimeException("Không có dữ liệu chấm công của tháng " + month);
        }
        List<SalaryMonthly> old = salaryRepo.findByMonth(month);
        salaryRepo.deleteByMonth(month);
        salaryRepo.saveAll(salaries);
        audit.record(AuditAction.PAYROLL_CALCULATED, month, "Bảng lương " + AuditService.month(month),
                old.isEmpty() ? describe(salaries) : AuditService.change(describe(old), describe(salaries)));
    }

    /**
     * Chốt xong thì không tính lại lương hay tải lại chấm công được nữa.
     *
     * @param expectedTotal tổng quỹ lương người dùng nhìn thấy khi bấm chốt
     */
    @Transactional
    public PayrollMonth close(String month, BigDecimal expectedTotal, String username) {
        PayrollMonth row = payrollMonths.lockOpenMonth(month);
        YearMonth range = YearMonth.parse(month);
        long unchecked = dayRepo.countByWorkDateBetweenAndIssueNotNull(range.atDay(1), range.atEndOfMonth());
        if (unchecked > 0) {
            throw new BadRequestException("Còn " + unchecked + " ngày công cần kiểm tra ở trang Chấm công trước khi chốt lương");
        }
        List<String> outside = dayRepo.findNamesPaidOutsideEmployment(range.atDay(1), range.atEndOfMonth());
        if (!outside.isEmpty()) {
            throw new BadRequestException("Có ngày công trước ngày vào làm hoặc sau ngày nghỉ việc của " + PayrollText.names(outside)
                    + ". Hãy xóa các ngày đó ở trang Chấm công rồi tính lại lương.");
        }
        List<SalaryMonthly> saved = salaryRepo.findByMonth(month);
        if (saved.isEmpty()) {
            throw new BadRequestException("Chưa tính lương tháng " + month);
        }
        BigDecimal total = saved.stream().map(SalaryMonthly::getFinalSalary).reduce(BigDecimal.ZERO, BigDecimal::add);
        // Trình duyệt cộng bằng số thực nên có thể lệch vài phần của một đồng
        if (expectedTotal.compareTo(total.subtract(BigDecimal.ONE)) <= 0
                || expectedTotal.compareTo(total.add(BigDecimal.ONE)) >= 0) {
            throw new BadRequestException("Bảng lương vừa được người khác tính lại. Hãy xem lại số liệu rồi chốt.");
        }
        payrollSettings.lock();
        String workingDays = workingDaysOf(row);
        if (!sameAmounts(saved, compute(month, workingDays))) {
            throw new BadRequestException(
                    "Chấm công, lương cơ bản, phụ cấp, hợp đồng, ngày lễ hoặc cấu hình lương đã thay đổi sau lần tính gần nhất. "
                            + "Hãy tính lại lương trước khi chốt.");
        }
        row.setWorkingDays(workingDays);
        row.setClosedBy(username);
        row.setClosedAt(Instant.now());
        audit.record(AuditAction.PAYROLL_CLOSED, month, "Bảng lương " + AuditService.month(month), describe(saved));
        events.publishEvent(new Notice(saved.stream().map(SalaryMonthly::getEmployeeId).toList(),
                "Phiếu lương " + AuditService.month(month), "Lương " + AuditService.month(month) + " của bạn đã được chốt.", "/toi"));
        return row;
    }

    // Mô tả trong nhật ký
    private static String describe(List<SalaryMonthly> salaries) {
        return salaries.size() + " người, tổng " + AuditService.money(
                salaries.stream().map(SalaryMonthly::getFinalSalary).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private boolean sameAmounts(List<SalaryMonthly> saved, List<SalaryMonthly> computed) {
        Map<Long, SalaryMonthly> byEmployee = computed.stream()
                .collect(Collectors.toMap(SalaryMonthly::getEmployeeId, Function.identity()));
        return saved.size() == computed.size() && saved.stream().allMatch(old -> {
            SalaryMonthly now = byEmployee.get(old.getEmployeeId());
            return now != null
                    && old.getBaseSalary().compareTo(now.getBaseSalary()) == 0
                    && old.getFinalSalary().compareTo(now.getFinalSalary()) == 0
                    && same(old.getLines(), now.getLines(), SalaryLine::isSameAs)
                    && same(old.getEmployerCosts(), now.getEmployerCosts(), EmployerCost::isSameAs);
        });
    }

    private static <T> boolean same(List<T> a, List<T> b, BiPredicate<T, T> same) {
        return a.size() == b.size() && IntStream.range(0, a.size()).allMatch(i -> same.test(a.get(i), b.get(i)));
    }

    /** workingDays: các thứ làm việc, xem WorkSchedule */
    private List<SalaryMonthly> compute(String month, String workingDays) {
        YearMonth range = YearMonth.parse(month);
        // Mức lương, cấu hình và các khoản của đúng tháng đang tính, để tính lại tháng cũ vẫn ra số cũ
        PayrollSetting setting = payrollSettings.settingFor(month);
        Map<Long, BigDecimal> baseSalaries = baseSalaryService.amountsFor(month);
        Map<Long, List<PayItem>> items = payItems.itemsFor(month);
        Map<Long, ContractTerms> contracts = contractService.termsFor(range);
        Map<Long, Long> dependents = dependentService.countsFor(month);
        // Ngày nghỉ bù có trong danh sách ngày lễ nhưng tăng ca tính như ngày nghỉ
        Map<LocalDate, Boolean> compensatory = holidayService.getIn(range).stream()
                .collect(Collectors.toMap(Holiday::getDate, Holiday::isCompensatory));
        Map<Long, List<AttendanceDay>> overtimeDays = dayRepo.findByWorkDateBetween(range.atDay(1), range.atEndOfMonth()).stream()
                .filter(day -> day.getOvertimeHours() > 0)
                .collect(Collectors.groupingBy(AttendanceDay::getEmployeeId));

        List<SalaryMonthly> salaries = new ArrayList<>();
        for (AttendanceMonthly att : attendanceRepo.findByMonth(month)) {
            Long id = att.getEmployeeId();
            int paidRestDays = 0;
            BigDecimal restDayHours = BigDecimal.ZERO;
            BigDecimal holidayHours = BigDecimal.ZERO;
            if (setting.isStatutory()) {
                for (AttendanceDay day : overtimeDays.getOrDefault(id, List.of())) {
                    boolean workingDay = WorkSchedule.isWorkingDay(workingDays, day.getWorkDate());
                    BigDecimal hours = BigDecimal.valueOf(day.getOvertimeHours());
                    if (Boolean.FALSE.equals(compensatory.get(day.getWorkDate()))) {
                        holidayHours = holidayHours.add(hours);
                    } else if (!workingDay || compensatory.containsKey(day.getWorkDate())) {
                        restDayHours = restDayHours.add(hours);
                    }
                    // Lương tháng không gồm ngày nghỉ trong tuần, nên ngày này chỉ được trả theo giờ. Ngày nghỉ không có
                    // giờ tăng ca là đi làm bù, vẫn tính một ngày công
                    if (!workingDay && day.getStatus() == AttendanceStatus.WORK) paidRestDays++;
                }
            }
            ContractTerms contract = contracts.getOrDefault(id, ContractTerms.ordinary(range));
            salaries.add(PayCalculator.compute(new PayInput(att, baseSalaries.get(id), setting, items.getOrDefault(id, List.of()),
                    paidRestDays, restDayHours, holidayHours,
                    countWorkingDays(workingDays, range.atDay(1), range),
                    contract.insuredFrom() == null ? 0 : countWorkingDays(workingDays, contract.insuredFrom(), range),
                    contract.flatTax(), dependents.getOrDefault(id, 0L))));
        }
        return salaries;
    }

    private static int countWorkingDays(String workingDays, LocalDate from, YearMonth month) {
        return (int) from.datesUntil(month.atEndOfMonth().plusDays(1)).filter(date -> WorkSchedule.isWorkingDay(workingDays, date)).count();
    }

    /** Tháng đã từng chốt thì dùng lịch làm việc lúc chốt, để tính lại vẫn ra đúng số đã trả. */
    private String workingDaysOf(PayrollMonth month) {
        return month.getWorkingDays() != null ? month.getWorkingDays()
                : scheduleRepo.findById(WorkSchedule.ID).orElseThrow().getWorkingDays();
    }

    public List<SalaryMonthly> getSalaryByMonth(String month) {
        return salaryRepo.findByMonth(month);
    }

    /** Các khoản công ty đóng thêm theo mã nhân viên, chỉ dành cho nhân sự. */
    public Map<Long, List<EmployerCost>> getEmployerCosts(String month) {
        return salaryRepo.findByMonth(month).stream()
                .collect(Collectors.toMap(SalaryMonthly::getEmployeeId, SalaryMonthly::getEmployerCosts));
    }

    public List<SalaryMonthly> getSalaryByEmployee(Long employeeId) {
        return salaryRepo.findByEmployeeIdOrderByMonthDesc(employeeId);
    }
}
