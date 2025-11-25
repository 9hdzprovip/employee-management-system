// src/main.js
import "./style.css";
import { EmployeesPage } from "./pages/EmployeesPage.js";
import { AttendancePage } from "./pages/AttendancePage.js";
import { SalaryPage } from "./pages/SalaryPage.js";
import { StatsPage } from "./pages/StatsPage.js";

let currentPage = "employees";

function createNavigation() {
    const nav = document.createElement("nav");
    nav.className = "main-nav";
    nav.innerHTML = `
        <div class="nav-container">
            <h1 class="nav-title">Employee Management System</h1>
            <div class="nav-links">
                <button class="nav-link" data-page="employees">Nhân viên</button>
                <button class="nav-link" data-page="attendance">Chấm công</button>
                <button class="nav-link" data-page="salary">Lương</button>
                <button class="nav-link" data-page="stats">Thống kê</button>
            </div>
        </div>
    `;
    return nav;
}

function renderPage() {
    const app = document.querySelector("#app");
    app.innerHTML = "";
    
    const nav = createNavigation();
    app.appendChild(nav);
    
    let page;
    switch (currentPage) {
        case "employees":
            page = EmployeesPage();
            break;
        case "attendance":
            page = AttendancePage();
            break;
        case "salary":
            page = SalaryPage();
            break;
        case "stats":
            page = StatsPage();
            break;
        default:
            page = EmployeesPage();
    }
    
    app.appendChild(page);
    
    // Add navigation event listeners
    app.querySelectorAll(".nav-link").forEach(link => {
        link.addEventListener("click", (e) => {
            const pageName = e.target.getAttribute("data-page");
            if (pageName && pageName !== currentPage) {
                currentPage = pageName;
                window.location.hash = pageName;
                renderPage();
            }
        });
        
        // Highlight active page
        if (link.getAttribute("data-page") === currentPage) {
            link.classList.add("active");
        }
    });
}

function bootstrap() {
    // Handle initial route
    const hash = window.location.hash.slice(1) || "employees";
    if (["employees", "attendance", "salary", "stats"].includes(hash)) {
        currentPage = hash;
    }
    
    renderPage();
    
    // Handle browser back/forward
    window.addEventListener("hashchange", () => {
        const hash = window.location.hash.slice(1) || "employees";
        if (["employees", "attendance", "salary", "stats"].includes(hash)) {
            currentPage = hash;
            renderPage();
        }
    });
}

bootstrap();
