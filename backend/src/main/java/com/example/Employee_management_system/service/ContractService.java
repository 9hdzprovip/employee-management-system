package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.ContractDTO;
import com.example.Employee_management_system.dto.ContractTerms;
import com.example.Employee_management_system.entity.Contract;
import com.example.Employee_management_system.entity.ContractType;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.ContractRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Chỉ lưu hồ sơ hợp đồng, không tự đổi trạng thái hay lương của nhân viên. */
@Service
@RequiredArgsConstructor
public class ContractService {

    // Bộ luật Lao động 45/2019/QH14, điểm b khoản 1 Điều 20: không quá 36 tháng kể từ thời điểm có hiệu lực
    private static final int MAX_FIXED_TERM_MONTHS = 36;
    // Khoản 1 Điều 25: mức cao nhất, dành cho người quản lý doanh nghiệp. Các mức 60 ngày, 30 ngày và 6 ngày
    // làm việc tùy theo công việc nên không chặn được ở đây.
    private static final int MAX_PROBATION_DAYS = 180;
    // Khoản 1 Điều 2 Luật Bảo hiểm xã hội 41/2024/QH15
    private static final int MIN_INSURED_MONTHS = 1;
    // Khoản 2 Điều 50 Nghị định 253/2026/NĐ-CP: hợp đồng ngắn hơn thì khấu trừ 10%
    private static final int MIN_PROGRESSIVE_TAX_MONTHS = 3;
    private static final int MAX_EXPIRING_DAYS = 365;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ContractRepository contractRepo;
    private final EmployeeRepository employeeRepo;
    private final ClosedMonthGuard closedMonths;
    private final PayrollSettingService payrollSettings;

    public List<Contract> getAll() {
        return contractRepo.findAllByOrderByStartDateDescIdDesc();
    }

    public List<Contract> getExpiring(int days) {
        return contractRepo.findExpiring(until(days));
    }

    public List<Contract> getTerminatedWithoutSuccessor(int days) {
        return contractRepo.findTerminatedWithoutSuccessor(until(days));
    }

    private LocalDate until(int days) {
        if (days < 0 || days > MAX_EXPIRING_DAYS) {
            throw new BadRequestException("Số ngày phải từ 0 đến " + MAX_EXPIRING_DAYS);
        }
        return LocalDate.now().plusDays(days);
    }

    /** Người không có hợp đồng nào trong tháng thì không có trong kết quả, và được tính như ContractTerms.ordinary. */
    public Map<Long, ContractTerms> termsFor(YearMonth month) {
        return contractRepo.findInForce(month.atDay(1), month.atEndOfMonth()).stream()
                .collect(Collectors.groupingBy(Contract::getEmployeeId,
                        Collectors.collectingAndThen(Collectors.toList(), contracts -> terms(contracts, month.atDay(1)))));
    }

    // contracts xếp theo ngày bắt đầu
    private static ContractTerms terms(List<Contract> contracts, LocalDate firstDay) {
        LocalDate insuredFrom = contracts.stream().filter(c -> lastsAtLeast(c, MIN_INSURED_MONTHS)).findFirst()
                .map(c -> c.getStartDate().isBefore(firstDay) ? firstDay : c.getStartDate()).orElse(null);
        return new ContractTerms(insuredFrom, contracts.stream().noneMatch(c -> lastsAtLeast(c, MIN_PROGRESSIVE_TAX_MONTHS)));
    }

    /** Hợp đồng lao động có thời hạn từ đủ số tháng này. Hợp đồng thử việc riêng không phải hợp đồng lao động. */
    private static boolean lastsAtLeast(Contract contract, int months) {
        return contract.getType() == ContractType.INDEFINITE || (contract.getType() == ContractType.FIXED_TERM
                && !contract.getEndDate().plusDays(1).isBefore(contract.getStartDate().plusMonths(months)));
    }

    @Transactional
    public Contract create(ContractDTO dto) {
        return save(new Contract(), dto);
    }

    @Transactional
    public Contract update(Long id, ContractDTO dto) {
        return save(find(id), dto);
    }

    @Transactional
    public void delete(Long id) {
        Contract contract = find(id);
        changeTerms(contract.getEmployeeId(), () -> {
            contractRepo.delete(contract);
            contractRepo.flush();
            return contract;
        });
    }

    private Contract save(Contract contract, ContractDTO dto) {
        checkTerm(dto);
        // Khóa hồ sơ nhân viên, để hai người thêm hợp đồng cùng lúc không tạo ra hai bản chồng nhau
        employeeRepo.findForUpdate(dto.getEmployeeId())
                .orElseThrow(() -> new BadRequestException("Nhân viên không tồn tại: " + dto.getEmployeeId()));
        String number = dto.getContractNumber().trim();
        contractRepo.findByContractNumberIgnoreCase(number)
                .filter(other -> !other.getId().equals(contract.getId()))
                .ifPresent(other -> {
                    throw new BadRequestException("Số hợp đồng đã tồn tại: " + other.getContractNumber());
                });
        contractRepo.findByEmployeeIdOrderByStartDateAsc(dto.getEmployeeId()).stream()
                .filter(other -> !other.getId().equals(contract.getId()) && overlaps(other, dto))
                .findFirst()
                .ifPresent(other -> {
                    throw new BadRequestException(overlapMessage(other, dto));
                });

        Supplier<Contract> change = () -> {
            contract.setEmployeeId(dto.getEmployeeId());
            contract.setContractNumber(number);
            contract.setType(dto.getType());
            contract.setStartDate(dto.getStartDate());
            contract.setEndDate(dto.getEndDate());
            contract.setTerminatedOn(dto.getTerminatedOn());
            contract.setNote(dto.getNote() == null || dto.getNote().isBlank() ? null : dto.getNote().trim());
            return contractRepo.saveAndFlush(contract);
        };
        Long previousOwner = contract.getEmployeeId();
        // Chuyển hợp đồng sang người khác thì cả hai người đều bị ảnh hưởng
        return previousOwner == null || previousOwner.equals(dto.getEmployeeId()) ? changeTerms(dto.getEmployeeId(), change)
                : changeTerms(previousOwner, () -> changeTerms(dto.getEmployeeId(), change));
    }

    /** Hợp đồng quyết định có đóng bảo hiểm không và cách tính thuế, nên không được làm đổi tháng đã chốt lương. */
    private Contract changeTerms(Long employeeId, Supplier<Contract> change) {
        return closedMonths.change(employeeId, "loại hợp đồng", month -> !payrollSettings.settingFor(month).isStatutory() ? "cách tính cũ"
                : termsFor(YearMonth.parse(month)).getOrDefault(employeeId, ContractTerms.ordinary(YearMonth.parse(month))), change);
    }

    private void checkTerm(ContractDTO dto) {
        checkEndDate(dto);
        LocalDate terminated = dto.getTerminatedOn();
        if (terminated == null) {
            return;
        }
        if (terminated.isBefore(dto.getStartDate())) {
            throw new BadRequestException("Ngày chấm dứt không được trước ngày bắt đầu");
        }
        if (dto.getEndDate() != null && terminated.isAfter(dto.getEndDate())) {
            throw new BadRequestException("Ngày chấm dứt không được sau ngày kết thúc");
        }
    }

    private void checkEndDate(ContractDTO dto) {
        LocalDate start = dto.getStartDate();
        LocalDate end = dto.getEndDate();
        if (dto.getType() == ContractType.INDEFINITE) {
            if (end != null) {
                throw new BadRequestException("Hợp đồng không xác định thời hạn không có ngày kết thúc");
            }
            return;
        }
        if (end == null) {
            throw new BadRequestException("Hợp đồng thử việc và hợp đồng xác định thời hạn phải có ngày kết thúc");
        }
        if (end.isBefore(start)) {
            throw new BadRequestException("Ngày kết thúc không được trước ngày bắt đầu");
        }
        // Vẫn nhận ngày kết thúc rơi đúng ngày tròn hạn (01/01/2026 đến 01/01/2029), vì có tính ngày đầu hay không
        // là tùy cách ghi trong hợp đồng
        if (dto.getType() == ContractType.FIXED_TERM && end.isAfter(start.plusMonths(MAX_FIXED_TERM_MONTHS))) {
            throw new BadRequestException("Hợp đồng xác định thời hạn không được quá " + MAX_FIXED_TERM_MONTHS
                    + " tháng (Điều 20 Bộ luật Lao động)");
        }
        if (dto.getType() == ContractType.PROBATION && end.isAfter(start.plusDays(MAX_PROBATION_DAYS))) {
            throw new BadRequestException("Thời gian thử việc không được quá " + MAX_PROBATION_DAYS
                    + " ngày (Điều 25 Bộ luật Lao động)");
        }
    }

    /** Tính cả ngày đầu và ngày cuối; ngày cuối trống nghĩa là kéo dài mãi. */
    private boolean overlaps(Contract other, ContractDTO dto) {
        LocalDate otherEnd = lastDay(other.getEndDate(), other.getTerminatedOn());
        LocalDate end = lastDay(dto.getEndDate(), dto.getTerminatedOn());
        return (end == null || !other.getStartDate().isAfter(end))
                && (otherEnd == null || !dto.getStartDate().isAfter(otherEnd));
    }

    /** Ngày cuối cùng còn hiệu lực: hợp đồng đã chấm dứt thì chỉ tính đến ngày chấm dứt. */
    private LocalDate lastDay(LocalDate endDate, LocalDate terminatedOn) {
        return terminatedOn != null ? terminatedOn : endDate;
    }

    private String overlapMessage(Contract other, ContractDTO dto) {
        LocalDate otherEnd = lastDay(other.getEndDate(), other.getTerminatedOn());
        String message = "Trùng thời gian với hợp đồng " + other.getContractNumber()
                + " (từ " + DATE.format(other.getStartDate())
                + (otherEnd == null ? ", không xác định thời hạn)" : " đến " + DATE.format(otherEnd) + ")");
        // Hợp đồng kia bắt đầu trước và chưa chấm dứt: thường là do nghỉ việc hoặc ký lại mà chưa ghi ngày chấm dứt
        if (other.getTerminatedOn() == null && other.getStartDate().isBefore(dto.getStartDate())) {
            message += ". Nếu hợp đồng " + other.getContractNumber()
                    + " đã chấm dứt, hãy mở hợp đồng đó và ghi ngày chấm dứt trước ngày " + DATE.format(dto.getStartDate());
        }
        return message;
    }

    private Contract find(Long id) {
        return contractRepo.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hợp đồng!"));
    }
}
