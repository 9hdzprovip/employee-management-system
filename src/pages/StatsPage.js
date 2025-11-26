// src/pages/StatsPage.js
import { getTotalEmployees, getTopOvertime, getTotalSalary } from "../api/stats.js";
import { getEmployees } from "../api/employees.js";

export function StatsPage() {

    const root = document.createElement("div");
    root.className = "app-container";

    root.innerHTML = `
    <div class="header">
      <div>
        <h1>Thống kê</h1>
        <p class="subtitle">Xem các thống kê về nhân viên, tăng ca và quỹ lương.</p>
      </div>
    </div>

    <section class="card">
      <div class="card-header">
        <h2>Tổng số nhân viên</h2>
      </div>
      <div class="stats-card" id="totalEmployeesCard">
        <h3>Tổng số nhân viên</h3>
        <p class="value" id="totalEmployeesValue">-</p>
      </div>
    </section>

    <section class="card">
      <div class="card-header">
        <h2>Top nhân viên tăng ca nhiều nhất</h2>
      </div>
      <div class="month-selector">
        <label for="overtimeMonth">Chọn tháng:</label>
        <input class="input" id="overtimeMonth" type="month" />
        <button class="btn btn-primary" id="btnLoadOvertime">Tải dữ liệu</button>
      </div>
      <div class="chart-container">
        <canvas id="overtimeChart"></canvas>
      </div>
    </section>

    <section class="card">
      <div class="card-header">
        <h2>Tổng quỹ lương</h2>
      </div>
      <div class="month-selector">
        <label for="salaryMonth">Chọn tháng:</label>
        <input class="input" id="salaryMonth" type="month" />
        <button class="btn btn-primary" id="btnLoadSalary">Tải dữ liệu</button>
      </div>

      <div class="stats-card" style="margin-top: 16px">
        <h3>Tổng quỹ lương</h3>
        <p class="value" id="totalSalaryValue">-</p>
      </div>
    </section>
  `;

    // ================================
    // DOM
    // ================================
    let overtimeChart = null;

    const overtimeMonth = root.querySelector("#overtimeMonth");
    const salaryMonth = root.querySelector("#salaryMonth");

    const btnLoadOvertime = root.querySelector("#btnLoadOvertime");
    const btnLoadSalary = root.querySelector("#btnLoadSalary");

    const totalSalaryValue = root.querySelector("#totalSalaryValue");

    let employees = [];

    // ================================
    // LOCAL STORAGE KEYS
    // ================================
    const keyOvertimeMonth = "stats_overtime_month";
    const keyOvertimeData = "stats_overtime_data";

    const keySalaryMonth = "stats_salary_month";
    const keySalaryValue = "stats_salary_value";

    // ================================
    // HELPERS
    // ================================
    function saveOvertime(month, data) {
        localStorage.setItem(keyOvertimeMonth, month);
        localStorage.setItem(keyOvertimeData, JSON.stringify(data));
    }

    function loadOvertime() {
        return {
            month: localStorage.getItem(keyOvertimeMonth),
            data: JSON.parse(localStorage.getItem(keyOvertimeData) || "[]")
        };
    }

    function saveSalary(month, total) {
        localStorage.setItem(keySalaryMonth, month);
        localStorage.setItem(keySalaryValue, total);
    }

    function loadSalary() {
        return {
            month: localStorage.getItem(keySalaryMonth),
            total: localStorage.getItem(keySalaryValue)
        };
    }

    async function loadEmployees() {
        try {
            employees = await getEmployees();
        } catch (e) {
            console.error("Lỗi tải nhân viên:", e);
        }
    }

    function getEmployeeName(id) {
        const emp = employees.find(e => e.employeeCode === id || e.id === id);
        return emp ? emp.name : "NV-" + id;
    }

    function formatMoney(v) {
        if (!v) return "0 ₫";
        return Number(v).toLocaleString("vi-VN") + " ₫";
    }

    // ================================
    // LOAD TOTAL EMPLOYEES
    // ================================
    async function loadTotalEmployees() {
        try {
            const total = await getTotalEmployees();
            root.querySelector("#totalEmployeesValue").textContent = total;
        } catch (e) {
            root.querySelector("#totalEmployeesValue").textContent = "Lỗi";
        }
    }

    // ================================
    // LOAD OVERTIME CHART
    // ================================
    async function loadOvertimeData(month) {
        if (!month) return alert("Vui lòng chọn tháng.");

        try {
            const data = await getTopOvertime(month);

            saveOvertime(month, data);

            const labels = [];
            const hours = [];

            data.forEach(item => {
                labels.push(
                    item.name ||
                    getEmployeeName(item.employeeId)
                );
                hours.push(item.overtimeHours || 0);
            });

            if (overtimeChart) overtimeChart.destroy();

            const ctx = root.querySelector("#overtimeChart").getContext("2d");
            overtimeChart = new Chart(ctx, {
                type: "bar",
                data: {
                    labels,
                    datasets: [{
                        label: "Giờ tăng ca",
                        data: hours,
                        backgroundColor: "rgba(37,99,235,0.8)",
                        borderRadius: 8
                    }]
                },
                options: {
                    responsive: true,
                    plugins: {
                        title: {
                            display: true,
                            text: `Top tăng ca - Tháng ${month}`
                        }
                    }
                }
            });

        } catch (e) {
            alert("Lỗi: " + e.message);
        }
    }

    // ================================
    // LOAD TOTAL SALARY
    // ================================
    async function loadSalaryData(month) {
        if (!month) return alert("Vui lòng chọn tháng.");

        try {
            const total = await getTotalSalary(month);

            saveSalary(month, total);

            totalSalaryValue.textContent = formatMoney(total);

        } catch (e) {
            alert("Lỗi: " + e.message);
            totalSalaryValue.textContent = "Lỗi";
        }
    }

    // ================================
    // EVENT LISTENERS
    // ================================
    btnLoadOvertime.addEventListener("click", async () => {
        const month = overtimeMonth.value;
        btnLoadOvertime.disabled = true;
        btnLoadOvertime.textContent = "Đang tải...";
        await loadOvertimeData(month);
        btnLoadOvertime.disabled = false;
        btnLoadOvertime.textContent = "Tải dữ liệu";
    });

    btnLoadSalary.addEventListener("click", async () => {
        const month = salaryMonth.value;
        btnLoadSalary.disabled = true;
        btnLoadSalary.textContent = "Đang tải...";
        await loadSalaryData(month);
        btnLoadSalary.disabled = false;
        btnLoadSalary.textContent = "Tải dữ liệu";
    });

    // ================================
    // RESTORE SAVED STATE
    // ================================
    const now = new Date();
    const current = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}`;

    // Restore overtime
    const savedOT = loadOvertime();
    overtimeMonth.value = savedOT.month || current;

    if (savedOT.data.length > 0) {
        loadEmployees().then(() => {
            loadOvertimeData(savedOT.month);
        });
    }

    // Restore salary
    const savedSalary = loadSalary();
    salaryMonth.value = savedSalary.month || current;
    totalSalaryValue.textContent = savedSalary.total
        ? formatMoney(savedSalary.total)
        : "-";

    // ================================
    // INITIAL LOAD
    // ================================
    loadEmployees();
    loadTotalEmployees();

    return root;
}
