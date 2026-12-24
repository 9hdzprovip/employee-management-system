package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.ContractDTO;
import com.example.Employee_management_system.entity.Contract;
import com.example.Employee_management_system.service.ContractService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractService contractService;

    @GetMapping
    public List<Contract> getAll() {
        return contractService.getAll();
    }

    /** Sắp hết hạn trong số ngày tới, và đã quá hạn mà chưa ký mới */
    @GetMapping("/expiring")
    public List<Contract> getExpiring(@RequestParam(defaultValue = "30") int days) {
        return contractService.getExpiring(days);
    }

    /** Đã chấm dứt (hoặc sẽ chấm dứt trong số ngày tới) mà người đó vẫn làm việc và chưa ký mới */
    @GetMapping("/terminated-without-successor")
    public List<Contract> getTerminatedWithoutSuccessor(@RequestParam(defaultValue = "30") int days) {
        return contractService.getTerminatedWithoutSuccessor(days);
    }

    @PostMapping
    public Contract create(@Valid @RequestBody ContractDTO dto) {
        return contractService.create(dto);
    }

    @PutMapping("/{id}")
    public Contract update(@PathVariable Long id, @Valid @RequestBody ContractDTO dto) {
        return contractService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        contractService.delete(id);
    }
}
