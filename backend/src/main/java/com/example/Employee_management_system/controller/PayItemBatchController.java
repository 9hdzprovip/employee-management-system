package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.PayItemBatchDTO;
import com.example.Employee_management_system.dto.PayItemIdsDTO;
import com.example.Employee_management_system.entity.PayItem;
import com.example.Employee_management_system.service.PayItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Phụ cấp, thưởng và khấu trừ của nhiều người cùng lúc. Của từng người thì xem PayItemController. */
@RestController
@RequestMapping("/employees/pay-items")
@RequiredArgsConstructor
public class PayItemBatchController {

    private final PayItemService payItems;

    /** Mọi khoản được tính trong một tháng */
    @GetMapping
    public List<PayItem> getByMonth(@RequestParam String month) {
        return payItems.getByMonth(month);
    }

    @PostMapping
    public List<PayItem> create(@Valid @RequestBody PayItemBatchDTO dto) {
        return payItems.createAll(dto.items());
    }

    // Không dùng DELETE vì danh sách mã nằm trong body
    @PostMapping("/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Valid @RequestBody PayItemIdsDTO dto) {
        payItems.deleteAll(dto.ids());
    }
}
