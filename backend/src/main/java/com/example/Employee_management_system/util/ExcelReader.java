package com.example.Employee_management_system.util;

import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.exception.BadRequestException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFCell;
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
            // Không dùng getPhysicalNumberOfRows: có dòng trống ở giữa thì các dòng cuối bị bỏ sót
            for (int i = 1; i <= sheet.getLastRowNum(); i++) { // bỏ header
                Row row = sheet.getRow(i);
                if (row == null || isBlank(row)) continue;
                records.add(readRow(row));
            }
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("Không mở được file Excel. Hãy mở bằng Excel, lưu lại dạng .xlsx rồi thử lại.");
        }

        return records;
    }

    private DailyRecord readRow(Row row) {
        try {
            return new DailyRecord(getLongCell(row.getCell(0)), getDateCell(row.getCell(1)),
                    getStringCell(row.getCell(2)), getDoubleCell(row.getCell(3)));
        } catch (RuntimeException e) {
            throw new BadRequestException("Dòng " + (row.getRowNum() + 1) + " không đọc được. Cần mã nhân viên là số, "
                    + "ngày kiểu ngày của Excel hoặc dạng 2026-11-02, giờ tăng ca là số.");
        }
    }

    private boolean isBlank(Row row) {
        for (int i = 0; i < 4; i++) {
            Cell cell = row.getCell(i);
            if (cell != null && cell.getCellType() != CellType.BLANK
                    && !(cell.getCellType() == CellType.STRING && cell.getStringCellValue().isBlank())) return false;
        }
        return true;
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

        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            // File do phần mềm khác tạo có thể chỉ có công thức, chưa có kết quả; POI đọc ô đó thành 0
            if (cell instanceof XSSFCell xssf && xssf.getRawValue() == null) {
                throw new RuntimeException("Công thức chưa có kết quả");
            }
            type = cell.getCachedFormulaResultType();
        }
        return switch (type) {
            case BLANK -> 0.0;
            case NUMERIC -> cell.getNumericCellValue();
            case STRING -> {
                String value = cell.getStringCellValue().trim();
                if (value.isEmpty()) yield 0.0;
                yield Double.parseDouble(value);
            }
            default -> throw new RuntimeException("Giờ tăng ca không hợp lệ (không phải số)");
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
