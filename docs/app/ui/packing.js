/* TripPackingScreen.kt 1:1 — Pro 2-14 Day Packing Capsule */
import { buildTripCapsule } from "../engines/packing.js";
import { esc, hasFullAccess } from "./components.js";

export function renderPackingScreen(state) {
  if (!hasFullAccess(state)) {
    return `
      <div class="brutal-card yellow">
        <h3 class="serif" style="font-size:1.35rem">Trip &amp; Packing Capsule ★</h3>
        <p style="font-size:0.86rem;color:var(--muted);margin:6px 0 12px">Generate a 2–14 day mix-and-match travel capsule straight from your clean closet.</p>
        <button class="brutal-btn full" id="btn-open-pro">Unlock Crinkle Pro</button>
      </div>`;
  }
  const cap = buildTripCapsule(state.items, state.tripDays, state.tripClimate);
  const all = [...cap.tops, ...cap.bottoms, ...cap.footwear, ...cap.outerwear];
  return `
    <div class="brutal-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
        <span>Trip Length: <strong>${state.tripDays} days</strong></span>
        <div style="display:flex;gap:8px">
          <button class="step-btn" id="trip-minus">−</button>
          <button class="step-btn plus" id="trip-plus">+</button>
        </div>
      </div>
      <div class="chips-row">
        ${["Moderate", "Warm", "Cool"].map((c) => `<button class="tag-chip ${state.tripClimate === c ? "selected" : ""}" data-trip-clim="${c}">${c}</button>`).join("")}
      </div>
    </div>
    <div class="brutal-card">
      <div class="section-header" style="margin-bottom:8px">Recommended Capsule (${all.length} pieces)</div>
      ${all.length ? all.map((i) => `<div style="padding:6px 0;border-bottom:1px solid var(--hairline);font-size:0.86rem">${esc(i.name)} <span style="color:var(--muted)">• ${i.category}</span></div>`).join("") : `<div style="color:var(--muted)">Add clean clothes to build a capsule.</div>`}
    </div>
  `;
}
