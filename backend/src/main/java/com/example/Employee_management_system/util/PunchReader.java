package com.example.Employee_management_system.util;

import com.example.Employee_management_system.dto.Punch;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.exception.BadRequestException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellReference;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Đọc các lần chấm từ file xuất của máy chấm công: Excel có dòng tiêu đề, hoặc attlog.dat của ZKTeco. */
@Component
public class PunchReader {

    private static final int HEADER_ROWS = 10;

    // Tên cột đã bỏ dấu, viết thường, chỉ còn chữ và số. File có nhiều cột khớp thì lấy tên đứng trước.
    private static final List<String> CODE = List.of("ma cham cong", "ma cc", "ac no", "enroll number", "enroll no",
            "user id", "userid", "badge number", "badgenumber", "user no", "ma nhan vien", "ma nv", "ma nguoi dung",
            "id nhan vien", "employee id", "employee code", "employee no", "emp id", "emp code", "emp no", "person id",
            "ma so", "ma the", "ma", "code", "pin", "id");
    private static final List<String> DATE = List.of("ngay cham cong", "ngay cham", "ngay lam viec", "ngay cong", "ngay",
            "work date", "attendance date", "punch date", "date");
    /** Ngày giờ nếu file không có cột ngày riêng, nếu có thì chỉ là giờ */
    private static final List<String> MOMENT = List.of("ngay gio cham cong", "ngay gio cham", "ngay gio",
            "thoi gian cham cong", "thoi gian cham", "thoi gian", "gio cham cong", "gio cham", "gio", "date time",
            "datetime", "timestamp", "check time", "checktime", "punch time", "log time", "attendance time", "time");
    private static final List<String> TIME_IN = List.of("gio vao", "thoi gian vao", "vao", "gio check in", "check in",
            "checkin", "clock in", "time in", "first in", "in");
    private static final List<String> TIME_OUT = List.of("gio ra", "thoi gian ra", "ra", "gio check out", "check out",
            "checkout", "clock out", "time out", "last out", "out");

    private static final String DATE_HINT = "ngày dạng 2026-11-02 hoặc 02/11/2026 (ngày trước, tháng sau)";
    private static final String TIME_HINT = "giờ dạng 07:58 hoặc 07:58:30";

    // STRICT để không tự đổi 31/11 thành 30/11
    private static final List<DateTimeFormatter> DATES = List.of(strict("uuuu-MM-dd"), strict("d/M/uuuu"));
    private static final DateTimeFormatter TIME = strict("H:mm[:ss]");

    private static DateTimeFormatter strict(String pattern) {
        return DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.STRICT);
    }

    /** month: tháng đang nhập. File thường có cả các tháng khác, nên trả về hết để đếm số lần bị bỏ qua. */
    public List<Punch> read(String filename, InputStream in, YearMonth month) throws IOException {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        List<Punch> punches;
        if (name.endsWith(".dat") || name.endsWith(".txt")) {
            punches = readText(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } else if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
            punches = readExcel(in, month);
        } else {
            throw new BadRequestException("Chỉ nhận file .xlsx, .xls, .dat hoặc .txt xuất từ máy chấm công");
        }
        if (punches.isEmpty()) {
            throw new BadRequestException("File không có lần chấm công nào");
        }
        return punches;
    }

    /** Mỗi dòng: mã, tab, ngày giờ. Các cột sau (kiểu chấm, trạng thái...) không dùng đến. */
    private List<Punch> readText(String text) {
        List<Punch> punches = new ArrayList<>();
        String[] lines = text.replace("\uFEFF", "").split("\\R");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].isBlank()) continue;
            String[] parts = lines[i].split("\t");
            String code = parts[0].trim();
            LocalDateTime at = parts.length < 2 ? null : parseDateTime(parts[1].trim());
            if (code.isEmpty() || at == null) {
                throw new BadRequestException("Dòng " + (i + 1) + " không đúng dạng của file attlog.dat. "
                        + "Cần mã, dấu tab, rồi ngày giờ dạng 2026-11-02 07:58:30");
            }
            punches.add(new Punch(Employee.normalizeCode(code), at));
        }
        return punches;
    }

    // File 7 MB chiếm khoảng 600 MB bộ nhớ khi mở, nên chỉ đọc từng file một
    private synchronized List<Punch> readExcel(InputStream in, YearMonth month) {
        try (Workbook workbook = WorkbookFactory.create(in)) {
            return readSheet(workbook.getSheetAt(0), month);
        } catch (BadRequestException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new BadRequestException("Không mở được file Excel. Hãy mở bằng Excel, lưu lại dạng .xlsx rồi thử lại.");
        }
    }

    private List<Punch> readSheet(Sheet sheet, YearMonth month) {
        for (int i = sheet.getFirstRowNum(); i >= 0 && i <= Math.min(HEADER_ROWS - 1, sheet.getLastRowNum()); i++) {
            Columns columns = findColumns(sheet.getRow(i));
            if (columns != null) return readRows(sheet, i + 1, columns, month);
        }
        throw new BadRequestException("Không tìm thấy dòng tiêu đề trong " + HEADER_ROWS + " dòng đầu. Cần cột mã (ví dụ “Mã chấm công”) "
                + "và cột “Ngày giờ”, hoặc “Ngày” và “Giờ”, hoặc “Ngày”, “Giờ vào” và “Giờ ra”");
    }

    /** Vị trí các cột; -1 là không có. */
    private record Columns(int code, int date, int moment, int in, int out) {
    }

    private Columns findColumns(Row row) {
        if (row == null) return null;
        Map<String, Integer> names = new HashMap<>();
        for (Cell cell : row) {
            if (typeOf(cell) == CellType.STRING) names.putIfAbsent(simplify(cell.getStringCellValue()), cell.getColumnIndex());
        }
        int code = find(names, CODE);
        int date = find(names, DATE);
        int moment = find(names, MOMENT);
        int in = find(names, TIME_IN);
        int out = find(names, TIME_OUT);
        if (code < 0 || (date < 0 && moment < 0)) return null;
        return new Columns(code, date, moment, in, out);
    }

    private int find(Map<String, Integer> names, List<String> accepted) {
        return accepted.stream().filter(names::containsKey).findFirst().map(names::get).orElse(-1);
    }

    private String simplify(String header) {
        return Normalizer.normalize(header, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replace('đ', 'd').replaceAll("[^a-z0-9]+", " ").trim();
    }

    private List<Punch> readRows(Sheet sheet, int first, Columns c, YearMonth month) {
        List<Punch> punches = new ArrayList<>();
        for (int i = first; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null || (isBlank(row, c.code) && isBlank(row, c.date) && isBlank(row, c.moment)
                    && isBlank(row, c.in) && isBlank(row, c.out))) continue;

            String code = readCode(row, c.code);
            if (c.date < 0 || (c.moment < 0 && c.in < 0 && c.out < 0)) {
                punches.add(new Punch(code, readDateTime(row, c.date < 0 ? c.moment : c.date)));
            } else if (c.in < 0 && c.out < 0) {
                punches.add(new Punch(code, readDate(row, c.date).atTime(readTime(row, c.moment))));
            } else {
                // Trống cả giờ vào lẫn giờ ra là ngày không chấm, máy vẫn xuất ra một dòng
                LocalDate date = readDate(row, c.date);
                LocalTime in = isBlank(row, c.in) ? null : readTime(row, c.in);
                LocalTime out = isBlank(row, c.out) ? null : readTime(row, c.out);
                if (in != null && out != null && out.isBefore(in) && YearMonth.from(date).equals(month)) {
                    throw error(row, c.out, "giờ ra sau giờ vào trong cùng ngày. Hệ thống chưa hỗ trợ ca đêm");
                }
                if (in != null) punches.add(new Punch(code, date.atTime(in)));
                if (out != null) punches.add(new Punch(code, date.atTime(out)));
            }
        }
        return punches;
    }

    // Ô công thức thì xem kiểu của kết quả đã tính
    private CellType typeOf(Cell cell) {
        return cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
    }

    private boolean isBlank(Row row, int column) {
        Cell cell = column < 0 ? null : row.getCell(column);
        return cell == null || typeOf(cell) == CellType.BLANK
                || (typeOf(cell) == CellType.STRING && cell.getStringCellValue().isBlank());
    }

    private String readCode(Row row, int column) {
        Cell cell = row.getCell(column);
        if (!isBlank(row, column) && typeOf(cell) == CellType.STRING) {
            return Employee.normalizeCode(cell.getStringCellValue());
        }
        if (!isBlank(row, column) && typeOf(cell) == CellType.NUMERIC && cell.getNumericCellValue() % 1 == 0) {
            return Employee.normalizeCode(String.valueOf((long) cell.getNumericCellValue()));
        }
        throw error(row, column, "mã chấm công");
    }

    private LocalDateTime readDateTime(Row row, int column) {
        LocalDateTime at = dateTimeCell(row, column);
        // Ô kiểu chỉ có ngày thì phần giờ là 00:00, không phải một lần chấm lúc nửa đêm
        if (at != null && (!at.toLocalTime().equals(LocalTime.MIDNIGHT)
                || row.getCell(column).getCellStyle().getDataFormatString().toLowerCase(Locale.ROOT).contains("h"))) return at;
        at = at == null ? parseDateTime(text(row, column)) : null;
        if (at == null) throw error(row, column, "cả ngày và giờ, ví dụ 2026-11-02 07:58 hoặc 02/11/2026 07:58");
        return at;
    }

    private LocalDate readDate(Row row, int column) {
        LocalDateTime cell = dateTimeCell(row, column);
        LocalDate date = cell != null ? cell.toLocalDate() : parseDate(text(row, column));
        if (date == null) throw error(row, column, DATE_HINT);
        return date;
    }

    private LocalTime readTime(Row row, int column) {
        LocalDateTime cell = dateTimeCell(row, column);
        LocalTime time = cell != null ? cell.toLocalTime() : parseTime(text(row, column));
        if (time == null) throw error(row, column, TIME_HINT);
        return time;
    }

    /** Ô kiểu ngày giờ thật của Excel. Làm tròn đến giây, vì Excel lưu giờ bằng số lẻ của ngày. */
    private LocalDateTime dateTimeCell(Row row, int column) {
        Cell cell = row.getCell(column);
        if (cell == null || typeOf(cell) != CellType.NUMERIC || !DateUtil.isCellDateFormatted(cell)) return null;
        LocalDateTime value = cell.getLocalDateTimeCellValue();
        return value == null ? null : value.plusNanos(500_000_000).truncatedTo(ChronoUnit.SECONDS);
    }

    private String text(Row row, int column) {
        Cell cell = row.getCell(column);
        if (cell == null) return "";
        return typeOf(cell) == CellType.STRING ? cell.getStringCellValue().trim() : new DataFormatter().formatCellValue(cell);
    }

    private BadRequestException error(Row row, int column, String expected) {
        String header = CellReference.convertNumToColString(column);
        String value = text(row, column);
        return new BadRequestException("Dòng " + (row.getRowNum() + 1) + ", cột " + header
                + (value.isEmpty() ? " đang trống" : ": “" + value + "” không đúng") + ". Cần " + expected);
    }

    private LocalDateTime parseDateTime(String value) {
        String[] parts = value.split("[T\\s]+", 2);
        LocalDate date = parseDate(parts[0]);
        LocalTime time = parts.length < 2 ? null : parseTime(parts[1]);
        return date == null || time == null ? null : date.atTime(time);
    }

    private LocalDate parseDate(String value) {
        for (DateTimeFormatter format : DATES) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // Thử dạng tiếp theo
            }
        }
        return null;
    }

    private LocalTime parseTime(String value) {
        try {
            return LocalTime.parse(value, TIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
