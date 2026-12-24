package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class HolidayDTO {
    @NotNull(message = "Ngày lễ không được để trống")
    private LocalDate date;

    @NotBlank(message = "Tên ngày lễ không được để trống")
    @Size(max = 100, message = "Tên ngày lễ dài tối đa 100 ký tự")
    private String name;

    /** Ngày nghỉ bù. Không gửi thì là ngày lễ */
    private boolean compensatory;

    public HolidayDTO(LocalDate date, String name) {
        this(date, name, false);
    }
}
