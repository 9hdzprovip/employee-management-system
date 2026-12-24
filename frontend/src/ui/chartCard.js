// src/ui/chartCard.js
import { BarController, BarElement, CategoryScale, Chart, LinearScale, Tooltip } from "chart.js";
import { element, html } from "../utils/html.js";
import { dataTable, emptyState } from "./components.js";
import { icon } from "./icons.js";

Chart.register(BarController, BarElement, CategoryScale, LinearScale, Tooltip);

const INK = "#191919";
const INK_SOFT = "#666666";
const GRID = "#e7e7e7";
const BAR = "#257de0";

// Ghi giá trị ở đầu mỗi thanh ngang
const endLabels = {
    id: "endLabels",
    afterDatasetsDraw(chart, _args, { format }) {
        if (!format) return;
        const { ctx } = chart;
        ctx.save();
        ctx.fillStyle = INK;
        ctx.font = `500 12px ${Chart.defaults.font.family}`;
        ctx.textBaseline = "middle";
        chart.getDatasetMeta(0).data.forEach((bar, i) => ctx.fillText(format(chart.data.datasets[0].data[i]), bar.x + 6, bar.y));
        ctx.restore();
    },
};

/**
 * Thẻ biểu đồ cột một chuỗi số liệu, có nút chuyển sang dạng bảng.
 * rows: [{ label, value }]; horizontal dùng để xếp hạng.
 */
export function barChartCard({ title, subtitle, labelName, valueName, rows, format, axisFormat = format, horizontal = false, empty }) {
    const hasData = rows.some((r) => r.value > 0);
    const card = element(html`
        <article class="card chart-card">
            <header class="card-header">
                <div><h2>${title}</h2><p>${subtitle}</p></div>
                ${hasData && html`<button type="button" class="icon-btn" aria-pressed="false" aria-label="Xem dạng bảng" title="Xem dạng bảng">${icon("table")}</button>`}
            </header>
            ${hasData
                ? html`
                    <div class="chart-box"><canvas role="img" aria-label="${title}: ${rows.map((r) => `${r.label} ${format(r.value)}`).join(", ")}"></canvas></div>
                    <div class="chart-table" hidden>${dataTable(
                        [{ label: labelName, cell: (r) => r.label }, { label: valueName, num: true, cell: (r) => format(r.value) }],
                        rows,
                    )}</div>`
                : emptyState("chart", "Chưa có dữ liệu", empty)}
        </article>
    `);
    if (!hasData) return card;

    const toggle = card.querySelector(".icon-btn");
    toggle.addEventListener("click", () => {
        const showTable = toggle.getAttribute("aria-pressed") !== "true";
        toggle.setAttribute("aria-pressed", showTable);
        card.querySelector(".chart-box").hidden = showTable;
        card.querySelector(".chart-table").hidden = !showTable;
    });

    const valueAxis = {
        beginAtZero: true,
        display: !horizontal,
        grid: { color: GRID },
        border: { display: false },
        ticks: { color: INK_SOFT, maxTicksLimit: 5, callback: (v) => axisFormat(v) },
    };
    const labelAxis = {
        grid: { display: false },
        border: { color: "#c2c2c2" },
        ticks: { color: horizontal ? INK : INK_SOFT },
    };
    // Đợi thẻ được gắn vào trang để Chart.js đo đúng kích thước
    requestAnimationFrame(() => {
        if (!card.isConnected) return;
        // Dọn biểu đồ của trang trước
        Object.values(Chart.instances).forEach((c) => c.canvas?.isConnected || c.destroy());
        Chart.defaults.font.family = getComputedStyle(document.body).fontFamily;
        new Chart(card.querySelector("canvas"), {
            type: "bar",
            data: {
                labels: rows.map((r) => r.label),
                datasets: [{ data: rows.map((r) => r.value), backgroundColor: BAR, hoverBackgroundColor: "#519ced", borderRadius: 4, maxBarThickness: horizontal ? 18 : 24 }],
            },
            options: {
                indexAxis: horizontal ? "y" : "x",
                maintainAspectRatio: false,
                animation: false,
                interaction: { mode: "index", axis: horizontal ? "y" : "x", intersect: false },
                layout: { padding: { right: horizontal ? 56 : 0 } },
                scales: horizontal ? { x: valueAxis, y: labelAxis } : { x: labelAxis, y: valueAxis },
                plugins: {
                    endLabels: { format: horizontal ? format : null },
                    tooltip: { displayColors: false, callbacks: { label: (c) => format(c.raw) } },
                },
            },
            plugins: [endLabels],
        });
    });
    return card;
}
