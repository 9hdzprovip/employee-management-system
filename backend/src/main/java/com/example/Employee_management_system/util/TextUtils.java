package com.example.Employee_management_system.util;

public final class TextUtils {

    private TextUtils() {
    }

    /** Bỏ khoảng trắng hai đầu. Chuỗi trống thành null. */
    public static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** Dùng cho các loại số giấy tờ, thường được dán vào kèm khoảng trắng ở giữa. */
    public static String cleanCode(String value) {
        return value == null ? null : clean(value.replaceAll("\\s", ""));
    }

    /** Chỉ để lại 4 ký tự cuối. Chuỗi quá ngắn thì che hết. */
    public static String mask(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 4 ? "••••" : "••••" + value.substring(value.length() - 4);
    }
}
