package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.BaseSalaryDTO;
import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeeResponseDTO;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.dto.ReinstateDTO;
import com.example.Employee_management_system.dto.ResignDTO;
import com.example.Employee_management_system.entity.BaseSalary;
import com.example.Employee_management_system.service.BaseSalaryService;
import com.example.Employee_management_system.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;
    private final BaseSalaryService baseSalaryService;

    @PostMapping
    public EmployeeResponseDTO createEmployee(@Valid @RequestBody EmployeeCreateDTO dto) {
        return employeeService.createEmployee(dto);
    }

    @GetMapping
    public List<EmployeeResponseDTO> getAllEmployees() {
        return employeeService.getAllEmployees();
    }

    @GetMapping("/{id}")
    public EmployeeResponseDTO getEmployee(@PathVariable Long id) {
        return employeeService.getEmployeeById(id);
    }

    @GetMapping("/search")
    public ResponseEntity<?> searchEmployees(@RequestParam String name) {
        return ResponseEntity.ok(employeeService.searchByName(name));
    }


    @PutMapping("/{id}")
    public EmployeeResponseDTO updateEmployee(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeUpdateDTO dto) {
        return employeeService.updateEmployee(id, dto);
    }

    @PostMapping("/{id}/resign")
    public EmployeeResponseDTO resign(@PathVariable Long id, @Valid @RequestBody ResignDTO dto) {
        return employeeService.resign(id, dto.getLastWorkDate());
    }

    @PostMapping("/{id}/reinstate")
    public EmployeeResponseDTO reinstate(@PathVariable Long id, @Valid @RequestBody ReinstateDTO dto) {
        return employeeService.reinstate(id, dto.getStatus());
    }

    @GetMapping("/{id}/base-salaries")
    public List<BaseSalary> getBaseSalaries(@PathVariable Long id) {
        return baseSalaryService.getHistory(id);
    }

    @PutMapping("/{id}/base-salaries")
    public BaseSalary saveBaseSalary(@PathVariable Long id, @Valid @RequestBody BaseSalaryDTO dto) {
        return baseSalaryService.save(id, dto);
    }

    @DeleteMapping("/{id}/base-salaries/{effectiveMonth}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBaseSalary(@PathVariable Long id, @PathVariable String effectiveMonth) {
        baseSalaryService.delete(id, effectiveMonth);
    }

    @DeleteMapping("/{id}")
    public String deleteEmployee(@PathVariable Long id) {
        employeeService.deleteEmployee(id);
        return "Xóa nhân viên thành công!";
    }
}