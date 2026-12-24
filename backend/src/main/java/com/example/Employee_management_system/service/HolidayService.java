package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.HolidayDTO;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.Holiday;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.HolidayRepository;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Ngày lễ quyết định hệ số tăng ca, nên mọi thay đổi phải khóa tháng của ngày đó
 * và bị từ chối khi tháng đã chốt lương.
 */
@Service
@RequiredArgsConstructor
public class HolidayService {

    // Chặn năm gõ nhầm, ví dụ 0026
    private static final int MIN_YEAR = 2000;
    private static final int MAX_YEAR = 2100;

    /** fromYear: năm đầu tiên được nghỉ, để ngày nhập nhầm ở năm trước đó không bị chép tiếp */
    private record FixedDay(MonthDay day, int fromYear) {}

    /**
     * Các ngày lễ không đổi theo dương lịch. Tết Nguyên đán và Giỗ Tổ theo âm lịch, còn ngày nghỉ thứ hai
     * của Quốc khánh do Nhà nước công bố hằng năm, nên người dùng phải tự nhập.
     */
    private static final List<FixedDay> FIXED_DAYS = List.of(
            new FixedDay(MonthDay.of(1, 1), MIN_YEAR),
            new FixedDay(MonthDay.of(4, 30), MIN_YEAR),
            new FixedDay(MonthDay.of(5, 1), MIN_YEAR),
            // Ngày Thương binh - Liệt sĩ: khoản 8 Điều 1 Luật 52/2026/QH16, hiệu lực 01/3/2027
            new FixedDay(MonthDay.of(7, 27), 2027),
            new FixedDay(MonthDay.of(9, 2), MIN_YEAR),
            // Ngày Văn hóa Việt Nam: khoản 1 Điều 2 Nghị quyết 28/2026/QH16, hiệu lực 01/7/2026
            new FixedDay(MonthDay.of(11, 24), 2026));

    private final HolidayRepository holidayRepo;
    private final PayrollMonthService payrollMonths;
    private final AuditService audit;

    public List<Holiday> getByYear(int year) {
        checkYear(year);
        return holidayRepo.findByDateBetweenOrderByDateAsc(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    /** Các ngày lễ trong một tháng, dùng khi xét đơn nghỉ phép và tính hệ số tăng ca. */
    public Set<LocalDate> datesIn(YearMonth month) {
        return namesIn(month).keySet();
    }

    /** Các ngày lễ trong một tháng, gồm cả ngày nghỉ bù. */
    public List<Holiday> getIn(YearMonth month) {
        return holidayRepo.findByDateBetweenOrderByDateAsc(month.atDay(1), month.atEndOfMonth());
    }

    public Set<LocalDate> datesBetween(LocalDate from, LocalDate to) {
        return holidayRepo.findByDateBetweenOrderByDateAsc(from, to).stream().map(Holiday::getDate).collect(Collectors.toSet());
    }

    /** Ngày lễ và tên trong một tháng, xếp theo ngày. */
    public NavigableMap<LocalDate, String> namesIn(YearMonth month) {
        NavigableMap<LocalDate, String> names = new TreeMap<>();
        getIn(month).forEach(h -> names.put(h.getDate(), h.getName()));
        return names;
    }

    @Transactional
    public Holiday create(HolidayDTO dto) {
        Holiday saved = save(new Holiday(), dto.getDate(), dto.getName(), dto.isCompensatory());
        record(AuditAction.HOLIDAY_ADDED, saved, describe(saved));
        return saved;
    }

    @Transactional
    public Holiday update(Long id, HolidayDTO dto) {
        Holiday holiday = findForUpdate(id);
        String before = describe(holiday);
        Holiday saved = save(holiday, dto.getDate(), dto.getName(), dto.isCompensatory());
        if (!before.equals(describe(saved))) {
            record(AuditAction.HOLIDAY_CHANGED, saved, AuditService.change(before, describe(saved)));
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Holiday holiday = findForUpdate(id);
        payrollMonths.lockOpenMonth(monthOf(holiday.getDate()));
        holidayRepo.delete(holiday);
        record(AuditAction.HOLIDAY_DELETED, holiday, describe(holiday));
    }

    /**
     * Chép các ngày trong FIXED_DAYS từ năm trước, bỏ qua ngày đã có. Vướng một tháng đã chốt thì không chép ngày nào.
     *
     * @return các ngày vừa thêm
     */
    @Transactional
    public List<Holiday> copyFixedDays(int year) {
        checkYear(year);
        List<Holiday> added = new ArrayList<>();
        boolean hasSource = false;
        for (FixedDay fixed : FIXED_DAYS) {
            if (year < fixed.fromYear()) {
                continue;
            }
            LocalDate date = fixed.day().atYear(year);
            Optional<Holiday> source = holidayRepo.findByDate(date.minusYears(1));
            if (source.isEmpty()) {
                continue;
            }
            hasSource = true;
            if (holidayRepo.findByDate(date).isEmpty()) {
                Holiday saved = save(new Holiday(), date, source.get().getName(), false);
                record(AuditAction.HOLIDAY_ADDED, saved, describe(saved));
                added.add(saved);
            }
        }
        if (!hasSource) {
            throw new BadRequestException("Năm " + (year - 1) + " chưa có ngày lễ cố định nào để chép");
        }
        if (added.isEmpty()) {
            throw new BadRequestException("Năm " + year + " đã có đủ các ngày lễ cố định của năm " + (year - 1));
        }
        return added;
    }

    private Holiday save(Holiday holiday, LocalDate date, String name, boolean compensatory) {
        checkYear(date.getYear());
        // Khóa cả tháng cũ lẫn tháng mới, luôn từ tháng nhỏ đến tháng lớn để hai người sửa cùng lúc không chờ lẫn nhau
        Set<String> months = new TreeSet<>(Set.of(monthOf(date)));
        if (holiday.getDate() != null) {
            months.add(monthOf(holiday.getDate()));
        }
        months.forEach(payrollMonths::lockOpenMonth);

        holidayRepo.findByDate(date)
                .filter(other -> !other.getId().equals(holiday.getId()))
                .ifPresent(other -> {
                    throw new BadRequestException("Ngày này đã có trong danh sách: " + other.getName());
                });
        holiday.setDate(date);
        holiday.setName(name.trim());
        holiday.setCompensatory(compensatory);
        return holidayRepo.save(holiday);
    }

    private void record(AuditAction action, Holiday holiday, String description) {
        audit.record(action, holiday.getId(), holiday.getName(), description);
    }

    private static String describe(Holiday holiday) {
        return holiday.getName() + ", ngày " + PayrollText.date(holiday.getDate()) + (holiday.isCompensatory() ? " (nghỉ bù)" : "");
    }

    // Khóa dòng để tháng cũ đọc được ở đây không bị người khác đổi trước khi kiểm tra
    private Holiday findForUpdate(Long id) {
        return holidayRepo.findForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy ngày lễ!"));
    }

    private static String monthOf(LocalDate date) {
        return YearMonth.from(date).toString();
    }

    private static void checkYear(int year) {
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new BadRequestException("Năm phải từ " + MIN_YEAR + " đến " + MAX_YEAR);
        }
    }
}
