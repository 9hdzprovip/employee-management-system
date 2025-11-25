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
      <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 24px; margin-top: 16px;">
        <div class="stats-card" id="totalSalaryCard">
          <h3>Tổng quỹ lương</h3>
          <p class="value" id="totalSalaryValue">-</p>
        </div>
        <div class="chart-container-small">
          <canvas id="salaryChart"></canvas>
        </div>
      </div>
    </section>
  `;

    let employees = [];
    let overtimeChart = null;
    let salaryChart = null;

    // Load employees for name mapping
    async function loadEmployees() {
        try {
            employees = await getEmployees();
        } catch (e) {
            console.error("Không thể tải danh sách nhân viên:", e);
        }
    }

    function getEmployeeName(employeeId) {
        const emp = employees.find((e) => e.employeeCode === employeeId || e.id === employeeId);
        return emp ? emp.name : `NV-${employeeId}`;
    }

    function formatMoney(value) {
        if (value == null) return "0 ₫";
        return Number(value).toLocaleString("vi-VN") + " ₫";
    }

    // Load total employees
    async function loadTotalEmployees() {
        try {
            const total = await getTotalEmployees();
            root.querySelector("#totalEmployeesValue").textContent = total;
        } catch (e) {
            root.querySelector("#totalEmployeesValue").textContent = "Lỗi";
            console.error("Lỗi tải tổng số nhân viên:", e);
        }
    }

    // Load and render overtime chart
    async function loadOvertimeData(month) {
        if (!month) {
            alert("Vui lòng chọn tháng.");
            return;
        }

        try {
            const data = await getTopOvertime(month);
            
            // Process data - handle both cases: with name or without
            const labels = [];
            const hours = [];
            
            data.forEach((item) => {
                if (item.name) {
                    labels.push(item.name);
                    hours.push(item.overtimeHours || 0);
                } else if (item.employeeId) {
                    labels.push(getEmployeeName(item.employeeId));
                    hours.push(item.overtimeHours || 0);
                }
            });

            // Destroy existing chart if it exists
            if (overtimeChart) {
                overtimeChart.destroy();
            }

            // Create new chart
            const ctx = root.querySelector("#overtimeChart").getContext("2d");
            overtimeChart = new Chart(ctx, {
                type: "bar",
                data: {
                    labels: labels,
                    datasets: [{
                        label: "Giờ tăng ca",
                        data: hours,
                        backgroundColor: "rgba(37, 99, 235, 0.7)",
                        borderColor: "rgba(37, 99, 235, 1)",
                        borderWidth: 2,
                        borderRadius: 8,
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: {
                        legend: {
                            display: false
                        },
                        title: {
                            display: true,
                            text: `Top nhân viên tăng ca - Tháng ${month}`,
                            font: {
                                size: 16,
                                weight: "bold"
                            },
                            color: "#1f2937"
                        }
                    },
                    scales: {
                        y: {
                            beginAtZero: true,
                            ticks: {
                                callback: function(value) {
                                    return value + " giờ";
                                }
                            },
                            grid: {
                                color: "rgba(0, 0, 0, 0.05)"
                            }
                        },
                        x: {
                            grid: {
                                display: false
                            }
                        }
                    }
                }
            });
        } catch (e) {
            alert("Lỗi: " + e.message);
            if (overtimeChart) {
                overtimeChart.destroy();
                overtimeChart = null;
            }
        }
    }

    // Load and render salary chart
    async function loadSalaryData(month) {
        if (!month) {
            alert("Vui lòng chọn tháng.");
            return;
        }

        try {
            const total = await getTotalSalary(month);
            root.querySelector("#totalSalaryValue").textContent = formatMoney(total);

            // Destroy existing chart if it exists
            if (salaryChart) {
                salaryChart.destroy();
            }

            // Create donut chart
            const ctx = root.querySelector("#salaryChart").getContext("2d");
            salaryChart = new Chart(ctx, {
                type: "doughnut",
                data: {
                    labels: ["Tổng quỹ lương"],
                    datasets: [{
                        data: [total],
                        backgroundColor: [
                            "rgba(37, 99, 235, 0.8)",
                            "rgba(229, 231, 235, 0.3)"
                        ],
                        borderColor: [
                            "rgba(37, 99, 235, 1)",
                            "rgba(229, 231, 235, 1)"
                        ],
                        borderWidth: 2
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: {
                        legend: {
                            display: true,
                            position: "bottom"
                        },
                        title: {
                            display: true,
                            text: `Quỹ lương tháng ${month}`,
                            font: {
                                size: 14,
                                weight: "bold"
                            },
                            color: "#1f2937"
                        },
                        tooltip: {
                            callbacks: {
                                label: function(context) {
                                    return formatMoney(context.parsed);
                                }
                            }
                        }
                    }
                }
            });
        } catch (e) {
            alert("Lỗi: " + e.message);
            root.querySelector("#totalSalaryValue").textContent = "Lỗi";
            if (salaryChart) {
                salaryChart.destroy();
                salaryChart = null;
            }
        }
    }

    // Event listeners
    const btnLoadOvertime = root.querySelector("#btnLoadOvertime");
    const btnLoadSalary = root.querySelector("#btnLoadSalary");
    const overtimeMonth = root.querySelector("#overtimeMonth");
    const salaryMonth = root.querySelector("#salaryMonth");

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

    // Set default month to current month
    const now = new Date();
    const currentMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}`;
    overtimeMonth.value = currentMonth;
    salaryMonth.value = currentMonth;

    // Initialize
    loadEmployees();
    loadTotalEmployees();
    // Auto-load current month data
    loadOvertimeData(currentMonth);
    loadSalaryData(currentMonth);

    return root;
}

