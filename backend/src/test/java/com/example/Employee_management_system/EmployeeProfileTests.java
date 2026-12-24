package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.DependentDTO;
import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeeProfileDTO;
import com.example.Employee_management_system.entity.EmployeeProfile;
import com.example.Employee_management_system.entity.Relationship;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.DependentRepository;
import com.example.Employee_management_system.repository.EmployeeProfileRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.DependentService;
import com.example.Employee_management_system.service.EmployeeProfileService;
import com.example.Employee_management_system.service.EmployeeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Mọi số giấy tờ ở đây đều là số bịa
@SpringBootTest
@AutoConfigureMockMvc
class EmployeeProfileTests {

    private static final String CITIZEN_ID = "001099000001";
    private static final String BANK_ACCOUNT = "9990001112223";
    private static final String TAX_CODE = "8000000001";

    @Autowired private MockMvc mockMvc;
    @Autowired private EmployeeProfileService profileService;
    @Autowired private DependentService dependentService;
    @Autowired private EmployeeService employeeService;
    @Autowired private AccountService accountService;
    @Autowired private EmployeeProfileRepository profileRepo;
    @Autowired private DependentRepository dependentRepo;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private AccountRepository accountRepo;

    private Long an;
    private Long binh;
    private AccountPrincipal hr;
    private AccountPrincipal anAccount;

    @BeforeEach
    void setUp() {
        accountRepo.deleteAll();
        employeeRepo.deleteAll();
        an = hire("An", "0900000001");
        binh = hire("Bình", "0900000002");
        hr = account("hr", Role.HR, null);
        anAccount = account("an", Role.EMPLOYEE, an);
    }

    private Long hire(String name, String phone) {
        return employeeService.createEmployee(EmployeeCreateDTO.builder().name(name).gender("Nam").phone(phone)
                .birthDate(LocalDate.of(1999, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Nhân viên")
                .baseSalary(new java.math.BigDecimal("1000")).build()).getId();
    }

    private AccountPrincipal account(String username, Role role, Long employeeId) {
        Long id = accountService.create(new AccountCreateDTO(username, "mat-khau-123", role, employeeId)).getId();
        return new AccountPrincipal(accountRepo.findById(id).orElseThrow());
    }

    private EmployeeProfileDTO.EmployeeProfileDTOBuilder fullProfile() {
        return EmployeeProfileDTO.builder().email("an@example.com").citizenId(CITIZEN_ID)
                .citizenIdIssueDate(LocalDate.of(2021, 5, 6)).citizenIdIssuePlace("Nơi cấp thử")
                .bankName("Ngân hàng thử").bankAccountNumber(BANK_ACCOUNT).bankAccountHolder("NGUYEN VAN AN")
                .taxCode(TAX_CODE);
    }

    private DependentDTO child(String taxCode, String startMonth, String endMonth) {
        return new DependentDTO("Bé Na", Relationship.CHILD, LocalDate.of(2020, 3, 15), taxCode, startMonth, endMonth);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return mockMvc.perform(request.with(user(hr)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions putProfile(Long id, String json) throws Exception {
        return send(put("/employees/" + id + "/profile"), json);
    }

    // ----- Hồ sơ -----

    @ParameterizedTest
    @CsvSource({"email,khong-co-a-cong", "email,an@example", "citizenId,00109900001", "citizenId,0010990000011",
            "citizenId,00109900000A", "taxCode,800000001", "taxCode,80000000011", "taxCode,8000000001-001",
            "bankAccountNumber,999-000-111", "citizenIdIssueDate,2999-01-01", "citizenIdIssueDate,06/05/2021"})
    void badFormatsAreRejectedWithoutRepeatingTheValue(String field, String value) throws Exception {
        putProfile(an, "{\"%s\":\"%s\"}".formatted(field, value)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", not(containsString(value))));
        assertFalse(profileRepo.existsById(an));
    }

    @ParameterizedTest
    @CsvSource({"citizenId,001099000001", "taxCode,8000000001", "taxCode,001099000001", "email,an.nguyen+hr@example.com.vn",
            "bankAccountNumber,AN1999"})
    void validFormatsAreAccepted(String field, String value) throws Exception {
        putProfile(an, "{\"%s\":\"%s\"}".formatted(field, value)).andExpect(status().isOk())
                .andExpect(jsonPath("$." + field).value(value));
    }

    @Test
    void malformedJsonIsNotEchoedBack() throws Exception {
        putProfile(an, "{\"citizenId\":x" + CITIZEN_ID + "}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Dữ liệu gửi lên không đúng định dạng"));
    }

    @Test
    void spacesInPastedNumbersAreRemoved() throws Exception {
        putProfile(an, "{\"citizenId\":\"001 099 000 001 \",\"bankName\":\"  Ngân hàng thử \"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.citizenId").value(CITIZEN_ID)).andExpect(jsonPath("$.bankName").value("Ngân hàng thử"));
    }

    @Test
    void savingReplacesTheWholeProfileSoFieldsCanBeCleared() throws Exception {
        profileService.replace(an, fullProfile().build());
        // Ba cách để trống: chuỗi rỗng, null và không gửi
        putProfile(an, "{\"email\":\"an@example.com\",\"citizenId\":\"\",\"bankAccountNumber\":null}")
                .andExpect(status().isOk());

        EmployeeProfileDTO saved = profileService.get(an);
        assertEquals("an@example.com", saved.getEmail());
        assertNull(saved.getCitizenId());
        assertNull(saved.getBankAccountNumber());
        assertNull(saved.getTaxCode());
        assertNull(saved.getCitizenIdIssueDate());
        // Số đã xóa thì người khác dùng được, và nhiều người cùng để trống không bị coi là trùng
        profileService.replace(binh, EmployeeProfileDTO.builder().citizenId(CITIZEN_ID).build());
        profileService.replace(binh, new EmployeeProfileDTO());
    }

    @Test
    void citizenIdAndTaxCodeBelongToOneEmployee() throws Exception {
        profileService.replace(an, fullProfile().build());
        profileService.replace(an, fullProfile().email("moi@example.com").build());

        putProfile(binh, "{\"citizenId\":\"" + CITIZEN_ID + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Số CCCD này đã được ghi cho nhân viên khác: An (mã " + an + ")"));
        putProfile(binh, "{\"taxCode\":\"" + TAX_CODE + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Mã số thuế này đã được ghi cho nhân viên khác")));
        // Số định danh của An nằm ở ô mã số thuế của Bình
        putProfile(binh, "{\"taxCode\":\"" + CITIZEN_ID + "\"}").andExpect(status().isBadRequest());
        assertFalse(profileRepo.existsById(binh));
    }

    @Test
    void theDatabaseAlsoRejectsDuplicates() {
        profileService.replace(an, fullProfile().build());
        assertThrows(DataIntegrityViolationException.class, () -> profileRepo.saveAndFlush(
                EmployeeProfile.builder().employeeId(binh).citizenId(CITIZEN_ID).build()));
        assertThrows(DataIntegrityViolationException.class, () -> profileRepo.saveAndFlush(
                EmployeeProfile.builder().employeeId(binh).taxCode(TAX_CODE).build()));
    }

    @Test
    void aTwelveDigitTaxCodeMustMatchTheCitizenId() {
        profileService.replace(an, fullProfile().taxCode(CITIZEN_ID).build());
        assertThrows(BadRequestException.class,
                () -> profileService.replace(an, fullProfile().taxCode("001099000009").build()));
    }

    @Test
    void theProfileIsRemovedWithAMistakenEmployee() {
        profileService.replace(an, fullProfile().build());
        dependentService.create(an, child(null, "2026-01", null));
        employeeService.deleteEmployee(an);
        assertEquals(0, profileRepo.count());
        assertEquals(0, dependentRepo.count());
        assertThrows(NotFoundException.class, () -> profileService.get(an));
    }

    // ----- Quyền xem -----

    @Test
    void employeeEndpointsDoNotLeakSensitiveFields() throws Exception {
        profileService.replace(an, fullProfile().build());
        dependentService.create(an, child("8000000002", "2026-01", null));
        for (String url : new String[]{"/employees", "/employees/" + an, "/employees/search?name=An"}) {
            String body = mockMvc.perform(get(url).with(user(hr))).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertTrue(body.contains("0900000001"));
            for (String secret : new String[]{CITIZEN_ID, BANK_ACCOUNT, TAX_CODE, "8000000002", "an@example.com",
                    "citizenId", "bankAccount", "taxCode"}) {
                assertFalse(body.contains(secret), url + " làm lộ " + secret);
            }
        }
    }

    @Test
    void employeesSeeOnlyTheirOwnMaskedProfile() throws Exception {
        profileService.replace(an, fullProfile().build());
        profileService.replace(binh, EmployeeProfileDTO.builder().email("binh@example.com").build());
        dependentService.create(an, child("001220000005", "2026-01", null));
        dependentService.create(binh, child(null, "2026-01", null));

        mockMvc.perform(get("/me/personal-info").param("employeeId", binh.toString()).with(user(anAccount)))
                .andExpect(jsonPath("$.email").value("an@example.com"))
                .andExpect(jsonPath("$.citizenId").value("••••0001"))
                .andExpect(jsonPath("$.bankAccountNumber").value("••••2223"))
                .andExpect(jsonPath("$.taxCode").value("••••0001"));
        mockMvc.perform(get("/me/dependents").with(user(anAccount)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value(an))
                .andExpect(jsonPath("$[0].taxCode").value("••••0005"));
        // Che khi hiển thị không được làm đổi dữ liệu đã lưu
        assertEquals("001220000005", dependentService.getAll(an).get(0).getTaxCode());
        assertEquals(CITIZEN_ID, profileService.get(an).getCitizenId());
    }

    @Test
    void employeesCannotOpenOrChangeProfilesThroughTheHrApi() throws Exception {
        for (Long id : new Long[]{an, binh}) {
            mockMvc.perform(get("/employees/" + id + "/profile").with(user(anAccount))).andExpect(status().isForbidden());
            mockMvc.perform(get("/employees/" + id + "/dependents").with(user(anAccount))).andExpect(status().isForbidden());
            mockMvc.perform(put("/employees/" + id + "/profile").with(user(anAccount)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        }
        mockMvc.perform(put("/me/personal-info").with(user(anAccount)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().is4xxClientError());
        mockMvc.perform(get("/employees/" + an + "/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/me/personal-info")).andExpect(status().isUnauthorized());
    }

    // ----- Người phụ thuộc -----

    @Test
    void dependentsAreCountedFromTheFirstToTheLastMonth() {
        dependentService.create(an, child(null, "2026-03", "2026-05"));
        dependentService.create(an, child(null, "2026-05", null));
        dependentService.create(binh, child(null, "2026-05", "2026-05"));

        assertEquals(Map.of(), dependentService.countsFor("2026-02"));
        assertEquals(Map.of(an, 1L), dependentService.countsFor("2026-03"));
        assertEquals(Map.of(an, 2L, binh, 1L), dependentService.countsFor("2026-05"));
        assertEquals(Map.of(an, 1L), dependentService.countsFor("2026-06"));
        assertEquals(Map.of(an, 1L), dependentService.countsFor("2027-01"));
    }

    @Test
    void hrAddsEditsAndDeletesDependents() throws Exception {
        String url = "/employees/" + an + "/dependents";
        String body = "{\"name\":\"Bé Na\",\"relationship\":\"CHILD\",\"birthDate\":\"2020-03-15\",\"taxCode\":\"%s\","
                + "\"startMonth\":\"2026-01\",\"endMonth\":\"%s\"}";
        send(post(url), body.formatted("8000000002", "2026-06")).andExpect(status().isOk())
                .andExpect(jsonPath("$.relationship").value("CHILD"));
        Long id = dependentService.getAll(an).get(0).getId();

        send(put(url + "/" + id), body.formatted("", "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.taxCode").isEmpty()).andExpect(jsonPath("$.endMonth").isEmpty());

        // Không sửa hay xóa được qua mã của nhân viên khác
        String wrongUrl = "/employees/" + binh + "/dependents/" + id;
        send(put(wrongUrl), body.formatted("", "")).andExpect(status().isNotFound());
        send(delete(wrongUrl), "").andExpect(status().isNotFound());
        send(delete(url + "/" + id), "").andExpect(status().isNoContent());
        assertEquals(0, dependentRepo.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\" \",\"relationship\":\"CHILD\",\"birthDate\":\"2020-03-15\",\"startMonth\":\"2026-01\"}",
            "{\"name\":\"Na\",\"birthDate\":\"2020-03-15\",\"startMonth\":\"2026-01\"}",
            "{\"name\":\"Na\",\"relationship\":\"BAN\",\"birthDate\":\"2020-03-15\",\"startMonth\":\"2026-01\"}",
            "{\"name\":\"Na\",\"relationship\":\"CHILD\",\"birthDate\":\"2020-03-15\",\"startMonth\":\"2026-13\"}",
            "{\"name\":\"Na\",\"relationship\":\"CHILD\",\"birthDate\":\"2020-03-15\",\"startMonth\":\"2020-02\"}",
            "{\"name\":\"Na\",\"relationship\":\"CHILD\",\"birthDate\":\"2020-03-15\",\"startMonth\":\"2026-02\",\"endMonth\":\"2026-01\"}",
            "{\"name\":\"Na\",\"relationship\":\"CHILD\",\"birthDate\":\"2020-03-15\",\"startMonth\":\"2026-01\",\"taxCode\":\"12345\"}"})
    void badDependentsAreRejected(String json) throws Exception {
        send(post("/employees/" + an + "/dependents"), json).andExpect(status().isBadRequest());
        assertEquals(0, dependentRepo.count());
    }

    @Test
    void aDependentIsDeductedForOneEmployeeAtATime() {
        Long id = dependentService.create(an, child("8000000002", "2026-01", "2026-06")).getId();
        assertThrows(BadRequestException.class, () -> dependentService.create(binh, child("8000000002", "2026-06", null)));
        assertThrows(BadRequestException.class, () -> dependentService.create(binh, child("8000000002", "2025-01", "2026-01")));

        dependentService.create(binh, child("8000000002", "2026-07", null));
        // Sửa chính bản ghi đó thì không tự trùng với mình, nhưng không được lấn sang tháng của Bình
        dependentService.update(an, id, child("8000000002", "2026-02", "2026-06"));
        assertThrows(BadRequestException.class, () -> dependentService.update(an, id, child("8000000002", "2026-02", null)));
    }
}
