// src/api/employees.js
import { readError } from "./http.js";

// Lấy toàn bộ nhân viên
export async function getEmployees() {
    const res = await fetch("/employees");
    if (!res.ok) {
        throw new Error(await readError(res, "Không thể tải danh sách nhân viên"));
    }
    const data = await res.json();
    // Map backend id to employeeCode internally
    return data.map(emp => ({
        ...emp,
        employeeCode: emp.id
    }));
}

// Tìm kiếm nhân viên theo tên (sử dụng API /employees/search?name=)
export async function searchEmployees(name) {
    const query = encodeURIComponent(name ?? "");
    const res = await fetch(`/employees/search?name=${query}`);
    if (!res.ok) {
        throw new Error(await readError(res, "Không thể tìm kiếm nhân viên"));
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
        throw new Error(await readError(res, "Không thể tạo nhân viên"));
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
        throw new Error(await readError(res, "Không thể cập nhật nhân viên"));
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
        throw new Error(await readError(res, "Không thể xóa nhân viên"));
    }
}
