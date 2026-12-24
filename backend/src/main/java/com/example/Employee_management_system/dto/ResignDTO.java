package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResignDTO {
    @NotNull(message = "Ngày làm việc cuối cùng không được để trống")
    @PastOrPresent(message = "Ngày làm việc cuối cùng không được ở tương lai")
    private LocalDate lastWorkDate;
}
