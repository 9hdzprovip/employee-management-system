package com.example.Employee_management_system;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Nâng cấp một database cũ đang có dữ liệu */
class MigrationTests {

    private final DriverManagerDataSource dataSource = new DriverManagerDataSource(
            "jdbc:h2:mem:migration;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;"
                    + "NON_KEYWORDS=MONTH;DB_CLOSE_DELAY=-1");
    private final JdbcTemplate jdbc = new JdbcTemplate(dataSource);

    private void migrateTo(String version) {
        Flyway.configure().dataSource(dataSource).target(version).load().migrate();
    }

    private void paid(int employeeId, String month, int baseSalary) {
        jdbc.update("INSERT INTO salary_monthly (employee_id, month, base_salary, final_salary) VALUES (?, ?, ?, 0)",
                employeeId, month, baseSalary);
    }

    @Test
    void baseSalaryHistoryIsRebuiltFromPastPayrolls() {
        migrateTo("4");
        for (int salary : new int[]{300, 200, 100}) {
            jdbc.update("INSERT INTO employees (name, position, base_salary, hire_date) VALUES ('A', 'B', ?, '2025-03-15')",
                    salary);
        }
        // Người 1 đổi lương hai lần, lần cuối chưa tính lương; người 2 không đổi; người 3 chưa có bảng lương
        paid(1, "2026-10", 100);
        paid(1, "2026-11", 100);
        paid(1, "2026-12", 200);
        paid(2, "2026-12", 200);
        migrateTo("5");

        List<String> levels = jdbc.queryForList("SELECT employee_id || ' ' || effective_month || ' ' || CAST(amount AS INT)"
                + " FROM base_salaries ORDER BY employee_id, effective_month", String.class);
        assertEquals(List.of("1 2026-10 100", "1 2026-12 200", "1 2027-01 300", "2 2026-12 200", "3 2025-03 100"), levels);
    }

    private List<String> penalties() {
        return jdbc.queryForList("SELECT effective_month || ' ' || CAST(standard_work_days AS INT) || ' ' || CAST(absent_penalty AS INT)"
                + " FROM payroll_settings ORDER BY effective_month", String.class);
    }

    private void prepareSettings() {
        jdbc.execute("DROP ALL OBJECTS");
        migrateTo("15");
        jdbc.update("INSERT INTO payroll_settings (effective_month, standard_work_days, overtime_rate, absent_penalty, travel_allowance)"
                + " VALUES ('2026-06', 24, 1, 200, 1), ('2027-03', 22, 1, 300, 1)");
    }

    @Test
    void thePenaltyEndsAfterTheLastClosedMonth() {
        prepareSettings();
        jdbc.update("INSERT INTO payroll_months (month, closed_by, closed_at) VALUES ('2026-12', 'hr', CURRENT_TIMESTAMP), ('2027-02', NULL, NULL)");
        migrateTo("16");
        assertEquals(List.of("2000-01 26 100000", "2026-06 24 200", "2027-01 24 0", "2027-03 22 0"), penalties());
    }

    @Test
    void thePenaltyDisappearsWhenNothingIsClosed() {
        prepareSettings();
        migrateTo("16");
        assertEquals(List.of("2000-01 26 0", "2026-06 24 0", "2027-03 22 0"), penalties());
    }

    // Bảng lương cũ thành từng khoản (V18), rồi đến cách tính lương mới (V19)

    private void payroll(int employeeId, String month, String base, String overtime, String penalty, String total) {
        jdbc.update("INSERT INTO salary_monthly (employee_id, month, base_salary, overtime_salary, absent_penalty, final_salary) VALUES (?, ?, ?, ?, ?, ?)",
                employeeId, month, new BigDecimal(base), overtime == null ? null : new BigDecimal(overtime), new BigDecimal(penalty), new BigDecimal(total));
    }

    @Test
    void oldPayrollsAreSplitIntoLines() {
        jdbc.execute("DROP ALL OBJECTS");
        migrateTo("17");
        for (int i = 0; i < 3; i++) {
            jdbc.update("INSERT INTO employees (name, position, hire_date) VALUES ('A', 'B', '2025-03-15')");
        }
        jdbc.update("INSERT INTO payroll_settings (effective_month, standard_work_days, overtime_rate, absent_penalty, travel_allowance) VALUES ('2026-06', 24, 1, 0, 0)");
        // Người 1 có đủ mọi khoản; người 2 không tăng ca; người 3 không còn chấm công. Tháng 6 không có phụ cấp
        jdbc.update("INSERT INTO attendance_monthly (employee_id, month, work_days, leave_days, absent_days, overtime_hours) VALUES "
                + "(1, '2026-05', 20, 1, 1, 2), (2, '2026-05', 26, 0, 0, 0), (1, '2026-06', 24, 0, 0, 0)");
        payroll(1, "2026-05", "10000000", "100000", "100000", "8576923.08");
        payroll(2, "2026-05", "10000000", null, "0", "10500000");
        payroll(3, "2026-05", "10000000", "50000", "0", "9000000");
        payroll(1, "2026-06", "10000000", "0", "0", "10000000");
        migrateTo("18");
        assertEquals(List.of("1 2026-05 0 WORK 8076923.08", "1 2026-05 1 OVERTIME 100000.00", "1 2026-05 2 ALLOWANCE 500000.00", "1 2026-05 3 PENALTY -100000.00",
                        "1 2026-06 0 WORK 10000000.00", "2 2026-05 0 WORK 10000000.00", "2 2026-05 1 ALLOWANCE 500000.00",
                        "3 2026-05 0 WORK 8950000.00", "3 2026-05 1 OVERTIME 50000.00"),
                jdbc.queryForList("SELECT s.employee_id || ' ' || s.month || ' ' || l.line_order || ' ' || l.kind || ' ' || l.amount"
                        + " FROM salary_lines l JOIN salary_monthly s ON s.id = l.salary_id ORDER BY s.employee_id, s.month, l.line_order", String.class));
    }

    private List<String> rules() {
        return jdbc.queryForList("SELECT effective_month || ' ' || CAST(standard_work_days AS INT) || ' ' || CASE WHEN overtime_rate IS NULL"
                + " THEN 'new ' || CAST(insurance_ceiling AS INT) ELSE 'old' END FROM payroll_settings ORDER BY effective_month", String.class);
    }

    private void prepareRules() {
        jdbc.execute("DROP ALL OBJECTS");
        migrateTo("18");
        jdbc.update("INSERT INTO payroll_settings (effective_month, standard_work_days, overtime_rate, absent_penalty, travel_allowance)"
                + " VALUES ('2026-06', 24, 1, 0, 1), ('2027-03', 22, 1, 0, 1)");
    }

    @Test
    void theNewRulesStartAfterTheLastClosedMonth() {
        prepareRules();
        jdbc.update("INSERT INTO payroll_months (month, closed_by, closed_at) VALUES ('2026-12', 'hr', CURRENT_TIMESTAMP), ('2027-02', NULL, NULL)");
        migrateTo("19");
        assertEquals(List.of("2000-01 26 old", "2026-06 24 old", "2027-01 24 new 50600000", "2027-03 22 new 50600000"), rules());
    }

    @Test
    void theNewRulesNeverStartBeforeJuly2026() {
        prepareRules();
        migrateTo("19");
        assertEquals(List.of("2000-01 26 old", "2026-06 24 old", "2026-07 24 new 50600000", "2027-03 22 new 50600000"), rules());

        prepareRules();
        jdbc.update("INSERT INTO payroll_months (month, closed_by, closed_at) VALUES ('2026-03', 'hr', CURRENT_TIMESTAMP)");
        migrateTo("19");
        assertEquals("2026-07 24 new 50600000", rules().get(2));
    }
}
