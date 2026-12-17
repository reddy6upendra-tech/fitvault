/* SettingsScreen.kt 1:1 — Dark Luxury Mode, Fixed-Order Anti-Repeat Cooldowns, JSON Backup/Restore */
import { CATEGORIES } from "../db/store.js";
import { isPro } from "./components.js";

export function renderSettingsScreen(state) {
  return `
    <div class="brutal-card switch-row">
      <div><strong>Dark Luxury Mode</strong><div style="font-size:0.78rem;color:var(--muted)">Obsidian &amp; Champagne Gold</div></div>
      <button class="switch-btn ${state.dark ? "on" : ""}" id="btn-toggle-dark" type="button"><span class="switch-knob"></span></button>
    </div>

    <div class="brutal-card">
      <div class="section-header" style="margin-bottom:4px">Anti-Repeat Cooldown Rules</div>
      <div style="font-size:0.8rem;color:var(--muted);margin-bottom:10px">Minimum days before suggesting an item again.</div>
      ${CATEGORIES.map((cat) => `
        <div style="display:flex;justify-content:space-between;align-items:center;padding:8px 10px;border:1px solid var(--hairline);border-radius:10px;margin-bottom:8px;background:var(--bg)">
          <strong style="font-size:0.84rem">${cat.replace("_", " ")}</strong>
          <div style="display:flex;align-items:center;gap:10px">
            <button class="step-btn" data-cd-dec="${cat}">−</button>
            <span style="min-width:28px;text-align:center;font-weight:700">${state.cooldowns[cat] ?? 2}d</span>
            <button class="step-btn plus" data-cd-inc="${cat}">+</button>
          </div>
        </div>
      `).join("")}
    </div>

    <div class="brutal-card" style="margin-bottom:18px">
      <strong>Private JSON Backup &amp; Restore ${isPro(state) ? "" : "★"}</strong>
      <div style="font-size:0.8rem;color:var(--muted);margin:4px 0 10px">Export your entire wardrobe, spreads &amp; rules locally.</div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
        <button class="brutal-btn compact white" id="btn-export-json">Export JSON</button>
        <button class="brutal-btn compact white" id="btn-import-json">Restore JSON</button>
      </div>
    </div>
  `;
}
