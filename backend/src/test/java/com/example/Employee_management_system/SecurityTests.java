package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.AccountUpdateDTO;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import com.example.Employee_management_system.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Đăng nhập thật qua /auth/login để kiểm tra cả session
@SpringBootTest
@AutoConfigureMockMvc
class SecurityTests {

    private static final String PASSWORD = "mat-khau-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private AccountService accountService;
    @Autowired private AccountRepository accountRepo;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;

    private Long an;
    private Long binh;
    private Long bossId;
    private Long hrId;
    private Long anAccountId;

    @BeforeEach
    void setUp() {
        accountRepo.deleteAll();
        salaryRepo.deleteAll();
        employeeRepo.deleteAll();
        an = saveEmployee("An", "0900000001");
        binh = saveEmployee("Bình", "0900000002");
        bossId = accountService.create(new AccountCreateDTO("Boss", PASSWORD, Role.ADMIN, null)).getId();
        hrId = accountService.create(new AccountCreateDTO("hr", PASSWORD, Role.HR, null)).getId();
        anAccountId = accountService.create(new AccountCreateDTO("an", PASSWORD, Role.EMPLOYEE, an)).getId();
    }

    private Long saveEmployee(String name, String phone) {
        Long id = employeeRepo.save(Employee.builder().name(name).gender("Nam").phone(phone).position("Nhân viên")
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1))
                .baseSalary(1000.0).build()).getId();
        salaryRepo.save(SalaryMonthly.builder().employeeId(id).month("2026-11").baseSalary(1000.0)
                .overtimeSalary(0.0).absentPenalty(0.0).finalSalary(1000.0).build());
        return id;
    }

    private ResultActions tryLogin(String username, String password) throws Exception {
        return mockMvc.perform(post("/auth/login").with(csrf())
                .param("username", username).param("password", password));
    }

    private MockHttpSession login(String username) throws Exception {
        return (MockHttpSession) tryLogin(username, PASSWORD).andExpect(status().isNoContent())
                .andReturn().getRequest().getSession();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/employees", "/employees/1", "/attendance?month=2026-11", "/salary?month=2026-11",
            "/stats/employees/total", "/accounts", "/auth/me", "/me/salary", "/khong-ton-tai"})
    void anonymousUsersSeeNothing(String url) throws Exception {
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").exists());
    }

    @Test
    void loginIgnoresUsernameCaseAndHidesWhyItFailed() throws Exception {
        MockHttpSession session = login("BOSS");
        mockMvc.perform(get("/auth/me").session(session)).andExpect(jsonPath("$.username").value("boss"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        accountService.update(hrId, new AccountUpdateDTO(Role.HR, false, null), bossId);
        String message = "Tên đăng nhập hoặc mật khẩu không đúng";
        tryLogin("boss", "sai-mat-khau").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value(message));
        tryLogin("khong-co", PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value(message));
        tryLogin("hr", PASSWORD).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value(message));
    }

    @Test
    void changesNeedACsrfToken() throws Exception {
        mockMvc.perform(delete("/employees/" + an).session(login("boss"))).andExpect(status().isForbidden());
        assertTrue(employeeRepo.existsById(an));
    }

    @Test
    void hrManagesEmployeesButNotAccounts() throws Exception {
        MockHttpSession hr = login("hr");
        mockMvc.perform(get("/employees").session(hr)).andExpect(status().isOk());
        mockMvc.perform(get("/salary?month=2026-11").session(hr)).andExpect(status().isOk());
        mockMvc.perform(get("/accounts").session(hr)).andExpect(status().isForbidden());
        mockMvc.perform(put("/accounts/" + hrId).session(hr).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ADMIN\",\"enabled\":true}")).andExpect(status().isForbidden());
    }

    @Test
    void employeesSeeOnlyTheirOwnData() throws Exception {
        MockHttpSession session = login("an");
        for (String url : new String[]{"/employees", "/employees/" + binh, "/salary?month=2026-11",
                "/attendance?month=2026-11", "/stats/salary/total?month=2026-11", "/accounts"}) {
            mockMvc.perform(get(url).session(session)).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/me/profile").session(session)).andExpect(jsonPath("$.name").value("An"));
        mockMvc.perform(get("/me/salary").session(session).param("employeeId", binh.toString()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value(an));
    }

    @Test
    void lockingOrDemotingEndsTheSessionAtOnce() throws Exception {
        MockHttpSession hr = login("hr");
        accountService.update(hrId, new AccountUpdateDTO(Role.HR, false, null), bossId);
        mockMvc.perform(get("/employees").session(hr)).andExpect(status().isUnauthorized());
    }

    @Test
    void changingPasswordNeedsTheOldOneAndEndsSessions() throws Exception {
        MockHttpSession session = login("an");
        String body = "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}";
        mockMvc.perform(put("/auth/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("sai", "mat-khau-moi"))).andExpect(status().isBadRequest());
        mockMvc.perform(put("/auth/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted(PASSWORD, "ngan"))).andExpect(status().isBadRequest());
        mockMvc.perform(put("/auth/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted(PASSWORD, "mat-khau-moi"))).andExpect(status().isNoContent());

        mockMvc.perform(get("/auth/me").session(session)).andExpect(status().isUnauthorized());
        tryLogin("an", "mat-khau-moi").andExpect(status().isNoContent());
    }

    @Test
    void adminCannotLockThemselvesOut() throws Exception {
        MockHttpSession boss = login("boss");
        mockMvc.perform(put("/accounts/" + bossId).session(boss).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"HR\",\"enabled\":true}")).andExpect(status().isBadRequest());
        mockMvc.perform(delete("/accounts/" + bossId).session(boss).with(csrf())).andExpect(status().isBadRequest());
    }

    @Test
    void anEmployeeHasAtMostOneAccount() throws Exception {
        MockHttpSession boss = login("boss");
        String body = "{\"username\":\"%s\",\"password\":\"mat-khau-123\",\"role\":\"EMPLOYEE\",\"employeeId\":%s}";
        mockMvc.perform(post("/accounts").session(boss).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("an2", an))).andExpect(status().isBadRequest());
        mockMvc.perform(post("/accounts").session(boss).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("ai-do", "null"))).andExpect(status().isBadRequest());
        mockMvc.perform(post("/accounts").session(boss).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("binh", binh))).andExpect(status().isOk());
    }

    @Test
    void deletingAnEmployeeRemovesOnlyTheirEmployeeAccount() throws Exception {
        accountService.update(hrId, new AccountUpdateDTO(Role.HR, true, binh), bossId);
        MockHttpSession boss = login("boss");
        mockMvc.perform(delete("/employees/" + an).session(boss).with(csrf())).andExpect(status().isOk());
        mockMvc.perform(delete("/employees/" + binh).session(boss).with(csrf())).andExpect(status().isOk());

        assertFalse(accountRepo.existsById(anAccountId));
        assertTrue(accountRepo.findById(hrId).orElseThrow().getEmployeeId() == null);
    }
}
