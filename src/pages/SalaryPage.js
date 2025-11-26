// src/pages/SalaryPage.js
import { calculateSalary, getSalaryByMonth } from "../api/salary.js";
import { getEmployees } from "../api/employees.js";

export function SalaryPage() {
    const root = document.createElement("div");
    root.className = "app-container";

    root.innerHTML = `
    <div class="header">
      <div>
        <h1>Quản lý lương</h1>
        <p class="subtitle">Tính lương và xem bảng lương theo tháng.</p>
      </div>
    </div>

    <section class="card">
      <div class="card-header">
        <h2>Tính lương</h2>
      </div>
      <div class="form-grid" style="grid-template-columns: 1fr auto;">
        <div class="form-group">
          <label for="calculateMonth">Tháng (YYYY-MM) *</label>
          <input class="input" id="calculateMonth" type="month" required />
        </div>
        <div class="form-group" style="display: flex; align-items: flex-end;">
          <button class="btn btn-primary" id="btnCalculate">Tính lương</button>
        </div>
      </div>
      <div id="calculateMessage"></div>
    </section>

    <section class="card">
      <div class="card-header">
        <h2>Bảng lương theo tháng</h2>
      </div>
      <div class="month-selector">
        <label for="viewSalaryMonth">Chọn tháng:</label>
        <input class="input" id="viewSalaryMonth" type="month" />
        <button class="btn btn-primary" id="btnLoadSalary">Tải dữ liệu</button>
      </div>
      <div class="table-wrapper">
        <table class="table" id="salaryTable">
          <thead>
            <tr>
              <th>STT</th>
              <th>Mã NV</th>
              <th>Tên nhân viên</th>
              <th>Tháng</th>
              <th>Lương cơ bản</th>
              <th>Lương tăng ca</th>
              <th>Phạt vắng mặt</th>
              <th>Tổng lương</th>
            </tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
    </section>
  `;

    // DOM
    const tbody = root.querySelector("#salaryTable tbody");
    const btnCalculate = root.querySelector("#btnCalculate");
    const btnLoadSalary = root.querySelector("#btnLoadSalary");
    const calculateMessage = root.querySelector("#calculateMessage");
    const calculateMonth = root.querySelector("#calculateMonth");
    const viewSalaryMonth = root.querySelector("#viewSalaryMonth");

    let employees = [];
    let salaryData = [];

    // ==========================
    // LOCAL STORAGE
    // ==========================
    const saveViewMonth = (m) => localStorage.setItem("salary_last_view_month", m);
    const loadViewMonth = () => localStorage.getItem("salary_last_view_month");

    const saveCalcMonth = (m) => localStorage.setItem("salary_last_calc_month", m);
    const loadCalcMonth = () => localStorage.getItem("salary_last_calc_month");

    const saveSalaryData = (month, data) => {
        localStorage.setItem("salary_data_" + month, JSON.stringify(data));
    };

    const loadSalaryDataCache = (month) => {
        const raw = localStorage.getItem("salary_data_" + month);
        return raw ? JSON.parse(raw) : [];
    };

    // ==========================
    // LOAD EMPLOYEES
    // ==========================
    async function loadEmployees() {
        try {
            employees = await getEmployees();
            if (salaryData.length > 0) renderSalaryTable();
        } catch (e) {
            console.error("Không thể tải danh sách nhân viên:", e);
        }
    }

    function getEmployeeName(employeeId) {
        const emp = employees.find(
            (e) => e.employeeCode === employeeId || e.id === employeeId
        );
        return emp ? emp.name : `NV-${employeeId}`;
    }

    function formatMoney(value) {
        if (value == null) return "0 ₫";
        return Number(value).toLocaleString("vi-VN") + " ₫";
    }

    function renderSalaryTable() {
        tbody.innerHTML = "";

        if (salaryData.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" style="text-align: center; padding: 24px; color: #6b7280;">
                        Chưa có dữ liệu lương cho tháng này
                    </td>
                </tr>`;
            return;
        }

        salaryData.forEach((record, index) => {
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td>${index + 1}</td>
                <td>${record.employeeId}</td>
                <td>${getEmployeeName(record.employeeId)}</td>
                <td>${record.month}</td>
                <td>${formatMoney(record.baseSalary)}</td>
                <td>${formatMoney(record.overtimeSalary)}</td>
                <td>${formatMoney(record.absentPenalty)}</td>
                <td style="font-weight:600; color:#2563eb;">${formatMoney(record.finalSalary)}</td>
            `;
            tbody.appendChild(tr);
        });
    }

    // ==========================
    // CALCULATE SALARY
    // ==========================
    btnCalculate.addEventListener("click", async () => {
        const month = calculateMonth.value;

        if (!month) return alert("Vui lòng chọn tháng.");

        saveCalcMonth(month);

        try {
            btnCalculate.disabled = true;
            btnCalculate.textContent = "Đang tính...";
            calculateMessage.innerHTML = "";

            const result = await calculateSalary(month);

            calculateMessage.innerHTML = `<div class="success-message">${result}</div>`;

            // Auto reload if matching month
            if (viewSalaryMonth.value === month) {
                await loadSalary(month);
            }

        } catch (e) {
            calculateMessage.innerHTML = `<div class="error-message">${e.message}</div>`;
        } finally {
            btnCalculate.disabled = false;
            btnCalculate.textContent = "Tính lương";
        }
    });

    // ==========================
    // LOAD SALARY
    // ==========================
    async function loadSalary(month) {
        if (!month) return alert("Vui lòng chọn tháng.");

        saveViewMonth(month);

        try {
            btnLoadSalary.disabled = true;
            btnLoadSalary.textContent = "Đang tải...";

            salaryData = await getSalaryByMonth(month);

            saveSalaryData(month, salaryData);

            renderSalaryTable();
        } catch (e) {
            salaryData = loadSalaryDataCache(month);
            renderSalaryTable();
        } finally {
            btnLoadSalary.disabled = false;
            btnLoadSalary.textContent = "Tải dữ liệu";
        }
    }

    btnLoadSalary.addEventListener("click", async () => {
        await loadSalary(viewSalaryMonth.value);
    });

    // ==========================
    // RESTORE STATE
    // ==========================
    const now = new Date();
    const currentMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2,"0")}`;

    // Calculate month restore
    const lastCalc = loadCalcMonth();
    calculateMonth.value = lastCalc || currentMonth;

    // View salary month restore
    const lastView = loadViewMonth();
    viewSalaryMonth.value = lastView || currentMonth;

    // Restore salary table
    if (lastView) {
        salaryData = loadSalaryDataCache(lastView);
        renderSalaryTable();
    }

    loadEmployees();

    return root;
}
