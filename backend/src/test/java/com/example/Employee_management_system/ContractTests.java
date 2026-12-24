package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.ContractDTO;
import com.example.Employee_management_system.entity.Contract;
import com.example.Employee_management_system.entity.ContractType;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.EmployeeStatus;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.ContractRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.service.ContractService;
import com.example.Employee_management_system.service.EmployeeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;

import static com.example.Employee_management_system.entity.ContractType.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ContractTests {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired private MockMvc mockMvc;
    @Autowired private ContractService contractService;
    @Autowired private EmployeeService employeeService;
    @Autowired private ContractRepository contractRepo;
    @Autowired private EmployeeRepository employeeRepo;

    private Long an;
    private Long binh;

    @BeforeEach
    void setUp() {
        an = saveEmployee("An", "0910000001");
        binh = saveEmployee("Bình", "0910000002");
    }

    // Các lớp test khác dùng chung database và xóa hết nhân viên, nên không để sót hợp đồng
    @AfterEach
    void cleanUp() {
        contractRepo.deleteAll();
        employeeRepo.deleteAllById(List.of(an, binh));
    }

    private Long saveEmployee(String name, String phone) {
        return employeeRepo.save(Employee.builder().name(name).gender("Nam").phone(phone).position("Nhân viên")
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2020, 1, 1)).build()).getId();
    }

    private static ContractDTO dto(Long employeeId, String number, ContractType type, LocalDate start, LocalDate end) {
        return new ContractDTO(employeeId, number, type, start, end, null, null);
    }

    private Contract sign(Long employeeId, String number, ContractType type, LocalDate start, LocalDate end) {
        return contractService.create(dto(employeeId, number, type, start, end));
    }

    private void terminate(Contract c, LocalDate date) {
        contractService.update(c.getId(), new ContractDTO(c.getEmployeeId(), c.getContractNumber(), c.getType(),
                c.getStartDate(), c.getEndDate(), date, null));
    }

    private List<String> terminated(int days) {
        return contractService.getTerminatedWithoutSuccessor(days).stream().map(Contract::getContractNumber).toList();
    }

    private void rejected(String message, ContractDTO dto) {
        String error = assertThrows(BadRequestException.class, () -> contractService.create(dto)).getMessage();
        assertTrue(error.contains(message), error);
    }

    private static LocalDate day(int year, int month, int day) {
        return LocalDate.of(year, month, day);
    }

    private List<String> expiring(int days) {
        return contractService.getExpiring(days).stream().map(Contract::getContractNumber).toList();
    }

    @Test
    void contractsOfOnePersonNeverOverlap() {
        sign(an, "HD-1", FIXED_TERM, day(2025, 1, 1), day(2025, 12, 31));
        rejected("Trùng thời gian với hợp đồng HD-1", dto(an, "HD-2", FIXED_TERM, day(2025, 12, 31), day(2026, 6, 30)));
        rejected("Trùng thời gian", dto(an, "HD-2", PROBATION, day(2024, 12, 1), day(2025, 1, 1)));
        rejected("Trùng thời gian", dto(an, "HD-2", PROBATION, day(2025, 3, 1), day(2025, 3, 31)));
        rejected("Trùng thời gian", dto(an, "HD-2", FIXED_TERM, day(2024, 6, 1), day(2026, 6, 1)));
        rejected("Trùng thời gian", dto(an, "HD-2", INDEFINITE, day(2024, 6, 1), null));

        sign(binh, "HD-2", FIXED_TERM, day(2025, 1, 1), day(2025, 12, 31));
        sign(an, "HD-3", PROBATION, day(2024, 12, 1), day(2024, 12, 31));
        sign(an, "HD-4", INDEFINITE, day(2026, 1, 1), null);
        rejected("không xác định thời hạn", dto(an, "HD-5", FIXED_TERM, day(2030, 1, 1), day(2030, 12, 31)));
    }

    @Test
    void editingComparesOnlyWithTheOtherContracts() {
        Long first = sign(an, "HD-1", FIXED_TERM, day(2025, 1, 1), day(2025, 12, 31)).getId();
        sign(an, "HD-2", FIXED_TERM, day(2026, 1, 1), day(2026, 12, 31));

        contractService.update(first, dto(an, "hd-1 ", FIXED_TERM, day(2025, 2, 1), day(2025, 12, 31)));
        assertEquals(day(2025, 2, 1), contractRepo.findById(first).orElseThrow().getStartDate());
        assertThrows(BadRequestException.class, () -> contractService.update(first,
                dto(an, "HD-1", FIXED_TERM, day(2025, 2, 1), day(2026, 1, 1))));
        assertThrows(BadRequestException.class, () -> contractService.update(first,
                dto(an, " hd-2", FIXED_TERM, day(2025, 2, 1), day(2025, 12, 31))));
        assertEquals("hd-1", contractRepo.findById(first).orElseThrow().getContractNumber());
    }

    @Test
    void theEndDateDependsOnTheType() {
        rejected("phải có ngày kết thúc", dto(an, "HD-1", PROBATION, day(2026, 1, 1), null));
        rejected("phải có ngày kết thúc", dto(an, "HD-1", FIXED_TERM, day(2026, 1, 1), null));
        rejected("không có ngày kết thúc", dto(an, "HD-1", INDEFINITE, day(2026, 1, 1), day(2026, 12, 31)));
        rejected("trước ngày bắt đầu", dto(an, "HD-1", FIXED_TERM, day(2026, 1, 2), day(2026, 1, 1)));
        // Database cũng tự chặn, kể cả khi không đi qua ContractService
        assertThrows(DataIntegrityViolationException.class, () -> contractRepo.save(Contract.builder().employeeId(an)
                .contractNumber("HD-1").type(FIXED_TERM).startDate(day(2026, 1, 1)).build()));
        sign(an, "HD-1", INDEFINITE, day(2026, 1, 1), null);
    }

    @Test
    void termsStayWithinTheLegalMaximum() {
        rejected("36 tháng", dto(an, "HD-1", FIXED_TERM, day(2026, 1, 1), day(2029, 1, 2)));
        sign(an, "HD-1", FIXED_TERM, day(2026, 1, 1), day(2029, 1, 1));

        LocalDate start = day(2026, 3, 1);
        rejected("180 ngày", dto(binh, "HD-2", PROBATION, start, start.plusDays(181)));
        sign(binh, "HD-2", PROBATION, start, start.plusDays(180));
    }

    @Test
    void expiringIncludesTheLastDayOfThePeriodAndOverdueContracts() {
        sign(an, "HD-AN", FIXED_TERM, TODAY.minusYears(1), TODAY.plusDays(30));
        sign(binh, "HD-BINH", FIXED_TERM, TODAY.minusYears(2), TODAY.minusDays(100));

        assertEquals(List.of("HD-BINH", "HD-AN"), expiring(30));
        assertEquals(List.of("HD-BINH"), expiring(29));
        assertThrows(BadRequestException.class, () -> expiring(-1));
    }

    @Test
    void expiringSkipsPeopleWhoLeftAndContractsAlreadyRenewed() {
        sign(an, "HD-AN", FIXED_TERM, TODAY.minusYears(1), TODAY.plusDays(5));
        Contract binhs = sign(binh, "HD-BINH", PROBATION, TODAY.minusDays(30), TODAY);
        assertEquals(List.of("HD-BINH", "HD-AN"), expiring(30));

        employeeService.resign(binh, TODAY);
        assertEquals(List.of("HD-AN"), expiring(30));
        employeeService.reinstate(binh, EmployeeStatus.ACTIVE);
        assertEquals(List.of("HD-BINH", "HD-AN"), expiring(30));

        // Hợp đồng kế tiếp không cần nối liền ngày; chính nó sắp hết hạn thì lại được nhắc
        sign(an, "HD-AN-2", INDEFINITE, TODAY.plusDays(10), null);
        sign(binh, "HD-BINH-2", FIXED_TERM, binhs.getEndDate().plusDays(1), TODAY.plusDays(20));
        assertEquals(List.of("HD-BINH-2"), expiring(30));
    }

    @Test
    void rehiredPeopleSignAgainOnceTheOldContractIsTerminated() {
        Contract old = sign(an, "HD-1", INDEFINITE, TODAY.minusYears(2), null);
        employeeService.resign(an, TODAY.minusDays(10));
        assertNull(contractRepo.findById(old.getId()).orElseThrow().getTerminatedOn());
        employeeService.reinstate(an, EmployeeStatus.ACTIVE);

        // Lỗi phải chỉ ra hợp đồng nào và cần làm gì
        ContractDTO next = dto(an, "HD-2", FIXED_TERM, TODAY.minusDays(9), TODAY.plusYears(1));
        rejected("hãy mở hợp đồng đó và ghi ngày chấm dứt trước ngày", next);
        rejected("HD-1", next);

        terminate(old, TODAY.minusDays(9));
        rejected("Trùng thời gian với hợp đồng HD-1", next);
        terminate(old, TODAY.minusDays(10));
        contractService.create(next);

        // Bỏ ngày chấm dứt thì hợp đồng cũ lại kéo dài và chồng lên hợp đồng mới
        assertThrows(BadRequestException.class, () -> terminate(old, null));
    }

    @Test
    void theTerminationDateStaysWithinTheContract() {
        LocalDate start = day(2026, 1, 1);
        LocalDate end = day(2026, 12, 31);
        Contract fixed = sign(an, "HD-1", FIXED_TERM, start, end);
        Contract open = sign(binh, "HD-2", INDEFINITE, start, null);
        for (Contract c : List.of(fixed, open)) {
            assertThrows(BadRequestException.class, () -> terminate(c, start.minusDays(1)));
            terminate(c, start);
        }
        assertThrows(BadRequestException.class, () -> terminate(fixed, end.plusDays(1)));
        terminate(fixed, end);
        terminate(open, day(2040, 1, 1));

        for (LocalDate date : List.of(start.minusDays(1), end.plusDays(1))) {
            assertThrows(DataIntegrityViolationException.class, () -> contractRepo.save(Contract.builder().employeeId(an)
                    .contractNumber("HD-3").type(FIXED_TERM).startDate(start).endDate(end).terminatedOn(date).build()));
        }
    }

    @Test
    void terminatedContractsLeaveTheExpiringListButPeopleStillWorkingAreFlagged() {
        Contract ans = sign(an, "HD-AN", FIXED_TERM, TODAY.minusYears(1), TODAY.plusDays(20));
        Contract binhs = sign(binh, "HD-BINH", INDEFINITE, TODAY.minusYears(1), null);
        assertEquals(List.of("HD-AN"), expiring(30));
        assertEquals(List.of(), terminated(30));

        terminate(ans, TODAY.minusDays(5));
        terminate(binhs, TODAY.plusDays(30));
        assertEquals(List.of(), expiring(30));
        assertEquals(List.of("HD-AN", "HD-BINH"), terminated(30));
        assertEquals(List.of("HD-AN"), terminated(29));

        // Ký mới hoặc nghỉ việc thì hết nhắc
        sign(an, "HD-AN-2", INDEFINITE, TODAY.minusDays(4), null);
        assertEquals(List.of("HD-BINH"), terminated(30));
        employeeService.resign(binh, TODAY);
        assertEquals(List.of(), terminated(30));
    }

    @Test
    void employeesWithContractsCannotBeDeleted() {
        Long contract = sign(an, "HD-1", INDEFINITE, day(2026, 1, 1), null).getId();
        assertThrows(BadRequestException.class, () -> employeeService.deleteEmployee(an));
        assertTrue(contractRepo.existsById(contract));

        contractService.delete(contract);
        employeeService.deleteEmployee(an);
        assertFalse(employeeRepo.existsById(an));
    }

    @Test
    void onlyAdminsAndHrReachContracts() throws Exception {
        Long id = sign(an, "HD-1", INDEFINITE, day(2026, 1, 1), null).getId();
        String body = """
                {"employeeId": %d, "contractNumber": "%s", "type": "FIXED_TERM", "startDate": "2026-01-01", "endDate": "2026-12-31"}""";

        for (String url : new String[]{"/contracts", "/contracts/expiring", "/contracts/terminated-without-successor"}) {
            mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
            mockMvc.perform(as("EMPLOYEE", get(url))).andExpect(status().isForbidden());
            mockMvc.perform(as("HR", get(url))).andExpect(status().isOk());
            mockMvc.perform(as("ADMIN", get(url))).andExpect(status().isOk());
        }
        mockMvc.perform(as("EMPLOYEE", post("/contracts")).content(body.formatted(binh, "HD-2"))).andExpect(status().isForbidden());
        mockMvc.perform(as("EMPLOYEE", put("/contracts/" + id)).content(body.formatted(an, "HD-1"))).andExpect(status().isForbidden());
        mockMvc.perform(as("EMPLOYEE", delete("/contracts/" + id))).andExpect(status().isForbidden());

        mockMvc.perform(as("HR", post("/contracts")).content(body.formatted(binh, "HD-2")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.endDate").value("2026-12-31"));
        mockMvc.perform(as("HR", put("/contracts/" + id)).content(body.formatted(an, "HD-1")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.type").value("FIXED_TERM"));
        mockMvc.perform(as("HR", delete("/contracts/" + id))).andExpect(status().isNoContent());
    }

    @Test
    void badRequestsAreExplained() throws Exception {
        mockMvc.perform(as("HR", post("/contracts")).content("{}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
        mockMvc.perform(as("HR", delete("/contracts/999999"))).andExpect(status().isNotFound());
        rejected("Nhân viên không tồn tại", dto(999999L, "HD-1", INDEFINITE, day(2026, 1, 1), null));
    }

    private MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return request.with(user(role.toLowerCase()).roles(role)).with(csrf()).contentType(MediaType.APPLICATION_JSON);
    }
}
