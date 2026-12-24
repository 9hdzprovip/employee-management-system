package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.Punch;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.util.PunchReader;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Các dạng file của máy chấm công */
class PunchReaderTests {

    private static final YearMonth MONTH = YearMonth.of(2026, 11);

    private final PunchReader reader = new PunchReader();

    /** Mỗi mảng là một dòng. LocalDateTime, LocalDate, LocalTime thành ô ngày giờ thật; null là ô trống. */
    static byte[] excel(Workbook workbook, Object[]... rows) throws IOException {
        Sheet sheet = workbook.createSheet();
        for (int i = 0; i < rows.length; i++) {
            Row row = sheet.createRow(i);
            for (int j = 0; j < rows[i].length; j++) {
                Object value = rows[i][j];
                if (value == null) continue;
                Cell cell = row.createCell(j);
                if (value instanceof LocalDateTime at) {
                    cell.setCellValue(at);
                    format(cell, "dd/mm/yyyy hh:mm:ss");
                } else if (value instanceof LocalDate date) {
                    cell.setCellValue(date);
                    format(cell, "dd/mm/yyyy");
                } else if (value instanceof LocalTime time) {
                    cell.setCellValue(time.toSecondOfDay() / 86400.0);
                    format(cell, "hh:mm");
                } else if (value instanceof Number number) {
                    cell.setCellValue(number.doubleValue());
                } else {
                    cell.setCellValue(value.toString());
                }
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        return out.toByteArray();
    }

    private static void format(Cell cell, String format) {
        Workbook workbook = cell.getSheet().getWorkbook();
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(workbook.createDataFormat().getFormat(format));
        cell.setCellStyle(style);
    }

    private List<String> read(Object[]... rows) throws IOException {
        return show(reader.read("cham-cong.XLSX", new ByteArrayInputStream(excel(new XSSFWorkbook(), rows)), MONTH));
    }

    private List<String> readText(String text) throws IOException {
        return show(reader.read("1_attlog.dat", new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), MONTH));
    }

    private List<String> show(List<Punch> punches) {
        return punches.stream().map(p -> p.code() + " " + p.at()).toList();
    }

    private String errorOf(Object[]... rows) {
        return assertThrows(BadRequestException.class, () -> read(rows)).getMessage();
    }

    @Test
    void readsCodeAndDateTimeFromCellsAndText() throws IOException {
        assertEquals(List.of("5 2026-11-02T07:58", "5 2026-11-02T17:02:30", "12 2026-11-03T08:00", "A1 2026-11-03T08:01"), read(
                new Object[]{"Mã chấm công", "Họ tên", "Ngày giờ"},
                new Object[]{"00005", "An", LocalDateTime.of(2026, 11, 2, 7, 58)},
                new Object[]{5, "An", "02/11/2026 17:02:30"},
                new Object[]{12, "Bình", "2026-11-03 08:00"},
                new Object[]{},
                new Object[]{"a1", "Chi", "2026-11-03T08:01:00"}));
    }

    @Test
    void readsSeparateDateAndTimeBelowATitle() throws IOException {
        assertEquals(List.of("5 2026-11-02T07:58", "5 2026-11-12T17:02:30"), read(
                new Object[]{"BẢNG CHẤM CÔNG THÁNG 11"},
                new Object[]{},
                new Object[]{"STT", " mã  NV ", "NGÀY", "Giờ"},
                new Object[]{1, 5, LocalDate.of(2026, 11, 2), LocalTime.of(7, 58)},
                new Object[]{2, 5, "12/11/2026", "17:02:30"}));
    }

    @Test
    void readsInAndOutAndSkipsDaysWithoutPunches() throws IOException {
        assertEquals(List.of("5 2026-11-02T07:58", "5 2026-11-02T17:02", "5 2026-11-04T17:05"), read(
                new Object[]{"AC-No.", "Name", "Date", "Clock In", "Clock Out"},
                new Object[]{5, "An", LocalDate.of(2026, 11, 2), LocalTime.of(7, 58), "17:02"},
                new Object[]{5, "An", LocalDate.of(2026, 11, 3), null, " "},
                new Object[]{5, "An", "2026-11-04", null, LocalTime.of(17, 5)}));
    }

    @Test
    void readsOldExcelFilesAndFormulas() throws IOException {
        Workbook workbook = new HSSFWorkbook();
        excel(workbook, new Object[]{"User ID", "Time"}, new Object[]{null, LocalDateTime.of(2026, 11, 2, 8, 0)});
        workbook.getSheetAt(0).getRow(1).createCell(0).setCellFormula("2+3");
        workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        assertEquals(List.of("5 2026-11-02T08:00"), show(reader.read("a.xls", new ByteArrayInputStream(out.toByteArray()), MONTH)));
    }

    @Test
    void readsTheAttlogOfZkMachines() throws IOException {
        assertEquals(List.of("5 2026-11-02T07:58:11", "12 2026-11-02T08:00"),
                readText("\uFEFF        5\t2026-11-02 07:58:11\t1\t0\t1\t0\r\n\r\n00012\t2026-11-02 08:00:00\n"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"5 2026-11-02 07:58:11", "5\t2026-11-31 07:58:11", "\t2026-11-02 07:58:11", "5\t2026-11-02", "5\t11/13/2026 07:58"})
    void badAttlogLinesAreNamed(String line) {
        String error = assertThrows(BadRequestException.class,
                () -> readText("5\t2026-11-02 07:58:11\n" + line)).getMessage();
        assertTrue(error.contains("Dòng 2") && error.contains("tab"), error);
    }

    @Test
    void badExcelRowsAreNamed() {
        Object[] header = {"Mã", "Ngày", "Giờ"};
        // Không đoán kiểu tháng trước ngày sau
        String monthFirst = errorOf(header, new Object[]{5, "11/13/2026", "07:58"});
        assertTrue(monthFirst.contains("Dòng 2, cột B") && monthFirst.contains("11/13/2026")
                && monthFirst.contains("ngày trước, tháng sau"), monthFirst);
        String time = errorOf(header, new Object[]{5, "02/11/2026", "07:58"}, new Object[]{5, "02/11/2026", "7h58"});
        assertTrue(time.contains("Dòng 3, cột C") && time.contains("7h58"), time);
        assertTrue(errorOf(header, new Object[]{null, "02/11/2026", "07:58"}).contains("Dòng 2, cột A đang trống"));
        assertTrue(errorOf(header, new Object[]{5, "02/11/2026", null}).contains("Dòng 2, cột C đang trống"));
        // Số thường, không phải ô kiểu ngày
        assertTrue(errorOf(header, new Object[]{5, 46328, "07:58"}).contains("Dòng 2, cột B"));
        // Cột chỉ có ngày, không có giờ
        assertTrue(errorOf(new Object[]{"Mã", "Ngày"}, new Object[]{5, LocalDate.of(2026, 11, 2)}).contains("cả ngày và giờ"));
        assertTrue(errorOf(new Object[]{"Mã", "Ngày", "Giờ vào", "Giờ ra"},
                new Object[]{5, "02/11/2026", "22:00", "06:00"}).contains("ca đêm"));
    }

    @Test
    void otherMonthsOnlyFailWhenARowCannotBeRead() throws IOException {
        Object[] header = {"Mã", "Ngày", "Giờ vào", "Giờ ra"};
        // Ca đêm của tháng khác không cản việc nhập tháng này
        assertEquals(3, read(header, new Object[]{5, "02/10/2026", "22:00", "06:00"}, new Object[]{5, "02/11/2026", "08:00", null}).size());
        assertTrue(errorOf(header, new Object[]{5, "31/09/2026", "08:00", null}).contains("Dòng 2, cột B"));
    }

    @Test
    void midnightIsARealPunchWhenTheCellShowsTheTime() throws IOException {
        assertEquals(List.of("5 2026-11-02T00:00"), read(new Object[]{"Mã", "Ngày giờ"},
                new Object[]{5, LocalDateTime.of(2026, 11, 2, 0, 0)}));
    }

    @Test
    void unusableFilesAreRejected() {
        assertTrue(errorOf(new Object[]{"Họ tên", "Ngày"}, new Object[]{"An", "02/11/2026"}).contains("dòng tiêu đề"));
        assertTrue(errorOf(new Object[]{"Mã", "Ngày", "Giờ"}).contains("không có lần chấm công nào"));
        for (String name : new String[]{"a.pdf", "a.xlsx", "a.dat"}) {
            assertThrows(BadRequestException.class, () -> reader.read(name, new ByteArrayInputStream(new byte[0]), MONTH));
        }
    }
}
