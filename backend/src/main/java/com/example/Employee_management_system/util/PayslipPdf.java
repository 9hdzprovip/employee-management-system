package com.example.Employee_management_system.util;

import com.example.Employee_management_system.dto.PayrollLine;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.PayrollMonth;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Phiếu lương PDF một trang A5, vẽ từ trên xuống.
 * Font Be Vietnam Pro (giấy phép OFL) nằm trong resources và được nhúng vào file, không cần font của máy chủ.
 */
public final class PayslipPdf {

    // Màu lấy từ DESIGN.md
    private static final Color INK = new Color(0x13231b);
    private static final Color INK_SOFT = new Color(0x53655b);
    private static final Color GREEN = new Color(0x12503a);
    private static final Color GREEN_LIGHT = new Color(0xdcefe4);
    private static final Color LINE = new Color(0xdbe4de);
    private static final Color RED = new Color(0xc21f30);

    private static final float LEFT = 36;
    private static final float RIGHT = PDRectangle.A5.getWidth() - 36;
    private static final float WIDTH = RIGHT - LEFT;

    private final PDPageContentStream page;
    private final PDFont regular;
    private final PDFont bold;
    /** Vị trí đang vẽ, tính từ đáy trang như quy ước của PDF. */
    private float y = PDRectangle.A5.getHeight() - 36;

    private PayslipPdf(PDDocument document, PDPageContentStream page) throws IOException {
        this.page = page;
        this.regular = font(document, "Regular");
        this.bold = font(document, "SemiBold");
    }

    public static byte[] create(PayrollLine line, PayrollMonth status) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A5);
            document.addPage(page);
            document.getDocumentInformation().setTitle("Phiếu lương tháng " + PayrollText.month(status.getMonth()));
            document.getDocumentCatalog().setLanguage("vi-VN");
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                new PayslipPdf(document, content).draw(line, status);
            }
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static PDFont font(PDDocument document, String weight) throws IOException {
        try (InputStream in = PayslipPdf.class.getResourceAsStream("/fonts/BeVietnamPro-" + weight + ".ttf")) {
            return PDType0Font.load(document, in);
        }
    }

    private void draw(PayrollLine line, PayrollMonth status) throws IOException {
        y -= 18;
        write(bold, 20, INK, LEFT, "Phiếu lương tháng " + PayrollText.month(status.getMonth()));
        drawStatus(status);

        y -= 8;
        info("Mã nhân viên", line.employeeCode());
        info("Họ tên", line.employee().getName());
        info("Phòng ban", line.department() == null ? "Chưa có" : line.department());
        info("Chức vụ", line.employee().getPosition());

        AttendanceMonthly attendance = line.attendance();
        if (attendance != null) {
            drawDays(attendance);
        }
        drawAmounts(line, attendance);

        y -= 28;
        write(regular, 8, INK_SOFT, LEFT, "Số tiền được làm tròn đến đồng. Thông tin chưa đúng? Báo cho bộ phận nhân sự.");
        y -= 12;
        write(regular, 8, INK_SOFT, LEFT, "Phiếu xuất lúc " + PayrollText.dateTime(Instant.now()) + ".");
    }

    private void drawStatus(PayrollMonth status) throws IOException {
        y -= 36;
        page.addRect(LEFT, y - 8, WIDTH, 24);
        // Đã chốt là khung tô đậm, bản nháp chỉ có viền, để in đen trắng vẫn phân biệt được
        if (status.isClosed()) {
            page.setNonStrokingColor(GREEN_LIGHT);
            page.fill();
        } else {
            page.setStrokingColor(GREEN);
            page.setLineWidth(1);
            page.stroke();
        }
        String text = status.isClosed()
                ? "Đã chốt lương ngày " + PayrollText.date(status.getClosedAt())
                : PayrollText.DRAFT;
        write(bold, 9.5f, GREEN, LEFT + 10, text);
        if (!status.isClosed()) {
            float x = LEFT + 10 + width(bold, 9.5f, text);
            write(regular, 9.5f, GREEN, x, ". Số tiền có thể còn thay đổi.");
        }
        y -= 12;
    }

    private void info(String label, String value) throws IOException {
        y -= 17;
        write(regular, 9.5f, INK_SOFT, LEFT, label);
        List<String> lines = wrap(bold, 9.5f, value, WIDTH - 90);
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) y -= 13;
            write(bold, 9.5f, INK, LEFT + 90, lines.get(i));
        }
    }

    private void drawDays(AttendanceMonthly attendance) throws IOException {
        y -= 32;
        String[][] figures = {
                {"Đi làm", PayrollText.number(attendance.getWorkDays()) + " ngày"},
                {"Nghỉ có phép", PayrollText.number(attendance.getLeaveDays()) + " ngày"},
                {"Nghỉ không phép", PayrollText.number(attendance.getAbsentDays()) + " ngày"},
                {"Tăng ca", PayrollText.number(attendance.getOvertimeHours()) + " giờ"}};
        for (int i = 0; i < figures.length; i++) {
            write(regular, 8.5f, INK_SOFT, LEFT + i * WIDTH / 4, figures[i][0]);
        }
        y -= 16;
        for (int i = 0; i < figures.length; i++) {
            write(bold, 11, INK, LEFT + i * WIDTH / 4, figures[i][1]);
        }
    }

    private void drawAmounts(PayrollLine line, AttendanceMonthly attendance) throws IOException {
        y -= 32;
        write(bold, 9, INK, LEFT, "Khoản");
        writeRight(bold, 9, INK, "Số tiền (₫)");
        y -= 7;
        rule(GREEN, 1.5f);

        String base = "Lương cơ bản " + PayrollText.number(line.baseSalary());
        if (attendance == null) {
            amount("Lương theo ngày công và phụ cấp", base, line.dayPay());
        } else {
            int paidDays = attendance.getWorkDays() + attendance.getLeaveDays();
            amount("Lương theo ngày công",
                    base + " ÷ " + PayrollText.number(line.standardDays()) + " × " + paidDays + " ngày", line.dayPay());
        }
        amount("Tiền tăng ca", null, line.overtimePay());
        if (line.allowance() != null) {
            amount("Phụ cấp đi lại", null, line.allowance());
        }
        if (line.penalty().signum() != 0) {
            amount("Phạt nghỉ không phép", null, line.penalty().negate());
        }

        y -= 24;
        write(bold, 11, INK, LEFT, "Thực nhận");
        writeRight(bold, 15, GREEN, money(line.finalSalary()) + " ₫");
    }

    private void amount(String label, String note, BigDecimal value) throws IOException {
        y -= 17;
        write(regular, 10, INK, LEFT, label);
        writeRight(regular, 10, value.signum() < 0 ? RED : INK, money(value));
        if (note != null) {
            y -= 13;
            write(regular, 8.5f, INK_SOFT, LEFT, note);
        }
        y -= 8;
        rule(LINE, 0.75f);
    }

    private static String money(BigDecimal value) {
        return (value.signum() < 0 ? "−" : "") + PayrollText.number(value.abs());
    }

    private void rule(Color color, float thickness) throws IOException {
        page.setStrokingColor(color);
        page.setLineWidth(thickness);
        page.moveTo(LEFT, y);
        page.lineTo(RIGHT, y);
        page.stroke();
    }

    private void write(PDFont font, float size, Color color, float x, String text) throws IOException {
        page.beginText();
        page.setFont(font, size);
        page.setNonStrokingColor(color);
        page.newLineAtOffset(x, y);
        page.showText(printable(font, text));
        page.endText();
    }

    private void writeRight(PDFont font, float size, Color color, String text) throws IOException {
        write(font, size, color, RIGHT - width(font, size, text), text);
    }

    private static float width(PDFont font, float size, String text) throws IOException {
        return font.getStringWidth(printable(font, text)) / 1000 * size;
    }

    /** Ngắt dòng ở dấu cách; một từ dài hơn cả dòng thì bị cắt. */
    private static List<String> wrap(PDFont font, float size, String text, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : printable(font, text).trim().split(" +")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (width(font, size, longer) <= maxWidth) {
                line = longer;
                continue;
            }
            if (!line.isEmpty()) lines.add(line);
            while (width(font, size, word) > maxWidth) {
                int end = word.length() - 1;
                while (width(font, size, word.substring(0, end)) > maxWidth) end--;
                lines.add(word.substring(0, end));
                word = word.substring(end);
            }
            line = word;
        }
        lines.add(line);
        return lines;
    }

    /** Font không có ký tự nào (ví dụ biểu tượng cảm xúc) thì thay bằng "?", thay vì không xuất được phiếu. */
    private static String printable(PDFont font, String text) throws IOException {
        StringBuilder result = new StringBuilder();
        for (int c : Normalizer.normalize(text, Normalizer.Form.NFC).codePoints().toArray()) {
            String character = Character.isWhitespace(c) ? " " : Character.toString(c);
            try {
                font.encode(character);
                result.append(character);
            } catch (IllegalArgumentException e) {
                result.append('?');
            }
        }
        return result.toString();
    }
}
