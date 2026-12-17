/* ItemDetailScreen.kt 1:1 — Edit Name, Price, Category, Formality, Rotate 90°, Clean/Laundry, Delete */
import { CATEGORIES } from "../db/store.js";
import { esc } from "./components.js";

export function renderItemDetailScreen(state) {
  const it = state.items.find((x) => x.id === state.detailItemId);
  if (!it) return `<div class="brutal-card">Item not found.</div>`;
  return `
    <div class="brutal-card">
      <div class="rail-img-box" style="height:220px;border:1px solid var(--hairline)"><img src="${it.dataUrl}" alt="${esc(it.name)}"></div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:8px">
        <button class="brutal-btn compact white" id="det-rotate">↻ Rotate 90°</button>
        <button class="brutal-btn compact ${it.availabilityStatus === "CLEAN" ? "" : "yellow"}" id="det-status">${it.availabilityStatus}</button>
      </div>
    </div>

    <div class="brutal-card" style="display:flex;flex-direction:column;gap:10px">
      <label class="section-header">Garment Name</label>
      <input class="input" id="det-name" value="${esc(it.name)}">
      <label class="section-header">Price (for Cost-Per-Wear)</label>
      <input class="input" id="det-price" type="number" value="${Number(it.price) || 0}">
      <label class="section-header">Category</label>
      <div class="chips-row">
        ${CATEGORIES.map((c) => `<button class="tag-chip ${it.category === c ? "selected" : ""}" data-det-cat="${c}">${c}</button>`).join("")}
      </div>
      <label class="section-header">Formality</label>
      <div class="chips-row">
        ${["CASUAL", "COLLEGE_DAILY", "SMART_CASUAL", "FORMAL", "FESTIVE_ETHNIC"].map((f) => `<button class="tag-chip ${it.formality === f ? "selected lime" : ""}" data-det-form="${f}">${f.replace("_", " ")}</button>`).join("")}
      </div>
      <button class="brutal-btn full" id="det-save">Save Changes</button>
      <button class="brutal-btn coral full" id="det-delete">Delete Garment</button>
    </div>
  `;
}
