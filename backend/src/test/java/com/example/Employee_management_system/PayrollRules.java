package com.example.Employee_management_system;

import com.example.Employee_management_system.entity.PayrollSetting;
import com.example.Employee_management_system.repository.PayrollSettingRepository;

import java.math.BigDecimal;

/** Đổi cấu hình lương cho cả lớp test, vì các lớp dùng chung database. */
final class PayrollRules {

    private static final String FIRST = "2000-01";

    private PayrollRules() {
    }

    /** Chỉ còn mức ban đầu: tăng ca theo đơn giá, không có bảo hiểm và thuế, như các tháng đã trả trước V19. */
    static void useOld(PayrollSettingRepository settings) {
        settings.deleteAll(settings.findAll().stream().filter(s -> !s.getEffectiveMonth().equals(FIRST)).toList());
        settings.save(settings.findByEffectiveMonth(FIRST).orElseThrow().toBuilder().standardWorkDays(new BigDecimal(26))
                .overtimeRate(new BigDecimal(50_000)).absentPenalty(BigDecimal.ZERO).travelAllowance(new BigDecimal(500_000)).build());
    }

    /** Như một database mới: mức ban đầu, rồi cách tính mới từ 7/2026. */
    static void useNew(PayrollSettingRepository settings) {
        useOld(settings);
        settings.save(statutory("2026-07"));
    }

    static PayrollSetting statutory(String month) {
        return PayrollSetting.builder().effectiveMonth(month).standardWorkDays(new BigDecimal(26)).travelAllowance(new BigDecimal(500_000))
                .weekdayOvertimePercent(new BigDecimal(150)).restDayOvertimePercent(new BigDecimal(200)).holidayOvertimePercent(new BigDecimal(300))
                .insuranceCeiling(new BigDecimal(50_600_000)).unemploymentCeiling(new BigDecimal(106_200_000))
                .personalDeduction(new BigDecimal(15_500_000)).dependentDeduction(new BigDecimal(6_200_000)).build();
    }
}
