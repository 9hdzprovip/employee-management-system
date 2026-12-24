package com.example.Employee_management_system.util;

import com.example.Employee_management_system.dto.DailyRecord;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class ExcelReader {

    public List<DailyRecord> readAttendanceExcel(InputStream is) {
        List<DailyRecord> records = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(is)) {
            Sheet sheet = workbook.getSheetAt(0);
            int rowCount = sheet.getPhysicalNumberOfRows();

            for (int i = 1; i < rowCount; i++) { // bỏ header
                Row row = sheet.getRow(i);
                if (row == null) continue;

                Long employeeId = getLongCell(row.getCell(0));
                LocalDate date = getDateCell(row.getCell(1));
                String status = getStringCell(row.getCell(2));
                Double overtimeHours = getDoubleCell(row.getCell(3));

                records.add(new DailyRecord(employeeId, date, status, overtimeHours));
            }

        } catch (Exception e) {
            throw new RuntimeException("Lỗi đọc Excel: " + e.getMessage());
        }

        return records;
    }
    private String getStringCell(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf(cell.getNumericCellValue()).trim();
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getRichStringCellValue().toString().trim();
            default -> "";
        };
    }
    private Long getLongCell(Cell cell) {
        if (cell == null) return null;

        return switch (cell.getCellType()) {
            case NUMERIC -> (long) cell.getNumericCellValue();
            case STRING -> {
                String value = cell.getStringCellValue().trim();
                if (value.isEmpty()) yield null;
                yield Long.parseLong(value);
            }
            default -> throw new RuntimeException("employee_id không hợp lệ (không phải số)");
        };
    }
    private Double getDoubleCell(Cell cell) {
        if (cell == null) return 0.0;

        return switch (cell.getCellType()) {
            case NUMERIC -> cell.getNumericCellValue();
            case STRING -> {
                String value = cell.getStringCellValue().trim();
                if (value.isEmpty()) yield 0.0;
                yield Double.parseDouble(value);
            }
            default -> 0.0;
        };
    }
    private LocalDate getDateCell(Cell cell) {
        if (cell == null) {
            throw new RuntimeException("Ngày bị trống");
        }
        return switch (cell.getCellType()) {
            case NUMERIC -> cell.getLocalDateTimeCellValue().toLocalDate();
            case STRING -> {
                String value = cell.getStringCellValue().trim();
                yield LocalDate.parse(value);
            }
            default -> throw new RuntimeException("Ngày không hợp lệ (không đọc được)");
        };
    }
}
