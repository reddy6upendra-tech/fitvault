/* ShopScreen.kt / Closet Gap 1:1 */
import { computeClosetGaps } from "../engines/gap.js";
import { esc, hasFullAccess } from "./components.js";

export function renderShopScreen(state) {
  if (!hasFullAccess(state)) {
    return `
      <div class="brutal-card yellow">
        <h3 class="serif" style="font-size:1.35rem">Closet Gap &amp; Shopping ★</h3>
        <p style="font-size:0.86rem;color:var(--muted);margin:6px 0 12px">Spot missing capsule staples and get smart wardrobe additions tailored to your closet.</p>
        <button class="brutal-btn full" id="btn-open-pro">Unlock Crinkle Pro</button>
      </div>`;
  }
  const gaps = computeClosetGaps(state.items);
  return gaps.map((g) => `
    <div class="brutal-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
        <strong>${esc(g.label)}</strong>
        <span class="status-badge ${g.missing === 0 ? "lime" : "yellow"}">${g.have} / ${g.target}</span>
      </div>
      <div style="font-size:0.82rem;color:var(--muted)">
        ${g.missing > 0 ? `Add ${g.missing} more: ${g.suggestions.join(" • ")}` : "✓ Capsule target met!"}
      </div>
    </div>
  `).join("");
}
