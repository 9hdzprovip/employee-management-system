package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AttendanceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceDayEditDTO {
    @NotNull(message = "Chưa chọn nhân viên")
    private Long employeeId;

    @NotNull(message = "Ngày không được để trống")
    private LocalDate date;

    @NotNull(message = "Trạng thái không được để trống")
    private AttendanceStatus status;

    private LocalTime checkIn;
    private LocalTime checkOut;
    // Bỏ trống thì là 0
    private Double overtimeHours;

    @NotBlank(message = "Cần ghi chú lý do sửa")
    @Size(max = 200, message = "Ghi chú tối đa 200 ký tự")
    private String note;
}
