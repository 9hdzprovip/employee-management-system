package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeeResponseDTO;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.dto.ResignDTO;
import com.example.Employee_management_system.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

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
    public EmployeeResponseDTO reinstate(@PathVariable Long id) {
        return employeeService.reinstate(id);
    }

    @DeleteMapping("/{id}")
    public String deleteEmployee(@PathVariable Long id) {
        employeeService.deleteEmployee(id);
        return "Xóa nhân viên thành công!";
    }
}