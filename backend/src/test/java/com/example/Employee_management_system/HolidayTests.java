package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.HolidayDTO;
import com.example.Employee_management_system.entity.Holiday;
import com.example.Employee_management_system.entity.PayrollMonth;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.HolidayRepository;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.service.HolidayService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class HolidayTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private HolidayService holidayService;
    @Autowired private HolidayRepository holidayRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;

    @BeforeEach
    @AfterEach
    void clean() {
        holidayRepo.deleteAll();
        payrollMonthRepo.deleteAll();
    }

    private static HolidayDTO dto(String date, String name) {
        return new HolidayDTO(LocalDate.parse(date), name);
    }

    private Long add(String date, String name) {
        return holidayService.create(dto(date, name)).getId();
    }

    private void close(String month) {
        payrollMonthRepo.save(PayrollMonth.builder().month(month).closedBy("boss").closedAt(Instant.now()).build());
    }

    private List<String> datesOf(int year) {
        return holidayService.getByYear(year).stream().map(h -> h.getDate().toString()).toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "HR"})
    void managersMaintainTheList(String role) throws Exception {
        mockMvc.perform(post("/holidays").with(user("a").roles(role)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"2026-09-02\",\"name\":\" Quốc khánh \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Quốc khánh"));
        Long id = holidayRepo.findAll().get(0).getId();

        mockMvc.perform(put("/holidays/" + id).with(user("a").roles(role)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":\"2026-09-01\",\"name\":\"Quốc khánh (ngày thứ hai)\"}")).andExpect(status().isOk());
        mockMvc.perform(get("/holidays?year=2026").with(user("a").roles(role)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].date").value("2026-09-01"))
                .andExpect(jsonPath("$[0].name").value("Quốc khánh (ngày thứ hai)"));

        mockMvc.perform(delete("/holidays/" + id).with(user("a").roles(role)).with(csrf())).andExpect(status().isNoContent());
        mockMvc.perform(delete("/holidays/" + id).with(user("a").roles(role)).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void employeesAndAnonymousUsersAreRejected() throws Exception {
        Long id = add("2026-09-02", "Quốc khánh");
        String body = "{\"date\":\"2026-01-01\",\"name\":\"Tết Dương lịch\"}";
        for (var request : List.of(get("/holidays?year=2026"), post("/holidays"), post("/holidays/copy-fixed?year=2027"),
                put("/holidays/" + id), delete("/holidays/" + id))) {
            mockMvc.perform(request.with(user("an").roles("EMPLOYEE")).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/holidays?year=2026")).andExpect(status().isUnauthorized());
        assertEquals(List.of("2026-09-02"), datesOf(2026));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"Quốc khánh\"}",
            "{\"date\":\"2026-09-02\",\"name\":\"  \"}",
            "{\"date\":\"2026-02-30\",\"name\":\"Không có ngày này\"}",
            "{\"date\":\"0026-09-02\",\"name\":\"Gõ nhầm năm\"}"})
    @WithMockUser(roles = "HR")
    void invalidHolidaysAreRejected(String body) throws Exception {
        mockMvc.perform(post("/holidays").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertEquals(0, holidayRepo.count());
    }

    @Test
    void aDateAppearsOnlyOnce() {
        Long first = add("2026-04-30", "Giải phóng miền Nam");
        Long second = add("2026-05-01", "Quốc tế Lao động");
        assertThrows(BadRequestException.class, () -> add("2026-04-30", "Tên khác"));
        assertThrows(BadRequestException.class, () -> holidayService.update(second, dto("2026-04-30", "Quốc tế Lao động")));

        // Chỉ sửa tên thì không tính là trùng với chính nó
        assertEquals("Ngày Thống nhất", holidayService.update(first, dto("2026-04-30", "Ngày Thống nhất")).getName());
        assertEquals(List.of("2026-04-30", "2026-05-01"), datesOf(2026));
    }

    @Test
    void yearsAndMonthsAreSeparate() {
        add("2025-12-31", "Cuối năm trước");
        add("2026-01-01", "Tết Dương lịch");
        add("2026-01-31", "Cuối tháng");
        add("2026-02-01", "Đầu tháng sau");
        add("2027-01-01", "Tết Dương lịch");

        assertEquals(List.of("2026-01-01", "2026-01-31", "2026-02-01"), datesOf(2026));
        assertEquals(Set.of(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)),
                holidayService.datesIn(YearMonth.of(2026, 1)));
        assertEquals(Set.of(), holidayService.datesIn(YearMonth.of(2026, 3)));
    }

    @Test
    void closedMonthsCannotChange() {
        Long closed = add("2026-04-30", "Giải phóng miền Nam");
        Long open = add("2026-05-01", "Quốc tế Lao động");
        close("2026-04");

        assertThrows(BadRequestException.class, () -> add("2026-04-27", "Giỗ Tổ"));
        assertThrows(BadRequestException.class, () -> holidayService.delete(closed));
        assertThrows(BadRequestException.class, () -> holidayService.update(closed, dto("2026-04-30", "Tên khác")));
        // Dời ngày ra khỏi tháng đã chốt hoặc vào tháng đã chốt đều bị chặn
        assertThrows(BadRequestException.class, () -> holidayService.update(closed, dto("2026-05-04", "Nghỉ bù")));
        assertThrows(BadRequestException.class, () -> holidayService.update(open, dto("2026-04-29", "Nghỉ bù")));
        assertEquals(List.of("2026-04-30", "2026-05-01"), datesOf(2026));

        holidayService.update(open, dto("2026-05-02", "Quốc tế Lao động"));
        holidayService.delete(open);
        assertThrows(NotFoundException.class, () -> holidayService.update(open, dto("2026-05-02", "Đã xóa")));
    }

    @Test
    void onlyFixedDaysAreCopiedAndExistingOnesAreKept() {
        add("2026-01-01", "Tết Dương lịch");
        add("2026-02-17", "Mùng 1 Tết");
        add("2026-04-30", "Giải phóng miền Nam");
        add("2026-05-01", "Quốc tế Lao động");
        add("2026-09-01", "Quốc khánh (ngày thứ hai)");
        add("2026-09-02", "Quốc khánh");
        add("2027-04-30", "Tên đã nhập");

        List<Holiday> added = holidayService.copyFixedDays(2027);
        assertEquals(List.of("Tết Dương lịch", "Quốc tế Lao động", "Quốc khánh"), added.stream().map(Holiday::getName).toList());
        assertEquals(List.of("2027-01-01", "2027-04-30", "2027-05-01", "2027-09-02"), datesOf(2027));
        assertEquals("Tên đã nhập", holidayService.getByYear(2027).get(1).getName());

        assertThrows(BadRequestException.class, () -> holidayService.copyFixedDays(2027));
        assertThrows(BadRequestException.class, () -> holidayService.copyFixedDays(2026));
    }

    @ParameterizedTest
    @CsvSource({"11-24, 2026", "07-27, 2027"})
    void newHolidaysAreCopiedOnlyFromTheirFirstYear(String day, int firstYear) {
        add(firstYear + "-" + day, "Ngày lễ mới");
        holidayService.copyFixedDays(firstYear + 1);
        assertEquals(List.of(firstYear + 1 + "-" + day), datesOf(firstYear + 1));

        // Nhập nhầm cho năm chưa được nghỉ thì không được lan sang năm sau
        int tooEarly = firstYear - 1;
        add(tooEarly - 1 + "-" + day, "Nhập nhầm");
        assertThrows(BadRequestException.class, () -> holidayService.copyFixedDays(tooEarly));
        add(tooEarly - 1 + "-09-02", "Quốc khánh");
        holidayService.copyFixedDays(tooEarly);
        assertEquals(List.of(tooEarly + "-09-02"), datesOf(tooEarly));
    }

    @Test
    void copyingIntoAClosedMonthAddsNothing() {
        add("2026-01-01", "Tết Dương lịch");
        add("2026-09-02", "Quốc khánh");
        close("2027-09");
        assertThrows(BadRequestException.class, () -> holidayService.copyFixedDays(2027));
        assertEquals(List.of(), datesOf(2027));
    }
}
