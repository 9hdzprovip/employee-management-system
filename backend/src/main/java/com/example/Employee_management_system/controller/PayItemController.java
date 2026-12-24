package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.PayItemDTO;
import com.example.Employee_management_system.entity.PayItem;
import com.example.Employee_management_system.service.PayItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/employees/{employeeId}/pay-items")
@RequiredArgsConstructor
public class PayItemController {

    private final PayItemService payItems;

    @GetMapping
    public List<PayItem> getAll(@PathVariable Long employeeId) {
        return payItems.getAll(employeeId);
    }

    @PostMapping
    public PayItem create(@PathVariable Long employeeId, @Valid @RequestBody PayItemDTO dto) {
        return payItems.create(employeeId, dto);
    }

    @PutMapping("/{id}")
    public PayItem update(@PathVariable Long employeeId, @PathVariable Long id, @Valid @RequestBody PayItemDTO dto) {
        return payItems.update(employeeId, id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long employeeId, @PathVariable Long id) {
        payItems.delete(employeeId, id);
    }
}
