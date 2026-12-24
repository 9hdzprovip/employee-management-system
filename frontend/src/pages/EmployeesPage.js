// src/pages/EmployeesPage.js
import {
    getEmployees,
    searchEmployees,
    createEmployee,
    updateEmployee,
    deleteEmployee,
} from "../api/employees.js";
import { escapeHtml } from "../utils/html.js";

export function EmployeesPage() {
    const root = document.createElement("div");
    root.className = "app-container";

    root.innerHTML = `
    <div class="header">
      <div>
        <h1>QUẢN LÝ NHÂN VIÊN</h1>
      </div>
    </div>

    <section class="card">
      <div class="card-header">
        <h2>Danh sách nhân viên</h2>
        <div class="search-row">
          <input
            class="input"
            id="searchName"
            placeholder="Tìm theo tên nhân viên..."
          />
          <button class="btn btn-primary" id="btnSearch">Tìm kiếm</button>
          <button class="btn btn-secondary" id="btnResetSearch">Hiển thị tất cả</button>
        </div>
      </div>
      <div class="table-wrapper">
        <table class="table" id="employeeTable">
          <thead>
            <tr>
              <th>STT</th>
              <th>Mã NV</th>
              <th>Tên</th>
              <th>Giới tính</th>
              <th>Chức vụ</th>
              <th>Số điện thoại</th>
              <th>Lương cơ bản</th>
              <th style="width: 140px;">Thao tác</th>
            </tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
    </section>

    <section class="card">
      <div class="card-header">
        <h2>Thêm nhân viên</h2>
      </div>
      <div class="form-grid">
        <div class="form-group">
          <label for="name">Tên nhân viên *</label>
          <input class="input" id="name" placeholder="VD: Nguyễn Văn A" />
        </div>
        <div class="form-group">
          <label>Giới tính *</label>
          <div class="radio-group">
            <div class="radio-option">
              <input type="radio" id="genderNam" name="gender" value="Nam" />
              <label for="genderNam">Nam</label>
            </div>
            <div class="radio-option">
              <input type="radio" id="genderNu" name="gender" value="Nữ" />
              <label for="genderNu">Nữ</label>
            </div>
          </div>
        </div>
        <div class="form-group">
          <label for="position">Chức vụ *</label>
          <select class="input" id="position">
            <option value="">-- Chọn chức vụ --</option>
            <option value="Nhân viên">Nhân viên</option>
            <option value="Trưởng nhóm">Trưởng nhóm</option>
            <option value="Quản lý">Quản lý</option>
            <option value="Phó giám đốc">Phó giám đốc</option>
            <option value="Giám đốc">Giám đốc</option>
          </select>
        </div>
        <div class="form-group">
          <label for="phone">Số điện thoại *</label>
          <input class="input" id="phone" type="tel" placeholder="VD: 0912345678" />
        </div>
        <div class="form-group">
          <label for="baseSalary">Lương cơ bản *</label>
          <input class="input" id="baseSalary" type="number" min="1" step="1000" placeholder="VD: 10000000" />
        </div>
        <div class="form-group">
          <label for="birthDate">Ngày sinh *</label>
          <input class="input" id="birthDate" type="date" />
        </div>
        <div class="form-group">
          <label for="hireDate">Ngày vào làm *</label>
          <input class="input" id="hireDate" type="date" />
        </div>
      </div>
      <div class="form-actions">
        <button class="btn btn-success" id="btnAdd">Tạo mới</button>
      </div>
    </section>

    <section class="card">
      <div class="card-header">
        <h2>Cập nhật nhân viên</h2>
        <p class="hint">Chọn nút "Sửa" ở bảng phía trên để nạp dữ liệu vào form này.</p>
      </div>
      <div class="form-grid">
        <div class="form-group">
          <label for="u_employeeCode">Mã nhân viên </label>
          <input class="input" id="u_employeeCode" disabled />
        </div>
        <div class="form-group">
          <label for="u_name">Tên nhân viên *</label>
          <input class="input" id="u_name" />
        </div>
        <div class="form-group">
          <label>Giới tính *</label>
          <div class="radio-group">
            <div class="radio-option">
              <input type="radio" id="u_genderNam" name="u_gender" value="Nam" />
              <label for="u_genderNam">Nam</label>
            </div>
            <div class="radio-option">
              <input type="radio" id="u_genderNu" name="u_gender" value="Nữ" />
              <label for="u_genderNu">Nữ</label>
            </div>
          </div>
        </div>
        <div class="form-group">
          <label for="u_position">Chức vụ *</label>
          <select class="input" id="u_position">
            <option value="">-- Chọn chức vụ --</option>
            <option value="Nhân viên">Nhân viên</option>
            <option value="Trưởng nhóm">Trưởng nhóm</option>
            <option value="Quản lý">Quản lý</option>
            <option value="Phó giám đốc">Phó giám đốc</option>
            <option value="Giám đốc">Giám đốc</option>
          </select>
        </div>
        <div class="form-group">
          <label for="u_phone">Số điện thoại *</label>
          <input class="input" id="u_phone" type="tel" />
        </div>
        <div class="form-group">
          <label for="u_baseSalary">Lương cơ bản *</label>
          <input class="input" id="u_baseSalary" type="number" min="1" step="1000" />
        </div>
        <div class="form-group">
          <label for="u_birthDate">Ngày sinh *</label>
          <input class="input" id="u_birthDate" type="date" />
        </div>
        <div class="form-group">
          <label for="u_hireDate">Ngày vào làm *</label>
          <input class="input" id="u_hireDate" type="date" />
        </div>
      </div>
      <div class="form-actions">
        <button class="btn btn-warning" id="btnUpdate">Lưu thay đổi</button>
      </div>
    </section>
  `;

    const tbody = root.querySelector("#employeeTable tbody");
    const btnAdd = root.querySelector("#btnAdd");
    const btnUpdate = root.querySelector("#btnUpdate");
    const searchNameInput = root.querySelector("#searchName");
    const btnSearch = root.querySelector("#btnSearch");
    const btnResetSearch = root.querySelector("#btnResetSearch");

    let employees = [];
    let currentEditEmployeeCode = null;
    let originalEditData = null;

    function formatMoney(value) {
        if (value == null) return "";
        return Number(value).toLocaleString("vi-VN") + " ₫";
    }

    function validatePhone(phone, excludeEmployeeCode = null) {
        if (!phone || phone.trim() === "") {
            return "Số điện thoại không được để trống";
        }
        if (!/^[0-9]{9,12}$/.test(phone.trim())) {
            return "Số điện thoại phải từ 9-12 chữ số";
        }
        // Check uniqueness
        const existing = employees.find(
            (e) => e.phone === phone.trim() && e.employeeCode !== excludeEmployeeCode
        );
        if (existing) {
            return "Số điện thoại đã tồn tại";
        }
        return null;
    }

    function renderTable() {
        tbody.innerHTML = "";

        if (employees.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" style="text-align: center; padding: 24px; color: #6b7280;">
                        Chưa có dữ liệu nhân viên
                    </td>
                </tr>
            `;
            return;
        }

        employees.forEach((emp, index) => {
            const tr = document.createElement("tr");
            tr.innerHTML = `
        <td>${index + 1}</td>
        <td>${emp.employeeCode || ""}</td>
        <td>${escapeHtml(emp.name)}</td>
        <td>${escapeHtml(emp.gender)}</td>
        <td>${escapeHtml(emp.position)}</td>
        <td>${escapeHtml(emp.phone)}</td>
        <td>${formatMoney(emp.baseSalary)}</td>
        <td>
          <button class="btn btn-small btn-warning" data-edit="${emp.employeeCode}">Sửa</button>
          <button class="btn btn-small btn-danger" data-delete="${emp.employeeCode}">Xóa</button>
        </td>
      `;
            tbody.appendChild(tr);
        });

        // Attach edit event listeners
        tbody.querySelectorAll("[data-edit]").forEach((btn) => {
            const employeeCode = btn.getAttribute("data-edit");
            btn.addEventListener("click", () => {
                const emp = employees.find((e) => String(e.employeeCode) === String(employeeCode));
                if (!emp) return;
                currentEditEmployeeCode = emp.employeeCode;
                originalEditData = {
                    name: emp.name || "",
                    gender: emp.gender || "",
                    position: emp.position || "",
                    phone: emp.phone || "",
                    baseSalary: emp.baseSalary || "",
                    birthDate: emp.birthDate || "",
                    hireDate: emp.hireDate || "",
                };

                root.querySelector("#u_employeeCode").value = emp.employeeCode;
                root.querySelector("#u_name").value = originalEditData.name;
                root.querySelector(`#u_gender${originalEditData.gender === "Nam" ? "Nam" : "Nu"}`).checked = true;
                root.querySelector("#u_position").value = originalEditData.position;
                root.querySelector("#u_phone").value = originalEditData.phone;
                root.querySelector("#u_baseSalary").value = originalEditData.baseSalary;
                root.querySelector("#u_birthDate").value = originalEditData.birthDate;
                root.querySelector("#u_hireDate").value = originalEditData.hireDate;
            });
        });

        // Attach delete event listeners
        tbody.querySelectorAll("[data-delete]").forEach((btn) => {
            const employeeCode = btn.getAttribute("data-delete");
            btn.addEventListener("click", async () => {
                if (!confirm("Bạn có chắc muốn xóa nhân viên này?")) return;
                try {
                    await deleteEmployee(employeeCode);
                    employees = employees.filter((e) => String(e.employeeCode) !== String(employeeCode));
                    renderTable();
                } catch (e) {
                    alert(e.message);
                }
            });
        });
    }

    // Auto-load tất cả nhân viên
    async function loadEmployees() {
        try {
            employees = await getEmployees();
            renderTable();
        } catch (e) {
            alert("Lỗi: " + e.message);
        }
    }

    // Tìm kiếm nhân viên theo tên, dùng API /employees/search?name=
    async function handleSearch() {
        const name = searchNameInput.value.trim();

        // Nếu ô tìm kiếm trống => load lại toàn bộ danh sách
        if (!name) {
            await loadEmployees();
            return;
        }

        try {
            btnSearch.disabled = true;
            btnSearch.textContent = "Đang tìm...";
            employees = await searchEmployees(name);
            renderTable();
        } catch (e) {
            alert("Lỗi: " + e.message);
        } finally {
            btnSearch.disabled = false;
            btnSearch.textContent = "Tìm kiếm";
        }
    }

    // Create new employee
    btnAdd.addEventListener("click", async () => {
        const name = root.querySelector("#name").value.trim();
        const genderRadio = root.querySelector('input[name="gender"]:checked');
        const gender = genderRadio ? genderRadio.value : "";
        const position = root.querySelector("#position").value;
        const phone = root.querySelector("#phone").value.trim();
        const baseSalary = Number(root.querySelector("#baseSalary").value);
        const birthDate = root.querySelector("#birthDate").value;
        const hireDate = root.querySelector("#hireDate").value;

        // Validation
        if (!name) {
            alert("Vui lòng nhập tên nhân viên.");
            return;
        }
        if (!gender) {
            alert("Vui lòng chọn giới tính.");
            return;
        }
        if (!position) {
            alert("Vui lòng chọn chức vụ.");
            return;
        }
        const phoneError = validatePhone(phone);
        if (phoneError) {
            alert(phoneError);
            return;
        }
        if (!baseSalary || baseSalary <= 0) {
            alert("Lương cơ bản phải lớn hơn 0.");
            return;
        }
        if (!birthDate) {
            alert("Vui lòng nhập ngày sinh.");
            return;
        }
        if (!hireDate) {
            alert("Vui lòng nhập ngày vào làm.");
            return;
        }

        const dto = { 
            name, 
            gender, 
            position, 
            phone, 
            baseSalary,
            birthDate,
            hireDate
        };

        try {
            btnAdd.disabled = true;
            btnAdd.textContent = "Đang tạo...";
            const created = await createEmployee(dto);
            employees.push(created);
            renderTable();
            // Clear form
            root.querySelector("#name").value = "";
            root.querySelector('input[name="gender"]:checked').checked = false;
            root.querySelector("#position").value = "";
            root.querySelector("#phone").value = "";
            root.querySelector("#baseSalary").value = "";
            root.querySelector("#birthDate").value = "";
            root.querySelector("#hireDate").value = "";
            alert("Tạo nhân viên thành công!");
        } catch (e) {
            alert("Lỗi: " + e.message);
        } finally {
            btnAdd.disabled = false;
            btnAdd.textContent = "Tạo mới";
        }
    });

    // Update employee
    btnUpdate.addEventListener("click", async () => {
        if (!currentEditEmployeeCode) {
            alert("Bạn chưa chọn nhân viên để sửa (bấm nút Sửa ở bảng).");
            return;
        }

        const name = root.querySelector("#u_name").value.trim();
        const genderRadio = root.querySelector('input[name="u_gender"]:checked');
        const gender = genderRadio ? genderRadio.value : "";
        const position = root.querySelector("#u_position").value;
        const phone = root.querySelector("#u_phone").value.trim();
        const baseSalary = Number(root.querySelector("#u_baseSalary").value);
        const birthDate = root.querySelector("#u_birthDate").value;
        const hireDate = root.querySelector("#u_hireDate").value;

        // Validation
        if (!name) {
            alert("Vui lòng nhập tên nhân viên.");
            return;
        }
        if (!gender) {
            alert("Vui lòng chọn giới tính.");
            return;
        }
        if (!position) {
            alert("Vui lòng chọn chức vụ.");
            return;
        }
        const phoneError = validatePhone(phone, currentEditEmployeeCode);
        if (phoneError) {
            alert(phoneError);
            return;
        }
        if (!baseSalary || baseSalary <= 0) {
            alert("Lương cơ bản phải lớn hơn 0.");
            return;
        }
        if (!birthDate) {
            alert("Vui lòng nhập ngày sinh.");
            return;
        }
        if (!hireDate) {
            alert("Vui lòng nhập ngày vào làm.");
            return;
        }

        // Check if anything changed
        const newData = { name, gender, position, phone, baseSalary, birthDate, hireDate };
        const hasChanges =
            newData.name !== originalEditData.name ||
            newData.gender !== originalEditData.gender ||
            newData.position !== originalEditData.position ||
            newData.phone !== originalEditData.phone ||
            newData.baseSalary !== originalEditData.baseSalary ||
            newData.birthDate !== originalEditData.birthDate ||
            newData.hireDate !== originalEditData.hireDate;

        if (!hasChanges) {
            alert("Không có thay đổi nào để lưu.");
            return;
        }

        const dto = { 
            name, 
            gender, 
            position, 
            phone, 
            baseSalary,
            birthDate,
            hireDate
        };

        try {
            btnUpdate.disabled = true;
            btnUpdate.textContent = "Đang lưu...";
            const updated = await updateEmployee(currentEditEmployeeCode, dto);
            employees = employees.map((e) =>
                String(e.employeeCode) === String(currentEditEmployeeCode) ? updated : e
            );
            renderTable();
            alert("Cập nhật thành công!");
        } catch (e) {
            alert("Lỗi: " + e.message);
        } finally {
            btnUpdate.disabled = false;
            btnUpdate.textContent = "Lưu thay đổi";
        }
    });

    // Sự kiện tìm kiếm
    btnSearch.addEventListener("click", handleSearch);
    searchNameInput.addEventListener("keydown", (e) => {
        if (e.key === "Enter") {
            handleSearch();
        }
    });

    // Nút "Hiển thị tất cả" – xóa điều kiện tìm kiếm và load lại toàn bộ nhân viên
    btnResetSearch.addEventListener("click", async () => {
        searchNameInput.value = "";
        await loadEmployees();
    });

    // Load employees on page initialization
    loadEmployees();

    return root;
}
