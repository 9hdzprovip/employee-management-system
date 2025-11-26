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

    // ==========================
    // DOM ELEMENTS
    // ==========================
    const tbody = root.querySelector("#attendanceTable tbody");
    const btnUpload = root.querySelector("#btnUpload");
    const btnLoadAttendance = root.querySelector("#btnLoadAttendance");
    const uploadMessage = root.querySelector("#uploadMessage");
    const excelFile = root.querySelector("#excelFile");
    const uploadMonth = root.querySelector("#uploadMonth");
    const viewMonth = root.querySelector("#viewMonth");

    let employees = [];
    let attendanceData = [];

    // ==========================
    // LOCAL STORAGE HELPERS
    // ==========================
    const saveState = (month, data) => {
        localStorage.setItem("att_last_month", month);
        localStorage.setItem("att_data_" + month, JSON.stringify(data));
    };

    const loadState = (month) => {
        const raw = localStorage.getItem("att_data_" + month);
        return raw ? JSON.parse(raw) : [];
    };

    const loadLastMonth = () => localStorage.getItem("att_last_month");

    const saveUploadMonth = (m) =>
        localStorage.setItem("att_upload_month", m);

    const loadUploadMonth = () =>
        localStorage.getItem("att_upload_month");

    // ==========================
    // LOAD EMPLOYEES
    // ==========================
    async function loadEmployees() {
        try {
            employees = await getEmployees();

            // Re-render because employee names rely on employees list
            if (attendanceData.length > 0) renderAttendanceTable();

        } catch (e) {
            console.error("Lỗi tải danh sách nhân viên:", e);
        }
    }

    const getEmployeeName = (id) => {
        const emp = employees.find(e => e.employeeCode === id || e.id === id);
        return emp ? emp.name : `NV-${id}`;
    };

    // ==========================
    // RENDER TABLE
    // ==========================
    function renderAttendanceTable() {
        tbody.innerHTML = "";

        if (!attendanceData || attendanceData.length === 0) {
            tbody.innerHTML = `
            <tr>
                <td colspan="8" style="text-align:center; padding:24px; color:#6b7280;">
                    Chưa có dữ liệu chấm công cho tháng này
                </td>
            </tr>`;
            return;
        }

        attendanceData.forEach((r, i) => {
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td>${i + 1}</td>
                <td>${r.employeeId}</td>
                <td>${getEmployeeName(r.employeeId)}</td>
                <td>${r.month}</td>
                <td>${r.workDays ?? 0}</td>
                <td>${r.leaveDays ?? 0}</td>
                <td>${r.absentDays ?? 0}</td>
                <td>${r.overtimeHours ?? 0}</td>
            `;
            tbody.appendChild(tr);
        });
    }

    // ==========================
    // UPLOAD
    // ==========================
    btnUpload.addEventListener("click", async () => {
        const month = uploadMonth.value;
        const file = excelFile.files[0];

        if (!month) return alert("Vui lòng chọn tháng.");
        if (!file) return alert("Vui lòng chọn file Excel.");

        saveUploadMonth(month); // <-- SAVE MONTH USER SELECTED

        try {
            btnUpload.disabled = true;
            btnUpload.textContent = "Đang upload...";

            const msg = await uploadAttendanceExcel(file, month);
            uploadMessage.innerHTML = `<div class="success-message">${msg}</div>`;

            const data = await getAttendanceByMonth(month);

            saveState(month, data);

            if (viewMonth.value === month) {
                attendanceData = data;
                renderAttendanceTable();
            }

        } catch (e) {
            uploadMessage.innerHTML = `<div class="error-message">${e.message}</div>`;
        } finally {
            btnUpload.disabled = false;
            btnUpload.textContent = "Upload file";
        }
    });

    // ==========================
    // LOAD BY MONTH
    // ==========================
    btnLoadAttendance.addEventListener("click", async () => {
        const month = viewMonth.value;

        if (!month) return alert("Vui lòng chọn tháng.");

        try {
            btnLoadAttendance.disabled = true;
            btnLoadAttendance.textContent = "Đang tải...";

            const data = await getAttendanceByMonth(month);
            attendanceData = data;

            saveState(month, data);

            renderAttendanceTable();

        } catch (e) {
            // fallback
            attendanceData = loadState(month);
            renderAttendanceTable();
        } finally {
            btnLoadAttendance.disabled = false;
            btnLoadAttendance.textContent = "Tải dữ liệu";
        }
    });

    // ==========================
    // RESTORE STATE
    // ==========================
    const lastView = loadLastMonth();
    const lastUpload = loadUploadMonth();

    // Default = current month
    const now = new Date();
    const currentMonth = `${now.getFullYear()}-${String(
        now.getMonth() + 1
    ).padStart(2, "0")}`;

    // Restore upload month
    uploadMonth.value = lastUpload || currentMonth;

    // Restore view month + table
    if (lastView) {
        viewMonth.value = lastView;
        attendanceData = loadState(lastView);
    } else {
        viewMonth.value = currentMonth;
    }

    renderAttendanceTable();
    loadEmployees();

    return root;
}
