/* ClosetScreen.kt 1:1 — Color Balance, Multi-Select Batch, Add Sheet, Horizontal Closet Racks */
import { CATEGORIES } from "../db/store.js";
import { filterClosetItems } from "../engines/filter.js";
import { calculateColorBalance } from "../ml/color.js";
import { esc } from "./components.js";

export function renderClosetRacksHtml(state) {
  const filtered = filterClosetItems(state.items, state.closetSearch, state.closetFilter);
  const racks = CATEGORIES.map((cat) => {
    const list = filtered.filter((it) => it.category === cat);
    if (!list.length) return "";
    return `
      <div class="rack-section">
        <div class="rail-head"><span>${cat.replace("_", " ")} RACK</span><span>${list.length} item${list.length === 1 ? "" : "s"}</span></div>
        <div class="rack-row">
          ${list.map((it) => {
            const isSel = state.selectedIds.includes(it.id);
            return `
              <div class="rack-card ${isSel ? "selected" : ""}" data-closet-card="${it.id}">
                <div class="rack-thumb"><img src="${it.dataUrl}" alt="${esc(it.name)}"></div>
                <div style="display:flex;align-items:center;gap:6px;margin-bottom:4px">
                  <span style="width:10px;height:10px;border-radius:50%;background:${esc(it.primaryColorHex)};border:1px solid var(--black);flex-shrink:0"></span>
                  <span style="font-weight:700;font-size:0.8rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(it.name)}</span>
                </div>
                <div style="display:flex;justify-content:space-between;align-items:center;font-size:0.7rem;color:var(--muted)">
                  <span>${it.availabilityStatus}</span>
                  <span>${it.wearCount || 0}x</span>
                </div>
              </div>`;
          }).join("")}
        </div>
      </div>`;
  }).join("");
  return racks || '<div class="brutal-card" style="text-align:center;color:var(--muted)">No matching items. Tap + Add to scan clothes.</div>';
}

export function renderClosetScreen(state) {
  const balance = calculateColorBalance(state.items);
  const hasDemo = state.items.some((i) => i.isDemo || String(i.id).startsWith("demo_"));
  return `
    ${state.scanningProgress ? `
      <div class="brutal-card lime" style="font-weight:700;font-size:0.85rem">
        <div>${esc(state.scanningProgress)}</div>
        <div class="scan-bar-track"><div class="scan-bar-fill" style="width:${Math.min(100, Math.max(8, state.scanPct || 15))}%"></div></div>
      </div>` : ""}
    ${hasDemo ? `<div class="brutal-card yellow" style="font-size:0.8rem;display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap"><span><strong>Starter Demo Wardrobe:</strong> Sample pieces clear automatically when you upload your first real photo.</span><button class="tag-chip" id="btn-clear-demo" type="button">Clear Demo</button></div>` : ""}
    ${state.selectMode ? `
      <div class="brutal-card yellow" style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
        <strong>${state.selectedIds.length} selected</strong>
        <div style="display:flex;gap:6px">
          <button class="tag-chip selected lime" id="batch-clean">Mark Clean</button>
          <button class="tag-chip" id="batch-laundry">Laundry</button>
          <button class="tag-chip" id="batch-delete" style="background:var(--coral)">Delete</button>
        </div>
      </div>
    ` : ""}

    <div class="brutal-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
        <span class="section-header">Color Balance</span>
        <span style="font-size:0.75rem;color:var(--muted)">${balance.uniqueCount} colors • ${balance.matchScore}% undertone match</span>
      </div>
      <div style="display:flex;gap:6px;height:12px;border-radius:999px;overflow:hidden;border:1px solid var(--hairline)">
        ${balance.swatches.map((hex) => `<div style="flex:1;background:${esc(hex)}"></div>`).join("")}
      </div>
    </div>

    <input class="input" id="closet-search" type="search" placeholder="Search shirt, navy, sneakers..." value="${esc(state.closetSearch)}" aria-label="Search wardrobe items">
    <div class="chips-row">
      ${["ALL", "CLEAN", "LAUNDRY"].map((f) => `<button type="button" class="tag-chip ${state.closetFilter === f ? "selected" : ""}" aria-pressed="${state.closetFilter === f}" data-cfilter="${f}">${f}</button>`).join("")}
    </div>
    <div id="closet-racks-container" style="display:flex;flex-direction:column;gap:14px">${renderClosetRacksHtml(state)}</div>
  `;
}

export function renderAddSheet() {
  return `
    <div class="sheet-backdrop" id="sheet-bg">
      <div class="sheet-panel">
        <div style="display:flex;justify-content:space-between;align-items:center">
          <h3 class="serif" style="font-size:1.35rem">Add Clothes</h3>
          <button class="tag-chip" id="close-modal">✕</button>
        </div>
        <div class="brutal-card yellow" style="font-size:0.82rem">
          <strong>Photo Tip:</strong> Lay each item flat on a plain light background in daylight. Crinkle runs the on-device neural model to remove backgrounds, straighten orientation, and tag colors automatically.
        </div>
        <button class="brutal-btn full" id="btn-bulk-upload">+ Bulk Gallery Import (Up to 15)</button>
        <button class="brutal-btn white full" id="btn-cam-upload">📷 Take Photo with Camera</button>
      </div>
    </div>`;
}
