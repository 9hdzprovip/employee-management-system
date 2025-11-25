// src/pages/AttendancePage.js
import { uploadAttendanceExcel, getAttendanceByMonth } from "../api/attendance.js";
import { getEmployees } from "../api/employees.js";

export function AttendancePage() {
    const root = document.createElement("div");
    root.className = "app-container";

    root.innerHTML = `
    <div class="header">
      <div>
        <h1>Quản lý chấm công</h1>
        <p class="subtitle">Upload file Excel chấm công và xem dữ liệu theo tháng.</p>
      </div>
    </div>

    <section class="card">
      <div class="card-header">
        <h2>Upload file chấm công</h2>
      </div>
      <div class="form-grid" style="grid-template-columns: 1fr 1fr;">
        <div class="form-group">
          <label for="uploadMonth">Tháng (YYYY-MM) *</label>
          <input class="input" id="uploadMonth" type="month" required />
        </div>
        <div class="form-group">
          <label for="excelFile">File Excel (.xlsx, .xls) *</label>
          <input class="input" id="excelFile" type="file" accept=".xlsx,.xls" />
        </div>
      </div>
      <div class="form-actions">
        <button class="btn btn-primary" id="btnUpload">Upload file</button>
      </div>
      <div id="uploadMessage"></div>
    </section>

    <section class="card">
      <div class="card-header">
        <h2>Xem chấm công theo tháng</h2>
      </div>
      <div class="month-selector">
        <label for="viewMonth">Chọn tháng:</label>
        <input class="input" id="viewMonth" type="month" />
        <button class="btn btn-primary" id="btnLoadAttendance">Tải dữ liệu</button>
      </div>
      <div class="table-wrapper">
        <table class="table" id="attendanceTable">
          <thead>
            <tr>
              <th>STT</th>
              <th>Mã NV</th>
              <th>Tên nhân viên</th>
              <th>Tháng</th>
              <th>Số ngày làm</th>
              <th>Số ngày nghỉ</th>
              <th>Số ngày vắng</th>
              <th>Giờ tăng ca</th>
            </tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
    </section>
  `;

    const tbody = root.querySelector("#attendanceTable tbody");
    const btnUpload = root.querySelector("#btnUpload");
    const btnLoadAttendance = root.querySelector("#btnLoadAttendance");
    const uploadMessage = root.querySelector("#uploadMessage");
    const excelFile = root.querySelector("#excelFile");
    const uploadMonth = root.querySelector("#uploadMonth");
    const viewMonth = root.querySelector("#viewMonth");

    let employees = [];
    let attendanceData = [];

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

    function renderAttendanceTable() {
        tbody.innerHTML = "";

        if (attendanceData.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" style="text-align: center; padding: 24px; color: #6b7280;">
                        Chưa có dữ liệu chấm công cho tháng này
                    </td>
                </tr>
            `;
            return;
        }

        attendanceData.forEach((record, index) => {
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td>${index + 1}</td>
                <td>${record.employeeId || ""}</td>
                <td>${getEmployeeName(record.employeeId)}</td>
                <td>${record.month || ""}</td>
                <td>${record.workDays ?? 0}</td>
                <td>${record.leaveDays ?? 0}</td>
                <td>${record.absentDays ?? 0}</td>
                <td>${record.overtimeHours ?? 0}</td>
            `;
            tbody.appendChild(tr);
        });
    }

    // Upload Excel file
    btnUpload.addEventListener("click", async () => {
        const month = uploadMonth.value;
        const file = excelFile.files[0];

        if (!month) {
            alert("Vui lòng chọn tháng.");
            return;
        }

        if (!file) {
            alert("Vui lòng chọn file Excel.");
            return;
        }

        // Validate file extension
        const fileName = file.name.toLowerCase();
        if (!fileName.endsWith(".xlsx") && !fileName.endsWith(".xls")) {
            alert("Chỉ chấp nhận file .xlsx hoặc .xls");
            return;
        }

        try {
            btnUpload.disabled = true;
            btnUpload.textContent = "Đang upload...";
            uploadMessage.innerHTML = "";

            const result = await uploadAttendanceExcel(file, month);
            uploadMessage.innerHTML = `<div class="success-message">${result}</div>`;
            
            // Clear file input
            excelFile.value = "";
            
            // Auto-reload attendance if viewing the same month
            if (viewMonth.value === month) {
                await loadAttendanceData(month);
            }
        } catch (e) {
            uploadMessage.innerHTML = `<div class="error-message">Lỗi: ${e.message}</div>`;
        } finally {
            btnUpload.disabled = false;
            btnUpload.textContent = "Upload file";
        }
    });

    // Load attendance data
    async function loadAttendanceData(month) {
        if (!month) {
            alert("Vui lòng chọn tháng.");
            return;
        }

        try {
            btnLoadAttendance.disabled = true;
            btnLoadAttendance.textContent = "Đang tải...";
            attendanceData = await getAttendanceByMonth(month);
            renderAttendanceTable();
        } catch (e) {
            alert("Lỗi: " + e.message);
            attendanceData = [];
            renderAttendanceTable();
        } finally {
            btnLoadAttendance.disabled = false;
            btnLoadAttendance.textContent = "Tải dữ liệu";
        }
    }

    btnLoadAttendance.addEventListener("click", async () => {
        const month = viewMonth.value;
        await loadAttendanceData(month);
    });

    // Set default month to current month
    const now = new Date();
    const currentMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}`;
    uploadMonth.value = currentMonth;
    viewMonth.value = currentMonth;

    // Initialize
    loadEmployees();

    return root;
}

