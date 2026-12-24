package com.example.Employee_management_system.util;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Cách viết tháng, giờ và số trong các file xuất ra và trong nhật ký, giống trên giao diện. */
public final class PayrollText {

    static final String DRAFT = "Bản nháp, chưa chốt lương";

    // Máy chủ trong Docker chạy giờ UTC
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private PayrollText() {
    }

    /** "2026-09" -> "9/2026" */
    public static String month(String month) {
        return Integer.parseInt(month.substring(5)) + "/" + month.substring(0, 4);
    }

    public static String dateTime(Instant time) {
        return DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").format(time.atZone(ZONE));
    }

    static String date(Instant time) {
        return DateTimeFormatter.ofPattern("dd/MM/yyyy").format(time.atZone(ZONE));
    }

    /** 2026-11-02 -> "02/11/2026" */
    public static String date(LocalDate date) {
        return DateTimeFormatter.ofPattern("dd/MM/yyyy").format(date);
    }

    /** 9230769 -> "9.230.769"; 5.5 -> "5,5" */
    public static String number(Number value) {
        NumberFormat format = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
        format.setMaximumFractionDigits(2);
        return format.format(value);
    }

    /** Danh sách tên trong thông báo lỗi, tối đa 5 người: "An, Bình và 3 người khác" */
    public static String names(List<String> names) {
        return names.size() <= 5 ? String.join(", ", names)
                : String.join(", ", names.subList(0, 5)) + " và " + (names.size() - 5) + " người khác";
    }
}
