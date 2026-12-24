package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.EmployeeProfileDTO;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.EmployeeProfile;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.EmployeeProfileRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.util.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Thông báo lỗi ở đây không được chứa số CCCD, số tài khoản hay mã số thuế. */
@Service
@RequiredArgsConstructor
public class EmployeeProfileService {

    private final EmployeeProfileRepository profileRepo;
    private final EmployeeRepository employeeRepo;

    /** Người chưa khai gì thì mọi trường là null. */
    public EmployeeProfileDTO get(Long employeeId) {
        if (!employeeRepo.existsById(employeeId)) {
            throw new NotFoundException("Không tìm thấy nhân viên!");
        }
        return profileRepo.findById(employeeId).map(this::toDto).orElseGet(EmployeeProfileDTO::new);
    }

    /** Bản cho nhân viên tự xem. Mã số thuế cũng bị che, vì có thể chính là số CCCD. */
    public EmployeeProfileDTO getMasked(Long employeeId) {
        EmployeeProfileDTO dto = get(employeeId);
        dto.setCitizenId(TextUtils.mask(dto.getCitizenId()));
        dto.setBankAccountNumber(TextUtils.mask(dto.getBankAccountNumber()));
        dto.setTaxCode(TextUtils.mask(dto.getTaxCode()));
        return dto;
    }

    /** Thay toàn bộ hồ sơ: trường null bị xóa trắng. */
    @Transactional
    public EmployeeProfileDTO replace(Long employeeId, EmployeeProfileDTO dto) {
        employeeRepo.findForUpdate(employeeId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
        String citizenId = dto.getCitizenId();
        String taxCode = dto.getTaxCode();
        requireConsistent(dto);
        requireUnused("Số CCCD", citizenId, employeeId);
        requireUnused("Mã số thuế", taxCode, employeeId);
        try {
            return toDto(profileRepo.saveAndFlush(EmployeeProfile.builder()
                    .employeeId(employeeId)
                    .email(dto.getEmail())
                    .citizenId(citizenId)
                    .citizenIdIssueDate(dto.getCitizenIdIssueDate())
                    .citizenIdIssuePlace(dto.getCitizenIdIssuePlace())
                    .bankName(dto.getBankName())
                    .bankAccountNumber(dto.getBankAccountNumber())
                    .bankAccountHolder(dto.getBankAccountHolder())
                    .taxCode(taxCode)
                    .build()));
        } catch (DataIntegrityViolationException e) {
            // Hai người lưu cùng một số cùng lúc. Lỗi gốc của database có chứa số đó nên không chuyển tiếp.
            throw new BadRequestException("Số CCCD hoặc mã số thuế này vừa được ghi cho nhân viên khác");
        }
    }

    static void requireConsistent(EmployeeProfileDTO dto) {
        String taxCode = dto.getTaxCode();
        if (dto.getCitizenId() != null && taxCode != null && taxCode.length() == 12 && !taxCode.equals(dto.getCitizenId())) {
            throw new BadRequestException("Mã số thuế 12 chữ số chính là số định danh, nên phải giống số CCCD");
        }
    }

    private void requireUnused(String label, String number, Long employeeId) {
        if (number == null) {
            return;
        }
        profileRepo.findOthersUsing(number, employeeId).stream().findFirst().ifPresent(other -> {
            String name = employeeRepo.findById(other.getEmployeeId()).map(Employee::getName).orElse("");
            throw new BadRequestException("%s này đã được ghi cho nhân viên khác: %s (mã %d)"
                    .formatted(label, name, other.getEmployeeId()));
        });
    }

    private EmployeeProfileDTO toDto(EmployeeProfile p) {
        return EmployeeProfileDTO.builder()
                .email(p.getEmail())
                .citizenId(p.getCitizenId())
                .citizenIdIssueDate(p.getCitizenIdIssueDate())
                .citizenIdIssuePlace(p.getCitizenIdIssuePlace())
                .bankName(p.getBankName())
                .bankAccountNumber(p.getBankAccountNumber())
                .bankAccountHolder(p.getBankAccountHolder())
                .taxCode(p.getTaxCode())
                .build();
    }
}
