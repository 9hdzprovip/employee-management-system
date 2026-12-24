package com.example.Employee_management_system.util;

import com.example.Employee_management_system.dto.PayrollLine;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.EmployerCostKind;
import com.example.Employee_management_system.entity.PayLineKind;
import com.example.Employee_management_system.entity.PayrollMonth;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Bảng lương Excel của một tháng. */
public final class PayrollWorkbook {

    /** Dòng tiêu đề cột; phía trên là tên bảng và trạng thái chốt lương. */
    private static final int HEADER_ROW = 3;
    private static final int FIRST_NUMBER = 4;
    private static final int BASE_SALARY = 8;

    // Bề rộng đặt sẵn vì tự đo chữ cần font của hệ điều hành, mà Docker có thể không có
    private static final String[] HEADERS = {"Mã", "Họ tên", "Phòng ban", "Chức vụ",
            "Đi làm", "Nghỉ có phép", "Nghỉ không phép", "Tăng ca (giờ)",
            "Lương cơ bản", "Lương theo ngày công", "Tiền tăng ca", "Phụ cấp", "Thưởng", "Phạt", "Bảo hiểm", "Thuế TNCN",
            "Khấu trừ khác", "Thực nhận (₫)", "Bảo hiểm công ty đóng", "Kinh phí công đoàn", "Tổng chi phí công ty"};
    private static final int[] WIDTHS = {9, 26, 20, 18, 9, 10, 11, 10, 15, 15, 14, 14, 14, 13, 14, 14, 14, 16, 15, 14, 16};
    /** Các khoản ở những cột ngay sau lương cơ bản, cộng lại bằng thực nhận. */
    private static final PayLineKind[] KINDS = {PayLineKind.WORK, PayLineKind.OVERTIME, PayLineKind.ALLOWANCE, PayLineKind.BONUS,
            PayLineKind.PENALTY, PayLineKind.INSURANCE, PayLineKind.TAX, PayLineKind.DEDUCTION};
    private static final int FINAL_SALARY = BASE_SALARY + 1 + KINDS.length;
    private static final Set<PayLineKind> HIDDEN_WHEN_EMPTY = EnumSet.range(PayLineKind.BONUS, PayLineKind.DEDUCTION);

    private PayrollWorkbook() {
    }

    public static byte[] create(List<PayrollLine> lines, PayrollMonth status) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            String month = PayrollText.month(status.getMonth());
            Sheet sheet = workbook.createSheet("Lương " + month.replace('/', '-'));
            DataFormat formats = workbook.createDataFormat();

            CellStyle title = bold(workbook, 14);
            CellStyle text = workbook.createCellStyle();
            // Excel vẫn coi là chữ, kể cả khi người dùng mở ô ra sửa một tên bắt đầu bằng "="
            text.setQuotePrefixed(true);
            CellStyle money = workbook.createCellStyle();
            money.setDataFormat(formats.getFormat("#,##0"));

            put(sheet.createRow(0), 0, "Bảng lương tháng " + month, title);
            put(sheet.createRow(1), 0, "Trạng thái: " + (status.isClosed()
                    ? "Đã chốt bởi " + status.getClosedBy() + " lúc " + PayrollText.dateTime(status.getClosedAt())
                    : PayrollText.DRAFT), bold(workbook, 11));

            CellStyle header = bold(workbook, 11);
            header.setWrapText(true);
            header.setVerticalAlignment(VerticalAlignment.CENTER);
            header.setBorderBottom(BorderStyle.MEDIUM);
            CellStyle numberHeader = workbook.createCellStyle();
            numberHeader.cloneStyleFrom(header);
            numberHeader.setAlignment(HorizontalAlignment.RIGHT);
            Row headerRow = sheet.createRow(HEADER_ROW);
            headerRow.setHeightInPoints(32);
            for (int i = 0; i < HEADERS.length; i++) {
                put(headerRow, i, HEADERS[i], i < FIRST_NUMBER ? header : numberHeader);
                sheet.setColumnWidth(i, WIDTHS[i] * 256);
            }

            // Ẩn các cột mà cả tháng không ai có, ví dụ tiền phạt chỉ còn ở các tháng cũ
            for (int i = 0; i < KINDS.length; i++) {
                PayLineKind kind = KINDS[i];
                sheet.setColumnHidden(BASE_SALARY + 1 + i, HIDDEN_WHEN_EMPTY.contains(kind)
                        && lines.stream().allMatch(line -> line.sum(kind).signum() == 0));
            }

            // Các tháng theo cách tính cũ không có khoản công ty đóng
            for (int i = FINAL_SALARY + 1; i < HEADERS.length; i++) {
                sheet.setColumnHidden(i, lines.stream().allMatch(line -> line.employerCosts().isEmpty()));
            }

            int next = HEADER_ROW + 1;
            for (PayrollLine line : lines) {
                fill(sheet.createRow(next++), line, text, workbook.getCellStyleAt(0), money);
            }
            addTotals(sheet.createRow(next), workbook, formats);
            // Lưu sẵn kết quả của các ô tổng, vì chế độ xem trước không tự tính công thức
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();

            sheet.createFreezePane(2, HEADER_ROW + 1);
            sheet.setRepeatingRows(new CellRangeAddress(HEADER_ROW, HEADER_ROW, -1, -1));
            sheet.setFitToPage(true);
            sheet.getPrintSetup().setFitHeight((short) 0);
            sheet.getPrintSetup().setLandscape(true);
            sheet.getPrintSetup().setPaperSize(PrintSetup.A4_PAPERSIZE);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void fill(Row row, PayrollLine line, CellStyle text, CellStyle plain, CellStyle money) {
        put(row, 0, line.employeeCode(), text);
        put(row, 1, line.employee().getName(), text);
        put(row, 2, line.department(), text);
        put(row, 3, line.employee().getPosition(), text);
        AttendanceMonthly attendance = line.attendance();
        if (attendance != null) {
            put(row, 4, attendance.getWorkDays(), plain);
            put(row, 5, attendance.getLeaveDays(), plain);
            put(row, 6, attendance.getAbsentDays(), plain);
            put(row, 7, attendance.getOvertimeHours(), plain);
        }
        put(row, BASE_SALARY, line.baseSalary(), money);
        for (int i = 0; i < KINDS.length; i++) {
            put(row, BASE_SALARY + 1 + i, line.sum(KINDS[i]), money);
        }
        put(row, FINAL_SALARY, line.finalSalary(), money);
        put(row, FINAL_SALARY + 1, line.sum(EmployerCostKind.INSURANCE), money);
        put(row, FINAL_SALARY + 2, line.sum(EmployerCostKind.UNION_FEE), money);
        put(row, FINAL_SALARY + 3, line.companyCost(), money);
    }

    private static void addTotals(Row row, Workbook workbook, DataFormat formats) {
        CellStyle label = bold(workbook, 11);
        label.setBorderTop(BorderStyle.THIN);
        CellStyle days = workbook.createCellStyle();
        days.cloneStyleFrom(label);
        CellStyle money = workbook.createCellStyle();
        money.cloneStyleFrom(label);
        money.setDataFormat(formats.getFormat("#,##0"));

        for (int i = 0; i < HEADERS.length; i++) {
            put(row, i, i == 1 ? "Tổng cộng" : null, i < BASE_SALARY ? days : money);
            // Tổng lương cơ bản không phải là tiền phải trả nên để trống, như trên trang bảng lương
            if (i >= FIRST_NUMBER && i != BASE_SALARY) {
                String column = CellReference.convertNumToColString(i);
                row.getCell(i).setCellFormula("SUM(%s%d:%s%d)".formatted(column, HEADER_ROW + 2, column, row.getRowNum()));
            }
        }
    }

    private static void put(Row row, int column, Object value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellStyle(style);
        if (value instanceof Number number) {
            cell.setCellValue(number.doubleValue());
        } else if (value != null) {
            // Ghi kiểu chuỗi, không bao giờ thành công thức
            cell.setCellValue(value.toString());
        }
    }

    private static CellStyle bold(Workbook workbook, int size) {
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) size);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        return style;
    }
}
