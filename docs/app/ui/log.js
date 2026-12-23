/* CalendarLogScreen.kt 1:1 — Monthly Calendar Grid + Lookbook Magazine Spreads + Weekly Plan★ + Insights★ */
import { esc, hasFullAccess, isIndiaCountry } from "./components.js";

function renderMonthCalendar(state) {
  const now = new Date();
  const yr = state.calYear ?? now.getFullYear();
  const mo = state.calMonth ?? now.getMonth();
  const firstDay = new Date(yr, mo, 1).getDay(); // 0=Sun
  const daysInMonth = new Date(yr, mo + 1, 0).getDate();
  const monthLabel = new Date(yr, mo, 1).toLocaleDateString(undefined, { month: "long", year: "numeric" });
  const loggedDays = new Set(state.logs.map((l) => l.dayKey));

  let cells = "";
  for (let i = 0; i < firstDay; i++) cells += `<div></div>`;
  for (let d = 1; d <= daysInMonth; d++) {
    const key = `${yr}-${String(mo + 1).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
    const hasLog = loggedDays.has(key);
    const isSel = state.selectedCalDay === key;
    cells += `<button class="cal-cell ${hasLog ? "has-log" : ""} ${isSel ? "selected" : ""}" data-cal-day="${key}">${d}</button>`;
  }

  return `
    <div class="brutal-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
        <button class="tag-chip" id="cal-prev">←</button>
        <strong class="serif" style="font-size:1.15rem">${esc(monthLabel)}</strong>
        <button class="tag-chip" id="cal-next">→</button>
      </div>
      <div class="cal-grid">
        ${["S", "M", "T", "W", "T", "F", "S"].map((w) => `<div class="cal-head">${w}</div>`).join("")}
        ${cells}
      </div>
    </div>`;
}

export function renderLogScreen(state) {
  const subs = [
    { id: "DAILY", label: "Daily" },
    { id: "WEEKLY", label: "Weekly Plan ★" },
    { id: "INSIGHTS", label: "Insights ★" }
  ];

  let body = "";
  if (state.logSub === "DAILY") {
    const laundryCount = state.items.filter((i) => i.availabilityStatus === "LAUNDRY").length;
    const banner = laundryCount > 0 ? `<div class="brutal-card yellow" style="font-size:0.82rem"><strong>${laundryCount} piece${laundryCount === 1 ? "" : "s"} in Laundry</strong> — mark them clean in Closet when washed.</div>` : "";
    const shownLogs = state.selectedCalDay ? state.logs.filter((l) => l.dayKey === state.selectedCalDay) : state.logs;
    const positions = [
      "top:10px;left:14px;width:48%;height:125px;z-index:2;",
      "bottom:10px;right:14px;width:48%;height:125px;z-index:3;",
      "bottom:12px;left:18px;width:36%;height:96px;z-index:4;"
    ];
    const spreads = shownLogs.length ? shownLogs.map((lg) => `
      <div class="spread-card">
        <div style="display:flex;justify-content:space-between;align-items:center">
          <div>
            <div class="serif" style="font-size:1.15rem;font-weight:700">${esc(lg.date)}</div>
            <div style="font-size:0.75rem;color:var(--muted)">${esc(lg.occasion)}</div>
          </div>
          <div style="display:flex;gap:6px">
            <button class="tag-chip" data-share-log="${lg.id}">Share PNG</button>
            <button class="tag-chip" data-del-log="${lg.id}" aria-label="Delete wear log" title="Delete wear log">✕</button>
          </div>
        </div>
        <div class="spread-body">
          <div class="swatch-col">${(lg.items || []).map((p) => `<div class="swatch-dot" style="background:${esc(p.primaryColorHex || "#DDD")}"></div>`).join("")}</div>
          <div class="spread-canvas">
            ${(lg.items || []).slice(0, 3).map((p, i) => `<div class="spread-tile" style="${positions[i]}"><img src="${p.dataUrl}" alt="${esc(p.name)}"></div>`).join("")}
          </div>
        </div>
        <div style="font-size:0.78rem;color:var(--muted)">${(lg.items || []).map((p) => esc(p.name)).join(" • ")}</div>
      </div>`).join("") : `<div class="brutal-card" style="text-align:center;color:var(--muted)">No worn outfits logged${state.selectedCalDay ? " on this date" : " yet"}. Tap <strong>Wear Today</strong> in Fit.</div>`;

    body = `${banner}${renderMonthCalendar(state)}${state.selectedCalDay ? `<button class="tag-chip" id="cal-clear-day">Show All Dates</button>` : ""}${spreads}`;
  } else if (state.logSub === "WEEKLY") {
    if (!hasFullAccess(state)) {
      body = `
        <div class="brutal-card yellow">
          <h3 class="serif" style="font-size:1.3rem">Weekly Capsule Planner ★</h3>
          <p style="font-size:0.86rem;color:var(--muted);margin:6px 0 12px">Plan Mon–Sun outfits in advance with cooldown protection.</p>
          <button class="brutal-btn full" id="btn-open-pro">Unlock Crinkle Pro</button>
        </div>`;
    } else {
      body = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].map((d) => {
        const entry = state.planner[d];
        return `
          <div class="brutal-card" style="display:flex;justify-content:space-between;align-items:center;gap:10px">
            <div><strong>${d}</strong><div style="font-size:0.8rem;color:var(--muted)">${entry ? esc(entry.summary) : "Tap Assign to lock current Fit rail"}</div></div>
            <button class="tag-chip selected lime" data-plan-day="${d}">${entry ? "Update" : "Assign"}</button>
          </div>`;
      }).join("");
    }
  } else {
    if (!hasFullAccess(state)) {
      body = `
        <div class="brutal-card yellow">
          <h3 class="serif" style="font-size:1.3rem">Wear Analytics &amp; Cost-Per-Wear ★</h3>
          <p style="font-size:0.86rem;color:var(--muted);margin:6px 0 12px">See best cost-per-wear pieces, 60-day deadweight unworn items, and total closet value.</p>
          <button class="brutal-btn full" id="btn-open-pro">Unlock Crinkle Pro</button>
        </div>`;
    } else {
      const sym = isIndiaCountry() ? "₹" : "$";
      const totalVal = state.items.reduce((s, i) => s + (Number(i.price) || 0), 0);
      const cleanCnt = state.items.filter((i) => i.availabilityStatus === "CLEAN").length;
      const unworn = state.items.filter((i) => (i.wearCount || 0) === 0).length;
      const best = [...state.items].filter((i) => (i.wearCount || 0) > 0).sort((a, b) => (a.price / a.wearCount) - (b.price / b.wearCount))[0];
      body = `
        <div class="brutal-card">
          <h3 class="serif" style="font-size:1.25rem;margin-bottom:10px">Wardrobe Insights</h3>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
            <div class="brutal-card soft"><div class="section-header">Closet Value</div><div style="font-size:1.25rem;font-weight:700">${sym}${totalVal.toLocaleString()}</div></div>
            <div class="brutal-card soft"><div class="section-header">Clean Ratio</div><div style="font-size:1.25rem;font-weight:700">${cleanCnt} / ${state.items.length}</div></div>
            <div class="brutal-card soft"><div class="section-header">Unworn Items</div><div style="font-size:1.25rem;font-weight:700">${unworn}</div></div>
            <div class="brutal-card soft"><div class="section-header">Looks Logged</div><div style="font-size:1.25rem;font-weight:700">${state.logs.length}</div></div>
          </div>
          ${best ? `<div style="margin-top:10px;font-size:0.84rem"><strong>Best Cost-Per-Wear:</strong> ${esc(best.name)} (${sym}${Math.round(best.price / best.wearCount)}/wear)</div>` : ""}
        </div>`;
    }
  }

  return `
    <div class="chips-row">
      ${subs.map((s) => `<button class="tag-chip ${state.logSub === s.id ? "selected lilac" : ""}" data-logsub="${s.id}">${s.label}</button>`).join("")}
    </div>
    ${body}`;
}
