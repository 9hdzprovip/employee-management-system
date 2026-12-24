package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.HolidayDTO;
import com.example.Employee_management_system.entity.Holiday;
import com.example.Employee_management_system.service.HolidayService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/holidays")
@RequiredArgsConstructor
public class HolidayController {

    private final HolidayService holidayService;

    @GetMapping
    public List<Holiday> getByYear(@RequestParam int year) {
        return holidayService.getByYear(year);
    }

    @PostMapping
    public Holiday create(@Valid @RequestBody HolidayDTO dto) {
        return holidayService.create(dto);
    }

    /** Chép các ngày cố định theo dương lịch (HolidayService.FIXED_DAYS) từ năm trước sang năm year */
    @PostMapping("/copy-fixed")
    public List<Holiday> copyFixedDays(@RequestParam int year) {
        return holidayService.copyFixedDays(year);
    }

    @PutMapping("/{id}")
    public Holiday update(@PathVariable Long id, @Valid @RequestBody HolidayDTO dto) {
        return holidayService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        holidayService.delete(id);
    }
}
