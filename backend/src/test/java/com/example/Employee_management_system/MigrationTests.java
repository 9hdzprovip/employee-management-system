package com.example.Employee_management_system;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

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
}
