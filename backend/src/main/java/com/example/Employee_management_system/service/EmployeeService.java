package com.example.Employee_management_system.service;


import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeeResponseDTO;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final AccountRepository accountRepository;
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
        // Không cho trùng số điện thoại
        if (employeeRepository.existsByPhone(dto.getPhone())) {
            throw new RuntimeException("Số điện thoại đã tồn tại: " + dto.getPhone());
        }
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
        Employee emp = employeeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
        boolean changed = false;
        if (dto.getName() != null && !dto.getName().equals(emp.getName())) {
            emp.setName(dto.getName());
            changed = true;
        }
        if (dto.getGender() != null && !dto.getGender().equals(emp.getGender())) {
            emp.setGender(dto.getGender());
            changed = true;
        }
        if (dto.getBirthDate() != null && !dto.getBirthDate().equals(emp.getBirthDate())) {
            emp.setBirthDate(dto.getBirthDate());
            changed = true;
        }
        if (dto.getPhone() != null && !dto.getPhone().equals(emp.getPhone())) {
            if (employeeRepository.existsByPhoneAndIdNot(dto.getPhone(), id)) {
                throw new BadRequestException("Số điện thoại đã tồn tại: " + dto.getPhone());
            }
            emp.setPhone(dto.getPhone());
            changed = true;
        }
        if (dto.getPosition() != null && !dto.getPosition().equals(emp.getPosition())) {
            emp.setPosition(dto.getPosition());
            changed = true;
        }
        if (dto.getBaseSalary() != null && !dto.getBaseSalary().equals(emp.getBaseSalary())) {
            emp.setBaseSalary(dto.getBaseSalary());
            changed = true;
        }
        if (dto.getHireDate() != null && !dto.getHireDate().equals(emp.getHireDate())) {
            emp.setHireDate(dto.getHireDate());
            changed = true;
        }
        if (!changed) {
            throw new BadRequestException("Không có thay đổi nào để cập nhật!");
        }
        Employee saved = employeeRepository.save(emp);
        return mapToResponse(saved);
    }
    // DELETE
    @Transactional
    public void deleteEmployee(Long id) {
        if (!employeeRepository.existsById(id)) {
            throw new RuntimeException("Nhân viên không tồn tại!");
        }
        // Tài khoản ADMIN/HR vẫn giữ lại, database tự gỡ liên kết với nhân viên
        accountRepository.findByEmployeeId(id)
                .filter(account -> account.getRole() == Role.EMPLOYEE)
                .ifPresent(accountRepository::delete);
        employeeRepository.deleteById(id);
    }

    // GET ALL
    public List<EmployeeResponseDTO> getAllEmployees() {
        return employeeRepository.findAllByOrderByIdAsc()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // GET BY ID
    public EmployeeResponseDTO getEmployeeById(Long id) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
        return mapToResponse(employee);
    }

    public List<Employee> searchByName(String name) {
        return employeeRepository.findByNameContainingIgnoreCase(name);
    }
}
