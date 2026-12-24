package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.HolidayDTO;
import com.example.Employee_management_system.entity.Holiday;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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

    // Ngày Văn hóa Việt Nam: nghỉ hưởng nguyên lương từ năm 2026, theo khoản 1 Điều 2 Nghị quyết 28/2026/QH16
    private static final MonthDay CULTURE_DAY = MonthDay.of(11, 24);
    private static final int CULTURE_DAY_FROM_YEAR = 2026;

    /**
     * Các ngày lễ không đổi theo dương lịch. Tết Nguyên đán và Giỗ Tổ theo âm lịch, còn ngày nghỉ thứ hai
     * của Quốc khánh do Nhà nước công bố hằng năm, nên người dùng phải tự nhập.
     */
    private static final List<MonthDay> FIXED_DAYS = List.of(
            MonthDay.of(1, 1), MonthDay.of(4, 30), MonthDay.of(5, 1), MonthDay.of(9, 2), CULTURE_DAY);

    private final HolidayRepository holidayRepo;
    private final PayrollMonthService payrollMonths;

    public List<Holiday> getByYear(int year) {
        checkYear(year);
        return holidayRepo.findByDateBetweenOrderByDateAsc(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    /** Các ngày lễ trong một tháng, dùng khi xét đơn nghỉ phép và tính hệ số tăng ca. */
    public Set<LocalDate> datesIn(YearMonth month) {
        return holidayRepo.findByDateBetweenOrderByDateAsc(month.atDay(1), month.atEndOfMonth()).stream()
                .map(Holiday::getDate)
                .collect(Collectors.toSet());
    }

    @Transactional
    public Holiday create(HolidayDTO dto) {
        return save(new Holiday(), dto.getDate(), dto.getName());
    }

    @Transactional
    public Holiday update(Long id, HolidayDTO dto) {
        return save(findForUpdate(id), dto.getDate(), dto.getName());
    }

    @Transactional
    public void delete(Long id) {
        Holiday holiday = findForUpdate(id);
        payrollMonths.lockOpenMonth(monthOf(holiday.getDate()));
        holidayRepo.delete(holiday);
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
        for (MonthDay day : FIXED_DAYS) {
            // Năm trước có thể bị nhập nhầm ngày này
            if (day.equals(CULTURE_DAY) && year < CULTURE_DAY_FROM_YEAR) {
                continue;
            }
            Optional<Holiday> source = holidayRepo.findByDate(day.atYear(year - 1));
            if (source.isEmpty()) {
                continue;
            }
            hasSource = true;
            if (holidayRepo.findByDate(day.atYear(year)).isEmpty()) {
                added.add(save(new Holiday(), day.atYear(year), source.get().getName()));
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

    private Holiday save(Holiday holiday, LocalDate date, String name) {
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
        return holidayRepo.save(holiday);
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
