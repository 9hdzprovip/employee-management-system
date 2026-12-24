package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.DepartmentDTO;
import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.DepartmentRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.service.DepartmentService;
import com.example.Employee_management_system.service.EmployeeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DepartmentTests {

    @Autowired private DepartmentService departmentService;
    @Autowired private EmployeeService employeeService;
    @Autowired private DepartmentRepository departmentRepo;
    @Autowired private EmployeeRepository employeeRepo;

    private Long sales;

    @BeforeEach
    void setUp() {
        employeeRepo.deleteAll();
        departmentRepo.deleteAll();
        sales = departmentService.create(new DepartmentDTO("Kinh doanh", null)).getId();
    }

    private Long hire(String phone, Long departmentId) {
        return employeeService.createEmployee(EmployeeCreateDTO.builder().name("An").gender("Nam").phone(phone)
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Nhân viên")
                .baseSalary(BigDecimal.valueOf(1000)).departmentId(departmentId).build()).getId();
    }

    @Test
    void namesAreUniqueIgnoringCaseAndSpaces() {
        assertThrows(BadRequestException.class, () -> departmentService.create(new DepartmentDTO(" kinh DOANH ", null)));
        assertEquals("Kinh Doanh", departmentService.update(sales, new DepartmentDTO("Kinh Doanh ", null)).getName());
    }

    @Test
    void aDepartmentWithWorkingEmployeesCannotBeDeleted() {
        Long an = hire("0900000001", sales);
        assertThrows(BadRequestException.class, () -> departmentService.delete(sales));

        employeeService.resign(an, LocalDate.of(2026, 11, 30));
        departmentService.delete(sales);
        assertNull(employeeService.getEmployeeById(an).getDepartmentId());
    }

    @Test
    void resigningLeavesTheManagerSeatEmpty() {
        Long an = hire("0900000001", sales);
        departmentService.update(sales, new DepartmentDTO("Kinh doanh", an));
        employeeService.resign(an, LocalDate.of(2026, 11, 30));

        assertNull(departmentRepo.findById(sales).orElseThrow().getManagerId());
        assertThrows(BadRequestException.class, () -> departmentService.update(sales, new DepartmentDTO("Kinh doanh", an)));
    }

    @Test
    void employeesMoveOnlyToExistingDepartments() {
        Long an = hire("0900000001", null);
        assertThrows(BadRequestException.class, () -> hire("0900000002", 999L));
        assertThrows(BadRequestException.class,
                () -> employeeService.updateEmployee(an, EmployeeUpdateDTO.builder().departmentId(999L).build()));
        assertEquals(sales, employeeService.updateEmployee(an, EmployeeUpdateDTO.builder().departmentId(sales).build())
                .getDepartmentId());
        assertNull(employeeService.updateEmployee(an, EmployeeUpdateDTO.builder()
                .departmentId(EmployeeUpdateDTO.NO_DEPARTMENT).build()).getDepartmentId());
    }
}
