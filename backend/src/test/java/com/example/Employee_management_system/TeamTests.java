package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.dto.DepartmentDTO;
import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.exception.ForbiddenException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.AttendanceDayRepository;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.ContractRepository;
import com.example.Employee_management_system.repository.DepartmentRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.AttendanceService;
import com.example.Employee_management_system.service.DepartmentService;
import com.example.Employee_management_system.service.EmployeeService;
import com.example.Employee_management_system.service.TeamAccessService;
import com.example.Employee_management_system.service.TeamAccessService.SelfAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Lan là trưởng phòng Kinh doanh (có An) nhưng không thuộc phòng nào. Bình ở phòng Kỹ thuật.
@SpringBootTest
@AutoConfigureMockMvc
class TeamTests {

    private static final String PASSWORD = "mat-khau-123";
    private static final String MONTH = "2026-11";

    @Autowired private MockMvc mockMvc;
    @Autowired private TeamAccessService teamAccess;
    @Autowired private AccountService accountService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private DepartmentService departmentService;
    @Autowired private EmployeeService employeeService;
    @Autowired private AccountRepository accountRepo;
    @Autowired private AttendanceDayRepository dayRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private ContractRepository contractRepo;
    @Autowired private DepartmentRepository departmentRepo;
    @Autowired private EmployeeRepository employeeRepo;

    private Long sales;
    private Long tech;
    private Long lan;
    private Long an;
    private Long binh;
    private Long lanAccount;

    @BeforeEach
    void setUp() {
        accountRepo.deleteAll();
        contractRepo.deleteAll();
        dayRepo.deleteAll();
        attendanceRepo.deleteAll();
        employeeRepo.deleteAll();
        departmentRepo.deleteAll();
        sales = departmentService.create(new DepartmentDTO("Kinh doanh", null)).getId();
        tech = departmentService.create(new DepartmentDTO("Kỹ thuật", null)).getId();
        lan = hire("Lan", "0900000001", null);
        an = hire("An", "0900000002", sales);
        binh = hire("Bình", "0900000003", tech);
        setManager(sales, lan);
        lanAccount = createAccount("lan", Role.EMPLOYEE, lan);
        createAccount("an", Role.EMPLOYEE, an);
        attendanceService.processAttendance(List.of(
                new DailyRecord(lan, LocalDate.of(2026, 11, 2), "WORK", 0.0),
                new DailyRecord(an, LocalDate.of(2026, 11, 2), "WORK", 2.0),
                new DailyRecord(an, LocalDate.of(2026, 11, 3), "LEAVE", 0.0),
                new DailyRecord(binh, LocalDate.of(2026, 11, 2), "ABSENT", 0.0)), MONTH);
    }

    private Long hire(String name, String phone, Long departmentId) {
        return employeeService.createEmployee(EmployeeCreateDTO.builder().name(name).gender("Nam").phone(phone)
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Nhân viên")
                .baseSalary(BigDecimal.valueOf(1000)).departmentId(departmentId).build()).getId();
    }

    private Long createAccount(String username, Role role, Long employeeId) {
        return accountService.create(new AccountCreateDTO(username, PASSWORD, role, employeeId)).getId();
    }

    private void setManager(Long departmentId, Long managerId) {
        String name = departmentRepo.findById(departmentId).orElseThrow().getName();
        departmentService.update(departmentId, new DepartmentDTO(name, managerId));
    }

    private void moveTo(Long employeeId, Long departmentId) {
        employeeService.updateEmployee(employeeId, EmployeeUpdateDTO.builder().departmentId(departmentId).build());
    }

    private MockHttpSession login(String username) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/auth/login").with(csrf())
                        .param("username", username).param("password", PASSWORD))
                .andExpect(status().isNoContent()).andReturn().getRequest().getSession();
    }

    private ResultActions members(MockHttpSession session) throws Exception {
        return mockMvc.perform(get("/team/members").session(session));
    }

    private ResultActions attendance(MockHttpSession session) throws Exception {
        return mockMvc.perform(get("/team/attendance").session(session).param("month", MONTH));
    }

    private ResultActions days(MockHttpSession session, Long employeeId) throws Exception {
        return mockMvc.perform(get("/team/attendance/days").session(session)
                .param("employeeId", employeeId.toString()).param("month", MONTH));
    }

    @Test
    void aManagerSeesOnlyTheirOwnTeam() throws Exception {
        MockHttpSession session = login("lan");
        members(session).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("An")))
                .andExpect(jsonPath("$[0].departmentName").value("Kinh doanh"));
        attendance(session).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value(an))
                .andExpect(jsonPath("$[0].leaveDays").value(1));
        days(session, an).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].note").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].editedBy").doesNotHaveJsonPath());
    }

    /** Liệt kê đủ các trường, để ai thêm trường mới phải tự hỏi trưởng phòng có được xem không. */
    @Test
    void membersCarryNoSalaryOrPrivateFields() throws Exception {
        members(login("lan")).andExpect(jsonPath("$[0].baseSalary").doesNotExist())
                .andExpect(jsonPath("$[0].keys()", containsInAnyOrder("id", "name", "position",
                        "departmentId", "departmentName", "hireDate", "status", "lastWorkDate")));
    }

    @Test
    void outsidersLookTheSameAsMissingEmployees() throws Exception {
        MockHttpSession session = login("lan");
        String message = "Không có nhân viên này trong phòng bạn quản lý";
        // Bình ở phòng khác, 999999 không tồn tại, Lan không thuộc phòng mình quản lý
        for (Long id : new Long[]{binh, 999_999L, lan}) {
            days(session, id).andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value(message));
        }
    }

    @Test
    void managingADepartmentOpensNoHrPages() throws Exception {
        MockHttpSession session = login("lan");
        for (String url : new String[]{"/employees", "/employees/" + an, "/employees/" + an + "/profile",
                "/employees/" + an + "/base-salaries", "/attendance?month=" + MONTH, "/salary?month=" + MONTH, "/contracts"}) {
            mockMvc.perform(get(url).session(session)).andExpect(status().isForbidden());
        }
    }

    @Test
    void peopleWhoManageNothingAreRefused() throws Exception {
        createAccount("hr", Role.HR, null);
        for (String username : new String[]{"an", "hr"}) {
            MockHttpSession session = login(username);
            members(session).andExpect(status().isForbidden()).andExpect(jsonPath("$.error").exists());
            attendance(session).andExpect(status().isForbidden());
            days(session, an).andExpect(status().isForbidden());
            days(session, 999_999L).andExpect(status().isForbidden());
            mockMvc.perform(get("/auth/me").session(session)).andExpect(jsonPath("$.managesTeam").value(false));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/team/members", "/team/attendance?month=2026-11", "/team/attendance/days?month=2026-11&employeeId=1"})
    void anonymousUsersAreRefused(String url) throws Exception {
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
    }

    @Test
    void changingTheManagerAppliesToOpenSessions() throws Exception {
        MockHttpSession lanSession = login("lan");
        MockHttpSession anSession = login("an");
        mockMvc.perform(get("/auth/me").session(lanSession))
                .andExpect(jsonPath("$.username").value("lan"))
                .andExpect(jsonPath("$.managesTeam").value(true));

        setManager(sales, an);
        members(lanSession).andExpect(status().isForbidden());
        days(lanSession, an).andExpect(status().isForbidden());
        mockMvc.perform(get("/auth/me").session(lanSession)).andExpect(jsonPath("$.managesTeam").value(false));
        members(anSession).andExpect(status().isOk());
        mockMvc.perform(get("/auth/me").session(anSession)).andExpect(jsonPath("$.managesTeam").value(true));
    }

    @Test
    void movingAnEmployeeChangesWhoSeesThem() throws Exception {
        MockHttpSession session = login("lan");
        moveTo(an, tech);
        members(session).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        attendance(session).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        days(session, an).andExpect(status().isNotFound());
    }

    @Test
    void oneManagerCanRunTwoDepartments() throws Exception {
        setManager(tech, lan);
        MockHttpSession session = login("lan");
        members(session).andExpect(jsonPath("$[*].name", contains("An", "Bình")))
                .andExpect(jsonPath("$[*].departmentName", contains("Kinh doanh", "Kỹ thuật")));
        attendance(session).andExpect(jsonPath("$.length()").value(2));
        days(session, binh).andExpect(status().isOk());

        setManager(sales, null);
        members(session).andExpect(jsonPath("$[*].name", contains("Bình")));
    }

    @Test
    void anHrAccountHasTheRightsUntilItsOwnerResigns() throws Exception {
        createAccount("binh", Role.HR, binh);
        setManager(tech, binh);
        MockHttpSession session = login("binh");
        members(session).andExpect(jsonPath("$[*].name", contains("Bình")));

        // Tài khoản HR không tự khóa khi nghỉ việc, nên chỉ quyền trưởng phòng mất đi
        employeeService.resign(binh, LocalDate.of(2026, 11, 30));
        members(session).andExpect(status().isForbidden());
    }

    @Test
    void resignedMembersStayVisibleForOldMonths() throws Exception {
        employeeService.resign(an, LocalDate.of(2026, 11, 30));
        MockHttpSession session = login("lan");
        members(session).andExpect(jsonPath("$[0].status").value("RESIGNED"))
                .andExpect(jsonPath("$[0].lastWorkDate").value("2026-11-30"));
        attendance(session).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void managersActOnThemselvesOnlyWhenAllowed() {
        moveTo(lan, sales);
        assertEquals(lan, teamAccess.requireManagedEmployee(lanAccount, lan, SelfAccess.ALLOWED).getId());
        assertThrows(ForbiddenException.class, () -> teamAccess.requireManagedEmployee(lanAccount, lan, SelfAccess.DENIED));
        assertEquals(an, teamAccess.requireManagedEmployee(lanAccount, an, SelfAccess.DENIED).getId());
        assertThrows(NotFoundException.class, () -> teamAccess.requireManagedEmployee(lanAccount, binh, SelfAccess.DENIED));

        assertEquals(List.of(lan, an), ids(SelfAccess.ALLOWED));
        assertEquals(List.of(an), ids(SelfAccess.DENIED));
    }

    private List<Long> ids(SelfAccess self) {
        return teamAccess.getManagedEmployees(lanAccount, self).stream().map(Employee::getId).toList();
    }
}
