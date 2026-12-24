package com.example.Employee_management_system.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/** Giờ làm việc chung của công ty, chỉ có một dòng. Chỉ dùng cho ca ngày. */
@Entity
@Table(name = "work_schedule")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkSchedule {
    public static final int ID = 1;

    @Id
    @JsonIgnore
    @Builder.Default
    private Integer id = ID;
    @NotNull(message = "Giờ bắt đầu không được để trống")
    private LocalTime startTime;
    @NotNull(message = "Giờ kết thúc không được để trống")
    private LocalTime endTime;
    @NotNull(message = "Số phút cho phép không được để trống")
    @Min(value = 0, message = "Số phút cho phép phải từ 0 đến 120")
    @Max(value = 120, message = "Số phút cho phép phải từ 0 đến 120")
    private Integer lateTolerance;
    /** Các thứ làm việc: 1 là thứ hai, 7 là chủ nhật */
    @NotNull(message = "Chọn ít nhất một ngày làm việc")
    @Pattern(regexp = "(?=.)1?2?3?4?5?6?7?", message = "Ngày làm việc phải là các số từ 1 (thứ hai) đến 7 (chủ nhật), tăng dần")
    private String workingDays;

    public boolean isWorkingDay(LocalDate date) {
        return isWorkingDay(workingDays, date);
    }

    public static boolean isWorkingDay(String workingDays, LocalDate date) {
        return workingDays.contains(String.valueOf(date.getDayOfWeek().getValue()));
    }

    /** Ngày nghỉ trong tuần không có giờ bắt đầu nên không tính muộn hay sớm. */
    public int lateMinutes(LocalDate date, LocalTime checkIn) {
        return checkIn == null || !isWorkingDay(date) ? 0 : beyondTolerance(startTime, checkIn);
    }

    public int earlyMinutes(LocalDate date, LocalTime checkOut) {
        return checkOut == null || !isWorkingDay(date) ? 0 : beyondTolerance(checkOut, endTime);
    }

    /** Một lần chấm duy nhất gần giờ về hơn thì coi là giờ ra, để không báo muộn nửa ngày. */
    public boolean isCloserToEnd(LocalTime time) {
        return Math.abs(ChronoUnit.SECONDS.between(time, endTime)) < Math.abs(ChronoUnit.SECONDS.between(time, startTime));
    }

    private int beyondTolerance(LocalTime from, LocalTime to) {
        int minutes = (int) ChronoUnit.MINUTES.between(from, to);
        return minutes > lateTolerance ? minutes : 0;
    }
}
