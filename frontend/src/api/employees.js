// src/api/employees.js

// Lấy toàn bộ nhân viên
export async function getEmployees() {
    const res = await fetch("/employees");
    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tải danh sách nhân viên");
        throw new Error(error);
    }
    const data = await res.json();
    // Map backend id to employeeCode internally
    return data.map(emp => ({
        ...emp,
        employeeCode: emp.id
    }));
}

// Lấy chi tiết 1 nhân viên theo id
export async function getEmployee(id) {
    const res = await fetch(`/employees/${id}`);
    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tải thông tin nhân viên");
        throw new Error(error);
    }
    const data = await res.json();
    return {
        ...data,
        employeeCode: data.id
    };
}

// Tìm kiếm nhân viên theo tên (sử dụng API /employees/search?name=)
export async function searchEmployees(name) {
    const query = encodeURIComponent(name ?? "");
    const res = await fetch(`/employees/search?name=${query}`);
    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tìm kiếm nhân viên");
        throw new Error(error);
    }
    const data = await res.json();
    return data.map(emp => ({
        ...emp,
        employeeCode: emp.id
    }));
}

// Tạo nhân viên mới
export async function createEmployee(dto) {
    const res = await fetch("/employees", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(dto),
    });

    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể tạo nhân viên");
        throw new Error(error);
    }
    const data = await res.json();
    // Map backend id to employeeCode internally
    return {
        ...data,
        employeeCode: data.id
    };
}

// Cập nhật nhân viên (uses employeeCode internally, but sends id to backend)
export async function updateEmployee(employeeCode, dto) {
    const res = await fetch(`/employees/${employeeCode}`, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(dto),
    });

    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể cập nhật nhân viên");
        throw new Error(error);
    }
    const data = await res.json();
    // Map backend id to employeeCode internally
    return {
        ...data,
        employeeCode: data.id
    };
}

// Xóa nhân viên (uses employeeCode internally)
export async function deleteEmployee(employeeCode) {
    const res = await fetch(`/employees/${employeeCode}`, {
        method: "DELETE",
    });

    if (!res.ok) {
        const error = await res.text().catch(() => "Không thể xóa nhân viên");
        throw new Error(error);
    }
}
