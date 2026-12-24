package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeePayItemDTO;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.*;
import com.example.Employee_management_system.service.EmployeeService;
import com.example.Employee_management_system.service.PayItemService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Thêm và xóa phụ cấp, thưởng, khấu trừ cho nhiều người. Không @Transactional, để kiểm tra việc hoàn tác thật. */
@SpringBootTest
@AutoConfigureMockMvc
class PayItemBatchTests {

    private static final String CLOSED = "2026-11";
    private static final String OPEN = "2026-12";

    @Autowired private MockMvc mockMvc;
    @Autowired private PayItemService payItems;
    @Autowired private EmployeeService employeeService;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private PayItemRepository itemRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;
    @Autowired private JdbcTemplate jdbc;

    private Long an;
    private Long binh;

    @BeforeEach
    void setUp() {
        cleanUp();
        an = employee("An", "0900000001");
        binh = employee("Bình", "0900000002");
        jdbc.update("DELETE FROM audit_logs");
    }

    @AfterEach
    void cleanUp() {
        salaryRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        itemRepo.deleteAll();
        jdbc.update("DELETE FROM contracts");
        employeeRepo.deleteAll();
    }

    private Long employee(String name, String phone) {
        return employeeService.createEmployee(EmployeeCreateDTO.builder().name(name).gender("Nam").phone(phone)
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Nhân viên")
                .baseSalary(BigDecimal.valueOf(10_000_000)).build()).getId();
    }

    private static EmployeePayItemDTO bonus(Long employeeId, long amount, String from, String to) {
        EmployeePayItemDTO dto = new EmployeePayItemDTO();
        dto.setEmployeeId(employeeId);
        dto.setKind(PayItemKind.BONUS);
        dto.setName("Thưởng Tết");
        dto.setAmount(BigDecimal.valueOf(amount));
        dto.setStartMonth(from);
        dto.setEndMonth(to);
        dto.setTaxable(true);
        dto.setPartOfWage(true);
        return dto;
    }

    /** Tháng CLOSED đã chốt, và chỉ những người này có lương tháng đó */
    private void closeFor(Long... employeeIds) {
        for (Long id : employeeIds) {
            salaryRepo.save(SalaryMonthly.builder().employeeId(id).month(CLOSED).baseSalary(BigDecimal.TEN)
                    .overtimeSalary(BigDecimal.ZERO).absentPenalty(BigDecimal.ZERO).finalSalary(BigDecimal.TEN).build());
        }
        payrollMonthRepo.save(PayrollMonth.builder().month(CLOSED).closedBy("hr").closedAt(Instant.now()).build());
    }

    private int audits() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs", Integer.class);
    }

    private String rejected(Runnable action) {
        long before = itemRepo.count();
        int auditsBefore = audits();
        String message = assertThrows(BadRequestException.class, action::run).getMessage();
        assertEquals(before, itemRepo.count(), "Bị từ chối thì không được lưu gì");
        assertEquals(auditsBefore, audits());
        return message;
    }

    @Test
    void addsOneItemPerPersonWithTheirOwnAmount() {
        List<PayItem> saved = payItems.createAll(List.of(bonus(binh, 2_000_000, OPEN, OPEN), bonus(an, 1_000_000, OPEN, OPEN)));
        assertEquals(2, saved.size());
        assertEquals(0, payItems.getAll(an).get(0).getAmount().compareTo(BigDecimal.valueOf(1_000_000)));
        assertEquals(0, payItems.getAll(binh).get(0).getAmount().compareTo(BigDecimal.valueOf(2_000_000)));
        assertFalse(saved.get(0).isPartOfWage(), "Thưởng không tính vào lương đóng bảo hiểm");
        assertEquals(List.of("An", "Bình"), jdbc.queryForList(
                "SELECT target FROM audit_logs WHERE action = 'PAY_ITEM_ADDED' ORDER BY target", String.class).stream()
                .map(target -> target.split(" ")[0]).toList());
    }

    @Test
    void sendingTheSameItemTwiceIsRejected() {
        payItems.createAll(List.of(bonus(an, 1_000_000, OPEN, OPEN)));
        String message = rejected(() -> payItems.createAll(List.of(bonus(an, 5, "2026-10", null), bonus(binh, 5, "2026-10", null))));
        assertTrue(message.contains("An") && !message.contains("Bình"), message);

        EmployeePayItemDTO upperCase = bonus(an, 5, OPEN, null);
        upperCase.setName("THƯỞNG TẾT");
        rejected(() -> payItems.createAll(List.of(upperCase)));

        // Khoản của năm sau, hoặc khoản khác loại, thì không phải là gửi trùng
        payItems.createAll(List.of(bonus(an, 5, "2027-01", null)));
        EmployeePayItemDTO allowance = bonus(an, 5, OPEN, OPEN);
        allowance.setKind(PayItemKind.ALLOWANCE);
        payItems.createAll(List.of(allowance));
        assertEquals(3, payItems.getAll(an).size());
    }

    @Test
    void aClosedMonthOfOnePersonStopsTheWholeBatch() {
        closeFor(an);
        String message = rejected(() -> payItems.createAll(List.of(bonus(binh, 1, CLOSED, CLOSED), bonus(an, 1, CLOSED, CLOSED))));
        assertTrue(message.contains(CLOSED) && message.contains("An") && !message.contains("Bình"), message);

        // Bình không có lương trong tháng đã chốt; An thì nhận từ tháng sau
        payItems.createAll(List.of(bonus(binh, 1, CLOSED, CLOSED)));
        payItems.createAll(List.of(bonus(an, 1, OPEN, null)));
    }

    @Test
    void rejectsBadLists() {
        rejected(() -> payItems.createAll(List.of(bonus(an, 1, OPEN, OPEN), bonus(an, 2, OPEN, OPEN))));
        rejected(() -> payItems.createAll(List.of(bonus(an, 1, OPEN, OPEN), bonus(binh, 1, OPEN, CLOSED))));
        assertThrows(NotFoundException.class, () -> payItems.createAll(List.of(bonus(an, 1, OPEN, OPEN), bonus(binh + 1000, 1, OPEN, OPEN))));
        assertEquals(0, itemRepo.count());
    }

    @Test
    void deletesAllOrNothing() {
        Set<Long> ids = payItems.createAll(List.of(bonus(an, 1, OPEN, OPEN), bonus(binh, 1, OPEN, OPEN))).stream()
                .map(PayItem::getId).collect(Collectors.toSet());
        Long missing = ids.stream().mapToLong(Long::longValue).max().orElseThrow() + 1000;
        rejected(() -> payItems.deleteAll(Set.of(ids.iterator().next(), missing)));

        payItems.deleteAll(ids);
        assertEquals(0, itemRepo.count());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action = 'PAY_ITEM_DELETED'", Integer.class));
    }

    @Test
    void cannotDeleteAnItemPaidInAClosedMonth() {
        Set<Long> ids = payItems.createAll(List.of(bonus(an, 1, CLOSED, null), bonus(binh, 1, CLOSED, null))).stream()
                .map(PayItem::getId).collect(Collectors.toSet());
        closeFor(an, binh);
        String message = rejected(() -> payItems.deleteAll(ids));
        assertTrue(message.contains("An, Bình"), message);
    }

    @Test
    void api() throws Exception {
        String url = "/employees/pay-items";
        String item = "{\"employeeId\":" + an + ",\"kind\":\"BONUS\",\"name\":\" Thưởng Tết \",\"amount\":1000000,\"startMonth\":\"2026-12\",\"endMonth\":\"2026-12\",\"taxable\":true}";
        String body = "{\"items\":[" + item + "]}";
        for (String bad : List.of("{\"items\":[]}", "{}", "{\"items\":[null]}", body.replace("1000000", "0"),
                body.replace("\"employeeId\":" + an + ",", ""), body.replace(" Thưởng Tết ", " "), body.replace("\"2026-12\",\"endMonth\"", "\"2026-13\",\"endMonth\""))) {
            mockMvc.perform(post(url).with(user("hr").roles("HR")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post(url).with(user("hr").roles("HR")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Thưởng Tết"));
        mockMvc.perform(get(url + "?month=2026-12").with(user("hr").roles("HR"))).andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get(url + "?month=2027-01").with(user("hr").roles("HR"))).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(url + "?month=12-2026").with(user("hr").roles("HR"))).andExpect(status().isBadRequest());

        String ids = "{\"ids\":[" + payItems.getAll(an).get(0).getId() + "]}";
        for (var request : List.of(get(url + "?month=2026-12"), post(url).content(body), post(url + "/delete").content(ids))) {
            mockMvc.perform(request.with(user("an").roles("EMPLOYEE")).with(csrf()).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post(url + "/delete").with(user("hr").roles("HR")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(url + "/delete").with(user("hr").roles("HR")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(ids))
                .andExpect(status().isNoContent());
        assertEquals(0, itemRepo.count());
    }
}
