package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.PayrollSettingDTO;
import com.example.Employee_management_system.entity.PayrollSetting;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.repository.PayrollSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class PayrollSettingService {

    private final PayrollSettingRepository settingRepo;
    private final PayrollMonthRepository payrollMonthRepo;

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
        Map<String, PayrollSetting> closedBefore = settingsOfClosedMonths();
        PayrollSetting level = settingRepo.findByEffectiveMonth(dto.getEffectiveMonth())
                .orElseGet(() -> PayrollSetting.builder().effectiveMonth(dto.getEffectiveMonth()).build());
        level.setStandardWorkDays(dto.getStandardWorkDays());
        level.setOvertimeRate(dto.getOvertimeRate());
        level.setAbsentPenalty(dto.getAbsentPenalty());
        level.setTravelAllowance(dto.getTravelAllowance());
        PayrollSetting saved = settingRepo.saveAndFlush(level);
        requireClosedMonthsUnchanged(closedBefore);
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
        Map<String, PayrollSetting> closedBefore = settingsOfClosedMonths();
        settingRepo.delete(level);
        settingRepo.flush();
        requireClosedMonthsUnchanged(closedBefore);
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
