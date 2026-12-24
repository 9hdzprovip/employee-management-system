# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Monorepo for StaffRoll, an employee management system (the name shown to users is in `frontend/src/lib/app.js` and `Mailer.java`): employees, attendance imported from time clock files or Excel, monthly payroll, and role-based accounts.

- `backend/`: Spring Boot 3.5, Java 17, Spring Security, Spring Data JPA, Flyway, PostgreSQL
- `frontend/`: React 19 SPA (plain JSX, no TypeScript) built with Vite, React Router and TanStack Query

UI text, API messages and code comments are in Vietnamese. Keep new ones in Vietnamese too. Read `DESIGN.md` before changing the UI and `PRODUCT.md` for who uses it.

The development plan is in `ROADMAP.md`. Read it before starting a new feature, and tick items off there when they are done. Where it disagrees with this file about the current state (React frontend, login, Flyway), `ROADMAP.md` is newer.

## Commands

Backend (run from `backend/`; on Linux/macOS use `sh mvnw`, since the script is not committed as executable):

```bash
./mvnw spring-boot:run                          # API on http://localhost:8080
./mvnw package -Dmaven.test.skip=true           # build the jar
./mvnw test                                     # all tests
./mvnw test -Dtest=ClassName#methodName         # single test
```

Lombok's version is set explicitly through `lombok.version` in `pom.xml`; each new JDK needs a recent enough release.

Tests need no PostgreSQL: `src/test/resources/application.properties` points to in-memory H2 and runs the real Flyway migrations, so keep them valid in both databases. `DataIntegrityTests` is deliberately not `@Transactional`, because it checks real rollbacks. `SecurityTests` covers login, roles and CSRF, `LeaveTests` leave requests, `OvertimeTests` overtime requests. `MailTests` covers password resets and notices with a fake mail server (sending is asynchronous, so call its `waitForMail` first). `PunchReaderTests` covers the time clock file layouts, `AttendanceMachineTests` the rules that turn punches into days, `StatutoryPayTests` the path from attendance, contracts and pay items to a payroll, `PayItemBatchTests` pay items for many people at once. The database is shared by all test classes: a class that changes payroll settings must call `PayrollRules.useNew` afterwards.

Frontend (run from `frontend/`):

```bash
npm install
npm run dev        # http://localhost:5173
npm run build
```

There is no linter or frontend test setup.

Full stack in Docker (run from the root): `docker compose up -d --build`, then http://localhost:3000. The frontend (3000) and the database (5434, for pgAdmin) are published on 127.0.0.1 only; the backend is not published. nginx (`frontend/nginx.conf`) serves the build and proxies the API. `docker compose down -v` deletes the data.

### Database

Create an empty local PostgreSQL database named `employee_management`. Flyway creates or upgrades the tables when the backend starts.

Connection settings are in `backend/src/main/resources/application.properties`. Override them per machine with `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_URL` instead of editing the file. `ddl-auto=none`, so Hibernate never changes the schema: any entity change also needs a new `V<n>__*.sql` file in `backend/src/main/resources/db/migration/`. Never edit a migration that has been released. `baseline-on-migrate` treats a pre-Flyway database as being at V1.

On first start `AdminInitializer` creates the `admin` account with `APP_ADMIN_PASSWORD` (`ADMIN_PASSWORD` in Docker's `.env`), or with a random password that is logged once.

## Architecture

### Data flow

The modules form a pipeline keyed by a `month` string in `YYYY-MM` format:

1. `POST /attendance/upload` takes an Excel file and a month. `ExcelReader` reads the first sheet, skips the header row, and maps columns by position: employee ID, date, status (`WORK` / `LEAVE` / `ABSENT`), overtime hours. `AttendanceService` checks that every date falls in the month and every employee exists, then stores one `attendance_days` row per person and day, and one `attendance_monthly` row per employee with the totals of those days. Months imported before V8 have totals only, so everything that needs a month's attendance must read `attendance_monthly`.
   The main path is `POST /attendance/punches` (and `/punches/preview`, which saves nothing): `PunchReader` reads raw punches (Excel columns found by header name, or ZKTeco `attlog.dat`), and `PunchImportService` matches people by `attendance_code`, then employee ID, and turns punches into days using the single-row `work_schedule`. It replaces only the dates and people in the file and never touches `MANUAL` days. `issue` marks the days HR must check; `PUT`/`DELETE /attendance/days` and `/days/confirm` handle them. Day shifts only.
2. `POST /salary/calculate?month=` reads those attendance rows plus the base salary in force that month (`BaseSalaryService.amountsFor`) and writes `salary_monthly`. It fails if the month has no attendance.
3. `/stats/*` reads the aggregated tables.

Annual leave: `LeaveService` handles requests (`/me/leave`, `/team/leave`, `/leave`) and stores one `leave_days` row per working day of an approved request. `LeaveAttendance` merges those days into attendance on every import and approval: an absent or missing day becomes `LEAVE` with source `REQUEST`, a worked day gets the issue `LEAVE_CONFLICT`. Used leave is never stored; it is counted from `leave_days`, minus holidays and days HR settled as not on leave. Lock order when approving or cancelling: request, months, employee.

Overtime: `OvertimeService` handles requests (`/me/overtime`, `/team/overtime`, `/overtime`), one per person and day, with the same approval rules and the same `LeaveStatus` as leave. `OvertimeAttendance` merges approved hours into `attendance_days.overtime_hours`, which is always the number of hours paid: on machine days the smaller of approved and actually stayed, where a holiday or weekly rest day counts from the first punch. In months under the old pay rules weekly rest days get nothing, because there the day is already paid as a work day. Excel hours above the approved ones are kept but get the issue `OVERTIME_NO_REQUEST`. Legal limits only produce `warnings`.

`/attendance/upload` and step 2 replace all existing rows for the month. Changing single days or importing punches must end with `AttendanceService.refreshTotals`, because totals always come from the saved days, and must start with `requireDays`, which rejects months that have totals only. `SalaryService.close` refuses while any day still has an `issue`, or a paid day lies outside someone's employment (a resignation recorded after the import). Re-uploading attendance does not recalculate salaries, so step 2 must be run again. All of them call `PayrollMonthService.lockOpenMonth` first, which locks the month's row and rejects closed months; any new code that changes a month's attendance or pay must do the same. The service methods are `@Transactional`, so an error partway through, such as an invalid status, keeps the month's old data.

The payroll formula is in `PayCalculator` (no database, tested with hand-calculated samples in `PayCalculatorTests`); `SalaryService.compute` gathers its inputs. The amounts live in `payroll_settings`, one row per change, applied to whole months from `effective_month` (`PayrollSettingService.settingFor`). A row with `overtime_rate` uses the old formula (flat overtime, no insurance or tax, 2 decimals); a row without it (`isStatutory`) uses overtime percentages, insurance and income tax, rounded to whole đồng. Old rows must keep giving the amounts already paid, so never change that branch. Changes that would alter a closed month are rejected; call `PayrollSettingService.lock` before reading settings in code that closes a month.

Every amount of a payroll row is a `SalaryLine` (`salary_lines`, deductions negative), and `finalSalary` is their sum. A new kind of amount is a new line; `SalaryService.close` compares lines to detect an outdated payroll. Per-person allowances, bonuses and deductions are `pay_items`, valid from `start_month` to `end_month` like `dependents`. Any new input of the formula that belongs to a person must be changed through `ClosedMonthGuard.change`, as pay items, dependents and contracts are. For many people at once use `ClosedMonthGuard.changeAll`, after locking all of them in id order (`PayItemService.createAll`). Insurance and the flat 10% tax follow the contracts in force (`ContractService.termsFor`), not `Employee.status`. A weekly rest day with overtime hours is paid by the hour only, without the day's pay.

What the company pays on top (insurance 21.5%, union fee 2%) is in `employer_costs` (`SalaryMonthly.employerCosts`), never in `salary_lines`. Only HR may see it: it is `@JsonIgnore`d because `/me/salary` returns the same entity, and is read through `/salary/employer-costs`. Never print it on the payslip.

`PayrollExportService` builds the payroll .xlsx and the payslip PDF from saved rows; `PayrollLine` rounds the lines so that they still add up. Fonts are embedded from `resources/fonts`; do not rely on system fonts or POI's `autoSizeColumn`.

### Security

- Session cookie login; `SecurityConfig` maps paths to roles: `ADMIN` everything, `HR` everything except `/accounts`, `/audit-logs` and changing `/payroll-settings`, `EMPLOYEE` only `/me/**`. `/team/**` is open to every account, but see department managers below. A new controller path must be added there.
- Department managers are not a `Role`: the rights follow `departments.manager_id` and work with any role. `TeamAccessService` checks them against the database on every request; call `requireManagedEmployee` before a manager acts on someone, with `SelfAccess.DENIED` for approvals. People outside the manager's departments get the same 404 as people who do not exist. Managers must never receive pay, identity papers, bank data or contracts, so return `TeamMemberDTO`, not `EmployeeResponseDTO`.
- CSRF uses the `XSRF-TOKEN` cookie and the `X-XSRF-TOKEN` header. Logout clears the cookie, so `src/api/http.js` first calls `GET /auth/me` when it is missing.
- Forgotten passwords: `PasswordResetService` mails a one-time link to `accounts.email`, which only the owner (with their password) or an `ADMIN` can change. Never send it to `employee_profiles.email`: HR can edit that. `/auth/forgot-password` must answer the same whether or not the account exists. Tokens are stored hashed and deleted when the password or email changes.
- `AccountCheckFilter` rereads the account on every request, so locking, demoting or resetting a password ends open sessions at once.

### Backend conventions

- `AttendanceMonthly` and `SalaryMonthly` hold a plain `employeeId`, not a JPA relation. API responses for them contain no employee name; the frontend looks names up from `/employees`.
- `GlobalExceptionHandler` turns every `RuntimeException` into a 400 with `{timestamp, status, error}`, `NotFoundException` into a 404 and `ForbiddenException` into a 403. Unexpected bugs such as a null pointer therefore also appear as 400s.
- Base salary lives only in `base_salaries`, one row per change, applied to whole months from `effective_month`. Changes that would alter the amount used in a closed month are rejected. `EmployeeResponseDTO.baseSalary` is the amount for the current month.
- `AttendanceDay` is returned as is to HR; `/me/attendance/days` returns `MyAttendanceDayDTO`, without HR's note and username. `attendance_code` is stored normalised (`Employee.normalizeCode`: no leading zeros, upper case).
- Employees who leave are resigned (`status`, `last_work_date`), not deleted, so `/employees` returns them too; filter with `isWorking` in the frontend. Deleting only works without attendance and payroll, because those foreign keys cascade, and without contracts, whose key does not (tests must delete contracts before employees).
- Employee update is partial: null fields are left alone (`departmentId` 0 clears the department, an empty `attendanceCode` clears the code), and a request that changes nothing returns 400. Phone uniqueness is checked in `EmployeeService` on create and update, but there is no database constraint for it.

- Code that changes pay or permissions must call `AuditService.record` in the same transaction. Never put passwords, identity papers or bank numbers in the description.
- Mail goes through the `mail` package. To tell an employee something, publish a `Notice` inside the transaction; `NoticeSender` mails it after the commit, on another thread, to the account's email. Never put amounts, identity papers or rejection reasons in a mail, nor addresses in the log. Without `spring.mail.host` nothing is sent, and `GET /auth/mail` tells the frontend. Links use `app.url`, never the request's host. `src/test/resources/application.properties` replaces the main file, so new `app.*` settings need a default in the code.
- Money is `BigDecimal`, rounded HALF_UP to 2 decimals; compare with `compareTo`.
- Identity papers, bank accounts and tax codes live in `employee_profiles` and `dependents`; never add them to `EmployeeResponseDTO`, logs or error messages. `PUT /employees/{id}/profile` replaces the whole profile, unlike the partial employee update.
- Employees ask for changes to their own details through `ProfileRequestService` (`/me/profile-requests`, decided at `/profile-requests` by HR). Only the differences are stored, one `profile_request_changes` row per `ProfileField`, and approval merges them into the current profile. Closing a request in any way masks its sensitive values to the last 4 digits. Never tell the employee that a number belongs to someone else. Lock order: request, employee.
- Holidays live in `holidays`, one row per date; `compensatory` marks a substitute day off, whose overtime uses the rest-day rate. `HolidayService.datesIn(month)` returns a month's holidays; changes lock the month and are rejected when it is closed. A punch import writes a holiday as `LEAVE` with source `MACHINE` (the only machine-made `LEAVE`); changing a holiday later needs a re-import. `AttendanceDay.holiday` is not a column, it is filled in when days are read.

### Frontend conventions

- Routes use the hash (`#/luong`), because paths such as `/salary` belong to the API. A new page is one entry in a group of `MENU` in `src/App.jsx`; its `allowed` only hides the page, the backend enforces access. `waiting` is the query in `lib/waiting.js` for the number shown next to it; start its key like the page's own query, so invalidating one refreshes both. Requests are loaded by year, so those queries also cover last year and next year. Show a status with `Tag` (`components/Tag.jsx`).
- `src/api/` wraps `fetch` with one file per backend controller. `http.js` throws an `Error` with the backend's `error` text and a `status`, and fires the window event `session-expired` on a 401. File downloads go through its `download()` and `<DownloadButton>`.
- Pages load data with TanStack Query and render it through `<Loaded>`, which handles loading, error and stale states. Query keys: `employees`, `departments`, `["base-salaries", id]`, `accounts`, `["mail-enabled"]`, `["attendance", month]`, `["attendance", month, employeeId]` (days), `["attendance", month, "review"]`, `["attendance-schedule"]`, `["salary", month]`, `["salary-status", month]`, `["salary-total", month]`, `["salary-employer-costs", month]`, `payroll-settings`, `["payroll-settings", month]`, `["holidays", year]`, `contracts`, `["contracts", "expiring"]`, `["contracts", "terminated"]`, `["employee-profile", id]`, `["dependents", id]`, `["pay-items", id]`, `["pay-items", "month", month]`, `["me", ...]`, `["team", ...]`, `["leave", year]`, `["leave", "balances", year]`, `["overtime", year]`, `["leave", "waiting"]`, `["overtime", "waiting"]`, `profile-requests` (full numbers, so `gcTime: 0`), `["profile-requests", "waiting"]` and `["audit-logs", filters, page]` (all always refetched when the page opens). Invalidate them after a change. Never store payroll data in `localStorage`; signing out clears the query cache.
- The selected month is shared by all pages through `useMonth()` and is changed with the `MonthPicker` that `<Page monthly>` shows.
- Forms are uncontrolled: `Panel` (side panel for entering data) and `Dialog` (confirmations and passwords) pass the `FormData` as an object to `onSubmit`, and show whatever error it throws. `ViewPanel` is the read-only side panel.
- `Table` hides columns marked `minor` when its container is narrow. Digits in tables come from Figtree, because those in Be Vietnam Pro are not tabular.
- API calls use relative URLs, and the backend has no CORS configuration. They work through a proxy, so a new top-level backend path must be added in both `frontend/vite.config.js` and `frontend/nginx.conf`.
