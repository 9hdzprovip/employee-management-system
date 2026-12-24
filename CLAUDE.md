# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Monorepo for an employee management system: employees, monthly attendance imported from Excel, and monthly payroll.

- `backend/`: Spring Boot 3.5, Java 17, Spring Data JPA, PostgreSQL
- `frontend/`: vanilla JavaScript SPA built with Vite, no framework

UI text, API messages and code comments are in Vietnamese. Keep new ones in Vietnamese too.

## Commands

Backend (run from `backend/`; on Linux/macOS use `sh mvnw`, since the script is not committed as executable):

```bash
./mvnw spring-boot:run                          # API on http://localhost:8080
./mvnw package -Dmaven.test.skip=true           # build the jar
./mvnw test                                     # all tests
./mvnw test -Dtest=ClassName#methodName         # single test
```

Lombok's version is set explicitly through `lombok.version` in `pom.xml`; each new JDK needs a recent enough release.

Tests need no PostgreSQL: `src/test/resources/application.properties` points to in-memory H2 and builds the tables from the real `QuanLyNhanVien.sql`, so keep that script valid in both databases. `DataIntegrityTests` is deliberately not `@Transactional`, because it checks real rollbacks.

Frontend (run from `frontend/`):

```bash
npm install
npm run dev        # http://localhost:5173
npm run build
```

There is no linter or frontend test setup.

Full stack in Docker (run from the root): `docker compose up -d --build`, then http://localhost:3000. Only the frontend port is published, and only on 127.0.0.1, because the app has no login. nginx (`frontend/nginx.conf`) serves the build and proxies the API. The schema script runs only when the `db-data` volume is empty; `docker compose down -v` deletes the data.

### Database

Create a local PostgreSQL database named `employee_management`, then load the schema:

```bash
psql -U postgres -d employee_management -f backend/QuanLyNhanVien.sql
```

On Windows set `PGCLIENTENCODING=UTF8` first, otherwise the Vietnamese comments can make the script fail.

Connection settings are in `backend/src/main/resources/application.properties`. Override them per machine with `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_URL` instead of editing the file. `ddl-auto=none`, so Hibernate never changes the schema: any entity change also needs a change to `QuanLyNhanVien.sql`, plus a script in `backend/migrations/` for existing databases (run by hand, there is no migration tool).

## Architecture

### Data flow

The modules form a pipeline keyed by a `month` string in `YYYY-MM` format:

1. `POST /attendance/upload` takes an Excel file and a month. `ExcelReader` reads the first sheet, skips the header row, and maps columns by position: employee ID, date, status (`WORK` / `LEAVE` / `ABSENT`), overtime hours. `AttendanceService` checks that every date falls in the month and every employee exists, then stores one `attendance_monthly` row per employee. Daily records are not saved.
2. `POST /salary/calculate?month=` reads those attendance rows plus each employee's current base salary and writes `salary_monthly`. It fails if the month has no attendance.
3. `/stats/*` reads the aggregated tables.

Steps 1 and 2 replace all existing rows for the month. Re-uploading attendance does not recalculate salaries, so step 2 must be run again. Both service methods are `@Transactional`, so an error partway through, such as an invalid status, keeps the month's old data.

The payroll formula and its constants (26 working days, 50,000 per overtime hour, 100,000 penalty per absent day, 500,000 travel allowance) are hardcoded in `SalaryService.calculateSalaryMonthly`. The travel allowance is included in `finalSalary` but has no column of its own.

### Backend conventions

- `AttendanceMonthly` and `SalaryMonthly` hold a plain `employeeId`, not a JPA relation. API responses for them contain no employee name; the frontend looks names up from `/employees`.
- `GlobalExceptionHandler` turns every `RuntimeException` into a 400 with `{timestamp, status, error}`, and `NotFoundException` into a 404. Unexpected bugs such as a null pointer therefore also appear as 400s.
- Employee update is partial: null fields are left alone, and a request that changes nothing returns 400. Phone uniqueness is checked in `EmployeeService` on create and update, but there is no database constraint for it.

### Frontend conventions

- `src/main.js` does hash routing. A new page has to be added to `MENU_ITEMS`, `MENU_ICONS`, the `switch` in `renderPage`, and both hash whitelists in `bootstrap`.
- Each file in `src/pages/` exports a function that builds and returns a DOM element, with its state in closures. It is called again on every navigation, so in-memory state is lost.
- `src/api/` wraps `fetch` with one file per backend controller. Failed responses go through `readError` in `src/api/http.js`, which extracts the backend's `error` field.
- Pages render with `innerHTML`: pass anything users can enter through `escapeHtml` (`src/utils/html.js`).
- The employee API wrappers add `employeeCode`, a copy of the backend `id`, which the pages use as the identifier.
- The attendance, salary and stats pages cache months and results in `localStorage`. The attendance and salary pages show cached data without an error message when a load fails, so a filled table does not prove the backend responded.
- API calls use relative URLs, and the backend has no CORS configuration. They work through a proxy, so a new top-level backend path must be added in both `frontend/vite.config.js` and `frontend/nginx.conf`.
- Chart.js is loaded from a CDN in `index.html` as the global `Chart`, not from npm.
