// src/main.js
import "./style.css";
import { EmployeesPage } from "./pages/EmployeesPage.js";
import { AttendancePage } from "./pages/AttendancePage.js";
import { SalaryPage } from "./pages/SalaryPage.js";
import { StatsPage } from "./pages/StatsPage.js";

const BRAND_LOGO = `
    <svg viewBox="0 0 48 48" fill="none" aria-hidden="true">
        <defs>
            <linearGradient id="logoGradient" x1="8" y1="6" x2="40" y2="44" gradientUnits="userSpaceOnUse">
                <stop stop-color="#34d399" />
                <stop offset="0.5" stop-color="#3b82f6" />
                <stop offset="1" stop-color="#9333ea" />
            </linearGradient>
        </defs>
        <rect x="4" y="4" width="40" height="40" rx="12" fill="url(#logoGradient)" />
        <path d="M26.5 20a4.5 4.5 0 1 0-9 0 4.5 4.5 0 0 0 9 0Zm-13 15c0-3.6 4-6.5 8.5-6.5S30.5 31.4 30.5 35" stroke="#f8fafc" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>
        <path d="M32.5 20.5a3.5 3.5 0 1 0-7 0 3.5 3.5 0 0 0 7 0Z" stroke="#f8fafc" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" opacity="0.85"/>
        <path d="M34 34.5c0-3-2.8-5.5-6.2-5.5" stroke="#f8fafc" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" opacity="0.85"/>
    </svg>
`;

const MENU_ITEMS = [
    { page: "employees", label: "Nhân viên" },
    { page: "attendance", label: "Chấm công" },
    { page: "salary", label: "Lương" },
    { page: "stats", label: "Thống kê" },
];

const MENU_ICONS = {
    employees: `
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
            <circle cx="9" cy="7" r="4" />
            <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
            <path d="M16 3.13a4 4 0 0 1 0 7.75" />
        </svg>
    `,
    attendance: `
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <rect x="3" y="4" width="18" height="18" rx="2" />
            <path d="M16 2v4" />
            <path d="M8 2v4" />
            <path d="M3 10h18" />
            <path d="m9 16 2 2 4-4" />
        </svg>
    `,
    salary: `
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <rect x="2" y="7" width="20" height="14" rx="2" />
            <path d="M16 7V5a3 3 0 0 0-3-3H6a3 3 0 0 0-3 3v2" />
            <circle cx="12" cy="14" r="2" />
            <path d="M12 12v4" />
        </svg>
    `,
    stats: `
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M3 3v18h18" />
            <path d="m7 14 4-4 3 3 5-5" />
            <circle cx="7" cy="14" r="1" />
            <circle cx="11" cy="10" r="1" />
            <circle cx="14" cy="13" r="1" />
            <circle cx="19" cy="8" r="1" />
        </svg>
    `,
};

let currentPage = "employees";
let layoutInitialized = false;
let mainContentEl = null;

function createNavigation() {
    const nav = document.createElement("aside");
    nav.className = "sidebar";
    nav.innerHTML = `
        <div class="sidebar-brand">
            <div class="brand-icon" aria-hidden="true">${BRAND_LOGO}</div>
            <div>
                <p class="brand-subtitle">Employee</p>
                <p class="brand-subtitle">Management</p>
            </div>
        </div>
        <div class="nav-links">
            ${MENU_ITEMS.map(
                (item) => `
                    <button class="nav-link" data-page="${item.page}">
                        <span class="nav-icon">${MENU_ICONS[item.page]}</span>
                        <span class="nav-label">${item.label}</span>
                    </button>
                `
            ).join("")}
        </div>
    `;
    return nav;
}

function updateActiveLink(app) {
    app.querySelectorAll(".nav-link").forEach((link) => {
        if (link.getAttribute("data-page") === currentPage) {
            link.classList.add("active");
        } else {
            link.classList.remove("active");
        }
    });
}

function mountLayout() {
    const app = document.querySelector("#app");
    if (!layoutInitialized) {
        app.innerHTML = "";
        app.classList.add("app-layout");

        const nav = createNavigation();
        app.appendChild(nav);

        mainContentEl = document.createElement("div");
        mainContentEl.className = "main-content";
        app.appendChild(mainContentEl);

        app.querySelectorAll(".nav-link").forEach((link) => {
            link.addEventListener("click", (e) => {
                const pageName = e.currentTarget.getAttribute("data-page");
                if (pageName && pageName !== currentPage) {
                    currentPage = pageName;
                    window.location.hash = pageName;
                    renderPage();
                }
            });
        });

        layoutInitialized = true;
    }

    updateActiveLink(app);
    return mainContentEl;
}

function renderPage() {
    const contentRoot = mountLayout();
    if (!contentRoot) return;
    contentRoot.innerHTML = "";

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

    contentRoot.appendChild(page);
    updateActiveLink(document.querySelector("#app"));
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
