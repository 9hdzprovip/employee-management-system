package com.example.Employee_management_system.util;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Cách viết tháng, giờ và số trong các file xuất ra, giống trên giao diện. */
final class PayrollText {

    static final String DRAFT = "Bản nháp, chưa chốt lương";

    // Máy chủ trong Docker chạy giờ UTC
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private PayrollText() {
    }

    /** "2026-09" -> "9/2026" */
    static String month(String month) {
        return Integer.parseInt(month.substring(5)) + "/" + month.substring(0, 4);
    }

    static String dateTime(Instant time) {
        return DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").format(time.atZone(ZONE));
    }

    static String date(Instant time) {
        return DateTimeFormatter.ofPattern("dd/MM/yyyy").format(time.atZone(ZONE));
    }

    /** 9230769 -> "9.230.769"; 5.5 -> "5,5" */
    static String number(Number value) {
        NumberFormat format = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
        format.setMaximumFractionDigits(2);
        return format.format(value);
    }
}
