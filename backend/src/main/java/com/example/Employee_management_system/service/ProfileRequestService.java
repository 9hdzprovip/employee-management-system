package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.EmployeeProfileDTO;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.dto.ProfileRequestCreateDTO;
import com.example.Employee_management_system.dto.ProfileRequestDTO;
import com.example.Employee_management_system.dto.ProfileRequestDecisionDTO;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.ForbiddenException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.mail.Notice;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.ProfileRequestChangeRepository;
import com.example.Employee_management_system.repository.ProfileRequestRepository;
import com.example.Employee_management_system.util.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Nhân viên xin sửa thông tin cá nhân, nhân sự duyệt thì hồ sơ mới đổi.
 * Thông báo lỗi và nhật ký ở đây không được chứa số giấy tờ hay số tài khoản.
 *
 * <p>Thứ tự khóa khi duyệt: yêu cầu, rồi nhân viên.
 */
@Service
@RequiredArgsConstructor
public class ProfileRequestService {

    private static final Limit OWN_HISTORY = Limit.of(20);
    private static final Limit DECIDED_HISTORY = Limit.of(100);

    private final ProfileRequestRepository requestRepo;
    private final ProfileRequestChangeRepository changeRepo;
    private final EmployeeRepository employeeRepo;
    private final EmployeeService employeeService;
    private final EmployeeProfileService profileService;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    // Nhân viên

    /** Các yêu cầu gần đây của chính mình, đã che số giấy tờ như phần hồ sơ tự xem. */
    @Transactional(readOnly = true)
    public List<ProfileRequestDTO> getOwn(Long employeeId) {
        return toDTOs(requestRepo.findByEmployeeIdOrderByIdDesc(employeeId, OWN_HISTORY), true);
    }

    @Transactional
    public ProfileRequestDTO submit(Long employeeId, ProfileRequestCreateDTO dto) {
        // Khóa để hai yêu cầu gửi cùng lúc không cùng ở trạng thái chờ
        Employee employee = lockEmployee(employeeId);
        if (requestRepo.existsByEmployeeIdAndStatus(employeeId, ProfileRequestStatus.PENDING)) {
            throw new BadRequestException("Bạn đang có một yêu cầu chờ duyệt. Hãy rút yêu cầu đó nếu muốn gửi yêu cầu khác.");
        }
        EmployeeProfileDTO profile = profileService.get(employeeId);
        Map<ProfileField, String> current = valuesOf(employee.getName(), employee.getBirthDate(), employee.getPhone(), profile);
        Map<ProfileField, String> changes = valuesOf(dto.name(), dto.birthDate(), dto.phone(), dto.profile());
        changes.entrySet().removeIf(change -> change.getValue().equals(current.get(change.getKey())));
        if (changes.isEmpty()) {
            throw new BadRequestException("Chưa có thông tin nào khác với hồ sơ hiện tại");
        }
        // Không báo số bị trùng với người khác: nhân viên không được biết số nào đã có trong hệ thống. Nhân sự thấy khi duyệt.
        applyTo(profile, changes);
        EmployeeProfileService.requireConsistent(profile);

        ProfileRequest saved = requestRepo.save(ProfileRequest.builder().employeeId(employeeId).note(dto.note())
                .status(ProfileRequestStatus.PENDING).createdAt(Instant.now()).build());
        changeRepo.saveAll(changes.entrySet().stream().map(change -> ProfileRequestChange.builder().requestId(saved.getId())
                .field(change.getKey()).newValue(change.getValue()).build()).toList());
        return toDTOs(List.of(saved), true).get(0);
    }

    @Transactional
    public void withdraw(Long employeeId, Long requestId, String username) {
        ProfileRequest request = requestRepo.findForUpdate(requestId)
                .filter(r -> r.getEmployeeId().equals(employeeId))
                .orElseThrow(ProfileRequestService::notFound);
        requirePending(request);
        close(request, changesOf(request), ProfileRequestStatus.CANCELLED, username, null);
    }

    // Nhân sự

    /** Mọi yêu cầu đang chờ, rồi đến các yêu cầu vừa xử lý. */
    @Transactional(readOnly = true)
    public List<ProfileRequestDTO> getAll() {
        List<ProfileRequest> requests = new ArrayList<>(requestRepo.findByStatusOrderByIdAsc(ProfileRequestStatus.PENDING));
        requests.addAll(requestRepo.findByStatusNotOrderByDecidedAtDesc(ProfileRequestStatus.PENDING, DECIDED_HISTORY));
        return toDTOs(requests, false);
    }

    /** Tên những người đang chờ duyệt, dùng để nhắc việc nên không kèm nội dung. */
    @Transactional(readOnly = true)
    public List<String> getWaitingNames() {
        List<ProfileRequest> pending = requestRepo.findByStatusOrderByIdAsc(ProfileRequestStatus.PENDING);
        Map<Long, Employee> employees = employeesOf(pending);
        return pending.stream().map(r -> employees.get(r.getEmployeeId()).getName()).toList();
    }

    /** @param ownEmployeeId nhân viên gắn với tài khoản đang duyệt, null nếu không gắn */
    @Transactional
    public void decide(Long ownEmployeeId, Long requestId, ProfileRequestDecisionDTO dto, String username) {
        ProfileRequest request = requestRepo.findForUpdate(requestId).orElseThrow(ProfileRequestService::notFound);
        if (request.getEmployeeId().equals(ownEmployeeId)) {
            throw new ForbiddenException("Bạn không thể tự duyệt yêu cầu của chính mình");
        }
        requirePending(request);
        List<ProfileRequestChange> rows = changesOf(request);
        if (!dto.approve()) {
            if (dto.note() == null) {
                throw new BadRequestException("Cần ghi lý do từ chối");
            }
            close(request, rows, ProfileRequestStatus.REJECTED, username, dto.note());
            notifyOwner(request, "bị từ chối");
            return;
        }
        Employee employee = lockEmployee(request.getEmployeeId());
        String nameBefore = AuditService.nameOf(employee);
        Map<ProfileField, String> changes = new EnumMap<>(ProfileField.class);
        rows.forEach(row -> changes.put(row.getField(), row.getNewValue()));
        updateEmployee(employee, changes);
        updateProfile(employee.getId(), changes);
        audit.record(AuditAction.PROFILE_REQUEST_APPROVED, employee.getId(), nameBefore,
                "Sửa theo yêu cầu của nhân viên: " + changes.keySet().stream().map(ProfileField::getLabel).collect(Collectors.joining(", ")));
        close(request, rows, ProfileRequestStatus.APPROVED, username, dto.note());
        notifyOwner(request, "đã được duyệt");
    }

    private void notifyOwner(ProfileRequest request, String result) {
        events.publishEvent(new Notice(request.getEmployeeId(), "Yêu cầu sửa thông tin " + result,
                "Yêu cầu sửa thông tin cá nhân của bạn " + result + ".", "/toi"));
    }

    private void updateEmployee(Employee employee, Map<ProfileField, String> changes) {
        // Nhân sự có thể đã tự sửa trước khi duyệt, và updateEmployee báo lỗi khi không có gì thay đổi
        Map<ProfileField, String> current = valuesOf(employee.getName(), employee.getBirthDate(), employee.getPhone(), new EmployeeProfileDTO());
        Map<ProfileField, String> different = new EnumMap<>(changes);
        different.entrySet().removeIf(change -> !isBasic(change.getKey())
                || change.getValue().equals(current.get(change.getKey())));
        if (different.isEmpty()) return;
        String birthDate = different.get(ProfileField.BIRTH_DATE);
        employeeService.updateEmployee(employee.getId(), EmployeeUpdateDTO.builder()
                .name(different.get(ProfileField.NAME))
                .birthDate(birthDate == null ? null : LocalDate.parse(birthDate))
                .phone(different.get(ProfileField.PHONE))
                .build());
    }

    private void updateProfile(Long employeeId, Map<ProfileField, String> changes) {
        if (changes.keySet().stream().allMatch(ProfileRequestService::isBasic)) return;
        // Lưu hồ sơ là thay toàn bộ, nên phải bắt đầu từ hồ sơ hiện tại
        EmployeeProfileDTO profile = profileService.get(employeeId);
        applyTo(profile, changes);
        profileService.replace(employeeId, profile);
    }

    /** Lưu trong employees, các trường còn lại lưu trong employee_profiles. */
    private static boolean isBasic(ProfileField field) {
        return field == ProfileField.NAME || field == ProfileField.BIRTH_DATE || field == ProfileField.PHONE;
    }

    /** Số giấy tờ không còn cần nữa khi đã xử lý xong, nên chỉ giữ 4 số cuối để tra lại. */
    private void close(ProfileRequest request, List<ProfileRequestChange> changes, ProfileRequestStatus status, String username, String note) {
        request.setStatus(status);
        request.setDecidedBy(username);
        request.setDecidedAt(Instant.now());
        request.setDecisionNote(note);
        changes.stream().filter(change -> change.getField().isSensitive())
                .forEach(change -> change.setNewValue(TextUtils.mask(change.getNewValue())));
    }

    // Giá trị

    /** Các giá trị khác null, viết dưới dạng chữ. */
    private static Map<ProfileField, String> valuesOf(String name, LocalDate birthDate, String phone, EmployeeProfileDTO profile) {
        Map<ProfileField, String> values = new EnumMap<>(ProfileField.class);
        values.put(ProfileField.NAME, name);
        values.put(ProfileField.BIRTH_DATE, text(birthDate));
        values.put(ProfileField.PHONE, phone);
        values.put(ProfileField.EMAIL, profile.getEmail());
        values.put(ProfileField.CITIZEN_ID, profile.getCitizenId());
        values.put(ProfileField.CITIZEN_ID_ISSUE_DATE, text(profile.getCitizenIdIssueDate()));
        values.put(ProfileField.CITIZEN_ID_ISSUE_PLACE, profile.getCitizenIdIssuePlace());
        values.put(ProfileField.TAX_CODE, profile.getTaxCode());
        values.put(ProfileField.BANK_NAME, profile.getBankName());
        values.put(ProfileField.BANK_ACCOUNT_NUMBER, profile.getBankAccountNumber());
        values.put(ProfileField.BANK_ACCOUNT_HOLDER, profile.getBankAccountHolder());
        values.values().removeIf(Objects::isNull);
        return values;
    }

    private static String text(LocalDate date) {
        return date == null ? null : date.toString();
    }

    private static void applyTo(EmployeeProfileDTO profile, Map<ProfileField, String> changes) {
        changes.forEach((field, value) -> {
            switch (field) {
                case NAME, BIRTH_DATE, PHONE -> { }
                case EMAIL -> profile.setEmail(value);
                case CITIZEN_ID -> profile.setCitizenId(value);
                case CITIZEN_ID_ISSUE_DATE -> profile.setCitizenIdIssueDate(LocalDate.parse(value));
                case CITIZEN_ID_ISSUE_PLACE -> profile.setCitizenIdIssuePlace(value);
                case TAX_CODE -> profile.setTaxCode(value);
                case BANK_NAME -> profile.setBankName(value);
                case BANK_ACCOUNT_NUMBER -> profile.setBankAccountNumber(value);
                case BANK_ACCOUNT_HOLDER -> profile.setBankAccountHolder(value);
            }
        });
    }

    private List<ProfileRequestDTO> toDTOs(List<ProfileRequest> requests, boolean masked) {
        Map<Long, Employee> employees = employeesOf(requests);
        Map<Long, List<ProfileRequestChange>> changes = changeRepo
                .findByRequestIdIn(requests.stream().map(ProfileRequest::getId).toList()).stream()
                .sorted(Comparator.comparing(ProfileRequestChange::getField))
                .collect(Collectors.groupingBy(ProfileRequestChange::getRequestId));
        return requests.stream().map(r -> {
            Employee e = employees.get(r.getEmployeeId());
            Map<ProfileField, String> current = r.getStatus() != ProfileRequestStatus.PENDING ? Map.of()
                    : valuesOf(e.getName(), e.getBirthDate(), e.getPhone(), profileService.get(e.getId()));
            return ProfileRequestDTO.from(r, e.getName(), changes.getOrDefault(r.getId(), List.of()).stream()
                    .map(c -> new ProfileRequestDTO.Change(c.getField(), show(c.getField(), current.get(c.getField()), masked),
                            show(c.getField(), c.getNewValue(), masked))).toList());
        }).toList();
    }

    private static String show(ProfileField field, String value, boolean masked) {
        return masked && field.isSensitive() ? TextUtils.mask(value) : value;
    }

    private Map<Long, Employee> employeesOf(List<ProfileRequest> requests) {
        return employeeRepo.findAllById(requests.stream().map(ProfileRequest::getEmployeeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
    }

    private List<ProfileRequestChange> changesOf(ProfileRequest request) {
        return changeRepo.findByRequestIdIn(List.of(request.getId()));
    }

    private static void requirePending(ProfileRequest request) {
        if (request.getStatus() != ProfileRequestStatus.PENDING) {
            throw new BadRequestException("Yêu cầu này đã được xử lý. Hãy tải lại trang.");
        }
    }

    private Employee lockEmployee(Long id) {
        return employeeRepo.findForUpdate(id).orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Không tìm thấy yêu cầu này");
    }
}
