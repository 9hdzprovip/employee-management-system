package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.*;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.ForbiddenException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.*;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Mọi số giấy tờ ở đây đều là số bịa. Không @Transactional để thấy rollback thật.
@SpringBootTest
@AutoConfigureMockMvc
class ProfileRequestTests {

    private static final String OLD_BANK = "9990001112223";
    private static final String NEW_BANK = "8880004445556";
    private static final String CITIZEN_ID = "001099000001";

    @Autowired private MockMvc mockMvc;
    @Autowired private ProfileRequestService requests;
    @Autowired private EmployeeProfileService profileService;
    @Autowired private EmployeeService employeeService;
    @Autowired private AccountService accountService;
    @Autowired private AuditService audit;
    @Autowired private AccountRepository accountRepo;
    @Autowired private ContractRepository contractRepo;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private ProfileRequestChangeRepository changeRepo;
    @Autowired private JdbcTemplate jdbc;

    private Long an;
    private Long binh;
    private Long hoa;
    private AccountPrincipal anAccount;
    private AccountPrincipal hoaAccount;

    @BeforeEach
    void setUp() {
        accountRepo.deleteAll();
        contractRepo.deleteAll();
        employeeRepo.deleteAll();
        jdbc.update("DELETE FROM audit_logs");
        an = hire("An", "0900000001");
        binh = hire("Bình", "0900000002");
        hoa = hire("Hoa", "0900000003");
        anAccount = account("an", Role.EMPLOYEE, an);
        hoaAccount = account("hoa", Role.HR, hoa);
        profileService.replace(an, EmployeeProfileDTO.builder().email("an@example.com").bankName("Ngân hàng A")
                .bankAccountNumber(OLD_BANK).build());
    }

    private Long hire(String name, String phone) {
        return employeeService.createEmployee(EmployeeCreateDTO.builder().name(name).gender("Nam").phone(phone)
                .birthDate(LocalDate.of(1999, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Nhân viên")
                .baseSalary(BigDecimal.valueOf(1000)).build()).getId();
    }

    private AccountPrincipal account(String username, Role role, Long employeeId) {
        Long id = accountService.create(new AccountCreateDTO(username, "mat-khau-123", role, employeeId)).getId();
        return new AccountPrincipal(accountRepo.findById(id).orElseThrow());
    }

    private static ProfileRequestCreateDTO bank(String number) {
        return new ProfileRequestCreateDTO(null, null, null, EmployeeProfileDTO.builder().bankAccountNumber(number).build(), null);
    }

    private static ProfileRequestCreateDTO phone(String phone) {
        return new ProfileRequestCreateDTO(null, null, phone, null, null);
    }

    private void approve(Long id) {
        requests.decide(null, id, new ProfileRequestDecisionDTO(true, null), "hoa");
    }

    private void reject(Long id) {
        requests.decide(null, id, new ProfileRequestDecisionDTO(false, "Thiếu giấy tờ"), "hoa");
    }

    private ProfileRequestDTO only() {
        List<ProfileRequestDTO> all = requests.getAll();
        assertEquals(1, all.size());
        return all.get(0);
    }

    private static void assertRejected(String part, org.junit.jupiter.api.function.Executable action) {
        String message = assertThrows(BadRequestException.class, action).getMessage();
        assertTrue(message.contains(part), message);
    }

    @Test
    void nothingChangesUntilTheRequestIsApproved() {
        Long id = requests.submit(an, new ProfileRequestCreateDTO("An Nguyễn", LocalDate.of(1998, 2, 3), "0911111111",
                EmployeeProfileDTO.builder().bankAccountNumber(NEW_BANK).citizenIdIssueDate(LocalDate.of(2022, 5, 10)).build(), "Đổi ngân hàng")).id();
        assertEquals("An", employeeService.getEmployeeById(an).getName());
        assertEquals(OLD_BANK, profileService.get(an).getBankAccountNumber());

        approve(id);

        EmployeeResponseDTO employee = employeeService.getEmployeeById(an);
        assertEquals("An Nguyễn", employee.getName());
        assertEquals(LocalDate.of(1998, 2, 3), employee.getBirthDate());
        assertEquals("0911111111", employee.getPhone());
        EmployeeProfileDTO profile = profileService.get(an);
        assertEquals(NEW_BANK, profile.getBankAccountNumber());
        assertEquals(LocalDate.of(2022, 5, 10), profile.getCitizenIdIssueDate());
        // Thông tin không nằm trong yêu cầu phải còn nguyên
        assertEquals("an@example.com", profile.getEmail());
        assertEquals("Ngân hàng A", profile.getBankName());
    }

    @Test
    void approvalKeepsWhatHrChangedInTheMeantime() {
        Long id = requests.submit(an, new ProfileRequestCreateDTO(null, null, "0911111111",
                EmployeeProfileDTO.builder().bankAccountNumber(NEW_BANK).build(), null)).id();
        employeeService.updateEmployee(an, EmployeeUpdateDTO.builder().phone("0911111111").build());
        EmployeeProfileDTO edited = profileService.get(an);
        edited.setEmail("moi@example.com");
        profileService.replace(an, edited);

        approve(id);

        assertEquals("moi@example.com", profileService.get(an).getEmail());
        assertEquals(NEW_BANK, profileService.get(an).getBankAccountNumber());
    }

    @Test
    void onlyDifferencesAreStored() {
        requests.submit(an, new ProfileRequestCreateDTO("An", null, " ", EmployeeProfileDTO.builder()
                .email("an@example.com").bankName("Ngân hàng B").build(), null));
        assertEquals(List.of(new ProfileRequestDTO.Change(ProfileField.BANK_NAME, "Ngân hàng A", "Ngân hàng B")), only().changes());
    }

    @Test
    void aRequestWithoutChangesIsRejected() {
        assertRejected("Chưa có thông tin nào khác", () -> requests.submit(an, bank(OLD_BANK)));
        assertRejected("Chưa có thông tin nào khác", () -> requests.submit(an, new ProfileRequestCreateDTO(null, null, null, null, "Sửa giúp")));
    }

    @Test
    void onlyOneRequestCanWait() {
        Long id = requests.submit(an, bank(NEW_BANK)).id();
        assertRejected("đang có một yêu cầu", () -> requests.submit(an, phone("0911111111")));
        requests.withdraw(an, id, "an");
        requests.submit(an, phone("0911111111"));
        requests.submit(binh, phone("0922222222"));
    }

    @Test
    void simultaneousRequestsLeaveOnlyOneWaiting() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> send = () -> {
                try {
                    requests.submit(an, bank(NEW_BANK));
                    return true;
                } catch (BadRequestException e) {
                    return false;
                }
            };
            long sent = 0;
            for (var result : pool.invokeAll(List.of(send, send))) if (result.get()) sent++;
            assertEquals(1, sent);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void closedRequestsKeepOnlyTheLastDigits() {
        approve(requests.submit(an, bank(NEW_BANK)).id());
        assertEquals("••••5556", only().changes().get(0).requested());
        assertNull(only().changes().get(0).current());
        assertTrue(changeRepo.findAll().stream().noneMatch(c -> c.getNewValue().contains(NEW_BANK)));

        reject(requests.submit(an, bank("7770001")).id());
        requests.withdraw(an, requests.submit(an, bank("6660002")).id(), "an");
        assertTrue(changeRepo.findAll().stream().allMatch(c -> c.getNewValue().startsWith("••••")));
    }

    @Test
    void aRejectionNeedsAReasonAndChangesNothing() {
        Long id = requests.submit(an, bank(NEW_BANK)).id();
        assertRejected("lý do từ chối", () -> requests.decide(null, id, new ProfileRequestDecisionDTO(false, " "), "hoa"));
        reject(id);
        assertEquals(OLD_BANK, profileService.get(an).getBankAccountNumber());
        assertEquals("Thiếu giấy tờ", requests.getOwn(an).get(0).decisionNote());
        assertRejected("đã được xử lý", () -> approve(id));
        assertRejected("đã được xử lý", () -> requests.withdraw(an, id, "an"));
    }

    @Test
    void nobodyDecidesTheirOwnRequestOrWithdrawsAnothers() {
        Long own = requests.submit(hoa, phone("0933333333")).id();
        assertThrows(ForbiddenException.class, () -> requests.decide(hoa, own, new ProfileRequestDecisionDTO(true, null), "hoa"));
        assertThrows(NotFoundException.class, () -> requests.withdraw(an, own, "an"));
        assertEquals(List.of("Hoa"), requests.getWaitingNames());
    }

    @Test
    void aFailedApprovalChangesNothing() {
        profileService.replace(binh, EmployeeProfileDTO.builder().citizenId(CITIZEN_ID).build());
        // Nhân viên không được biết số này đã có người dùng
        Long id = requests.submit(an, new ProfileRequestCreateDTO(null, null, "0911111111",
                EmployeeProfileDTO.builder().citizenId(CITIZEN_ID).build(), null)).id();
        assertRejected("nhân viên khác: Bình", () -> approve(id));
        assertEquals("0900000001", employeeService.getEmployeeById(an).getPhone());
        assertEquals(ProfileRequestStatus.PENDING, only().status());
        assertEquals(CITIZEN_ID, only().changes().get(1).requested());
        assertTrue(audit.search(AuditAction.Group.PROFILE, null, null, 0, 10).items().isEmpty());
    }

    @Test
    void aTaxCodeThatContradictsTheCitizenIdIsRejectedAtOnce() {
        assertRejected("phải giống số CCCD", () -> requests.submit(an, new ProfileRequestCreateDTO(null, null, null,
                EmployeeProfileDTO.builder().citizenId(CITIZEN_ID).taxCode("001099000002").build(), null)));
    }

    @Test
    void approvalIsAuditedWithoutTheValues() {
        approve(requests.submit(an, new ProfileRequestCreateDTO(null, null, "0911111111",
                EmployeeProfileDTO.builder().bankAccountNumber(NEW_BANK).build(), null)).id());
        AuditLog log = audit.search(AuditAction.Group.PROFILE, null, null, 0, 10).items().get(0);
        assertEquals(AuditAction.PROFILE_REQUEST_APPROVED, log.getAction());
        assertEquals("Sửa theo yêu cầu của nhân viên: số điện thoại, số tài khoản", log.getDescription());
    }

    @Test
    void deletingAnEmployeeDeletesTheirRequests() {
        requests.submit(binh, phone("0922222222"));
        employeeService.deleteEmployee(binh);
        assertTrue(requests.getAll().isEmpty());
        assertEquals(0, changeRepo.count());
    }

    // API

    @Test
    void employeesSeeMaskedNumbersAndHrSeesThemAll() throws Exception {
        mockMvc.perform(post("/me/profile-requests").with(user(anAccount)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"phone\":\"\",\"profile\":{\"bankAccountNumber\":\"888 000 444 5556\",\"email\":\"\"}}"))
                .andExpect(status().isCreated())
                .andExpect(content().string(not(containsString(NEW_BANK))));
        mockMvc.perform(get("/me/profile-requests").with(user(anAccount))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].changes[0].current").value("••••2223"))
                .andExpect(jsonPath("$[0].changes[0].requested").value("••••5556"))
                .andExpect(content().string(allOf(not(containsString(NEW_BANK)), not(containsString(OLD_BANK)))));
        mockMvc.perform(get("/profile-requests").with(user(hoaAccount))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].changes[0].current").value(OLD_BANK))
                .andExpect(jsonPath("$[0].changes[0].requested").value(NEW_BANK));
        mockMvc.perform(get("/profile-requests/waiting").with(user(hoaAccount))).andExpect(content().json("[\"An\"]"));
    }

    @Test
    void onlyHrDecides() throws Exception {
        Long id = requests.submit(an, bank(NEW_BANK)).id();
        mockMvc.perform(get("/profile-requests").with(user(anAccount))).andExpect(status().isForbidden());
        mockMvc.perform(get("/profile-requests/waiting").with(user(anAccount))).andExpect(status().isForbidden());
        mockMvc.perform(post("/profile-requests/" + id + "/decision").with(user(anAccount)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"approve\":true}")).andExpect(status().isForbidden());
        mockMvc.perform(post("/profile-requests/" + id + "/decision").with(user(hoaAccount)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"approve\":true}")).andExpect(status().isNoContent());
        assertEquals("hoa", only().decidedBy());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"phone\":\"12ab\"}", "{\"birthDate\":\"2999-01-01\"}", "{\"profile\":{\"citizenId\":\"123\"}}",
            "{\"profile\":{\"email\":\"khong-phai-email\"}}", "{\"profile\":{\"bankAccountNumber\":\"12-34\"}}"
    })
    void invalidValuesAreRejected(String body) throws Exception {
        mockMvc.perform(post("/me/profile-requests").with(user(anAccount)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertTrue(requests.getAll().isEmpty());
    }
}
