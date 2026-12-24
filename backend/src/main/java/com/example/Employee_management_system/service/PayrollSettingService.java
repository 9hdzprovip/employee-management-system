package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.PayrollSettingDTO;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.PayrollSetting;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.repository.PayrollSettingRepository;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class PayrollSettingService {

    private static final String NO_WAY_BACK = "Các tháng này đã tính tăng ca theo hệ số, có trừ bảo hiểm và thuế, "
            + "nên không quay lại cách tính cũ được. Hãy sửa các con số nếu cần.";

    private final PayrollSettingRepository settingRepo;
    private final PayrollMonthRepository payrollMonthRepo;
    private final AuditService audit;

    public List<PayrollSetting> getHistory() {
        return settingRepo.findAllByOrderByEffectiveMonthAsc();
    }

    /** Cấu hình áp dụng cho một tháng. Tháng trước dòng đầu tiên thì dùng dòng đầu tiên. */
    public PayrollSetting settingFor(String month) {
        List<PayrollSetting> oldestFirst = getHistory();
        PayrollSetting current = oldestFirst.get(0);
        for (PayrollSetting level : oldestFirst) {
            // Tháng dạng yyyy-MM nên so sánh chuỗi cũng là so sánh thời gian
            if (level.getEffectiveMonth().compareTo(month) <= 0) {
                current = level;
            }
        }
        return current;
    }

    /**
     * Giữ cấu hình không đổi đến hết transaction. Chốt lương và đổi cấu hình đều gọi trước khi đọc,
     * nếu không một tháng có thể được chốt đúng lúc cấu hình của nó đang bị đổi.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lock() {
        settingRepo.findAllForUpdate();
    }

    /** Thêm mức mới, hoặc sửa mức đã có của đúng tháng đó. Bảng lương đã tính không tự đổi theo. */
    @Transactional
    public PayrollSetting save(PayrollSettingDTO dto) {
        lock();
        if (dto.getEffectiveMonth().compareTo(firstMonth()) < 0) {
            throw new BadRequestException("Tháng áp dụng không được trước " + firstMonth()
                    + ", vì mức ban đầu đã áp dụng cho mọi tháng trước đó");
        }
        boolean oldRules = dto.getOvertimeRate() != null;
        Map<String, PayrollSetting> closedBefore = settingsOfClosedMonths();
        PayrollSetting level = settingRepo.findByEffectiveMonth(dto.getEffectiveMonth())
                .orElseGet(() -> PayrollSetting.builder().effectiveMonth(dto.getEffectiveMonth()).build());
        PayrollSetting before = level.getId() == null ? null : level.toBuilder().build();
        if (oldRules && before != null && before.isStatutory()) {
            throw new BadRequestException(NO_WAY_BACK);
        }
        level.setStandardWorkDays(dto.getStandardWorkDays());
        level.setOvertimeRate(dto.getOvertimeRate());
        level.setTravelAllowance(dto.getTravelAllowance());
        level.setWeekdayOvertimePercent(dto.getWeekdayOvertimePercent());
        level.setRestDayOvertimePercent(dto.getRestDayOvertimePercent());
        level.setHolidayOvertimePercent(dto.getHolidayOvertimePercent());
        level.setInsuranceCeiling(dto.getInsuranceCeiling());
        level.setUnemploymentCeiling(dto.getUnemploymentCeiling());
        level.setPersonalDeduction(dto.getPersonalDeduction());
        level.setDependentDeduction(dto.getDependentDeduction());
        PayrollSetting saved = settingRepo.saveAndFlush(level);
        requireOldRulesFirst();
        requireClosedMonthsUnchanged(closedBefore);
        if (before == null) {
            record(AuditAction.PAYROLL_SETTING_ADDED, saved, describe(null, saved));
        } else if (!before.hasSameValues(saved)) {
            record(AuditAction.PAYROLL_SETTING_CHANGED, saved, describe(before, saved));
        }
        return saved;
    }

    @Transactional
    public void delete(String effectiveMonth) {
        lock();
        PayrollSetting level = settingRepo.findByEffectiveMonth(effectiveMonth)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy mức cấu hình này!"));
        if (effectiveMonth.equals(firstMonth())) {
            throw new BadRequestException("Không xóa được mức ban đầu, vì các tháng cũ cần nó để tính lương");
        }
        // Quay về mức còn tiền phạt thì các tháng sau lại bị phạt
        PayrollSetting previous = getHistory().stream().filter(s -> s.getEffectiveMonth().compareTo(effectiveMonth) < 0)
                .reduce((older, newer) -> newer).orElseThrow();
        if (level.getAbsentPenalty().signum() == 0 && previous.getAbsentPenalty().signum() != 0) {
            throw new BadRequestException("Không xóa được mức này, vì từ tháng đó công ty không còn phạt tiền nghỉ không phép. Hãy sửa các con số khác nếu cần.");
        }
        if (level.isStatutory() && !previous.isStatutory()) {
            throw new BadRequestException(NO_WAY_BACK);
        }
        Map<String, PayrollSetting> closedBefore = settingsOfClosedMonths();
        settingRepo.delete(level);
        settingRepo.flush();
        requireClosedMonthsUnchanged(closedBefore);
        record(AuditAction.PAYROLL_SETTING_DELETED, level, describe(null, level));
    }

    private void record(AuditAction action, PayrollSetting level, String description) {
        String month = level.getEffectiveMonth();
        audit.record(action, month, month.equals(firstMonth()) ? "Mức ban đầu" : "Mức từ " + AuditService.month(month),
                description);
    }

    /** before là null thì ghi mọi con số, ngược lại chỉ ghi những con số đã đổi. */
    private static String describe(PayrollSetting before, PayrollSetting after) {
        List<String> parts = new ArrayList<>();
        describe(parts, "ngày công chuẩn", "", before, after, PayrollSetting::getStandardWorkDays);
        describe(parts, "tăng ca", " ₫/giờ", before, after, PayrollSetting::getOvertimeRate);
        describe(parts, "tăng ca ngày thường", "%", before, after, PayrollSetting::getWeekdayOvertimePercent);
        describe(parts, "tăng ca ngày nghỉ", "%", before, after, PayrollSetting::getRestDayOvertimePercent);
        describe(parts, "tăng ca ngày lễ", "%", before, after, PayrollSetting::getHolidayOvertimePercent);
        if (after.getAbsentPenalty().signum() != 0) describe(parts, "phạt nghỉ không phép", " ₫/ngày", before, after, PayrollSetting::getAbsentPenalty);
        describe(parts, "phụ cấp đi lại", " ₫/tháng", before, after, PayrollSetting::getTravelAllowance);
        describe(parts, "trần BHXH, BHYT", " ₫", before, after, PayrollSetting::getInsuranceCeiling);
        describe(parts, "trần BHTN", " ₫", before, after, PayrollSetting::getUnemploymentCeiling);
        describe(parts, "giảm trừ bản thân", " ₫", before, after, PayrollSetting::getPersonalDeduction);
        describe(parts, "giảm trừ người phụ thuộc", " ₫", before, after, PayrollSetting::getDependentDeduction);
        String text = String.join("; ", parts);
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }

    private static void describe(List<String> parts, String label, String unit, PayrollSetting before,
                                 PayrollSetting after, Function<PayrollSetting, BigDecimal> field) {
        // Mức cũ và mức mới không có cùng các con số
        if (field.apply(after) == null) return;
        String now = PayrollText.number(field.apply(after)) + unit;
        if (before == null || field.apply(before) == null) {
            parts.add(label + " " + now);
        } else if (field.apply(before).compareTo(field.apply(after)) != 0) {
            parts.add(label + " " + AuditService.change(PayrollText.number(field.apply(before)) + unit, now));
        }
    }

    /** Cách tính cũ chỉ dành cho các tháng trước khi có bảo hiểm và thuế, không xen vào giữa. */
    private void requireOldRulesFirst() {
        boolean statutory = false;
        for (PayrollSetting level : getHistory()) {
            if (statutory && !level.isStatutory()) {
                throw new BadRequestException(NO_WAY_BACK);
            }
            statutory = level.isStatutory();
        }
    }

    private String firstMonth() {
        return getHistory().get(0).getEffectiveMonth();
    }

    private Map<String, PayrollSetting> settingsOfClosedMonths() {
        Map<String, PayrollSetting> settings = new TreeMap<>();
        for (String month : payrollMonthRepo.findClosedMonths()) {
            // Bản sao, vì chính dòng này có thể sắp bị sửa
            settings.put(month, settingFor(month).toBuilder().build());
        }
        return settings;
    }

    // Nếu không, mở lại một tháng đã trả lương rồi tính lại sẽ ra số khác
    private void requireClosedMonthsUnchanged(Map<String, PayrollSetting> before) {
        before.forEach((month, setting) -> {
            if (!setting.hasSameValues(settingFor(month))) {
                throw new BadRequestException("Thay đổi này làm khác cấu hình lương của tháng " + month
                        + " đã chốt. Hãy chọn tháng áp dụng muộn hơn, hoặc mở lại tháng đó trước.");
            }
        });
    }
}
