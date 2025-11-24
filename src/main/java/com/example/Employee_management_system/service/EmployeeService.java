package com.example.Employee_management_system.service;


import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeeResponseDTO;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    // Mapping method
    private EmployeeResponseDTO mapToResponse(Employee e) {
        return EmployeeResponseDTO.builder()
                .id(e.getId())
                .name(e.getName())
                .gender(e.getGender())
                .birthDate(e.getBirthDate())
                .phone(e.getPhone())
                .position(e.getPosition())
                .baseSalary(e.getBaseSalary())
                .hireDate(e.getHireDate())
                .build();
    }
    // CREATE
    public EmployeeResponseDTO createEmployee(EmployeeCreateDTO dto) {
        Employee employee = Employee.builder()
                .name(dto.getName())
                .gender(dto.getGender())
                .birthDate(dto.getBirthDate())
                .phone(dto.getPhone())
                .position(dto.getPosition())
                .baseSalary(dto.getBaseSalary())
                .hireDate(dto.getHireDate())
                .build();

        Employee saved = employeeRepository.save(employee);
        return mapToResponse(saved);
    }

    // UPDATE
    public EmployeeResponseDTO updateEmployee(Long id, EmployeeUpdateDTO dto) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy nhân viên!"));

        employee.setName(dto.getName());
        employee.setGender(dto.getGender());
        employee.setBirthDate(dto.getBirthDate());
        employee.setPhone(dto.getPhone());
        employee.setPosition(dto.getPosition());
        employee.setBaseSalary(dto.getBaseSalary());
        employee.setHireDate(dto.getHireDate());

        Employee saved = employeeRepository.save(employee);
        return mapToResponse(saved);
    }

    // DELETE
    public void deleteEmployee(Long id) {
        if (!employeeRepository.existsById(id)) {
            throw new RuntimeException("Nhân viên không tồn tại!");
        }
        employeeRepository.deleteById(id);
    }

    // GET ALL
    public List<EmployeeResponseDTO> getAllEmployees() {
        return employeeRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // GET BY ID
    public EmployeeResponseDTO getEmployeeById(Long id) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy nhân viên!"));
        return mapToResponse(employee);
    }


}