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
}
