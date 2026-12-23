/* StudioScreen.kt 1:1 — Pro Banner, Style DNA, Closet Gap/Shop, Trip Capsule, Settings, Guide, Feedback */
import { calculateColorBalance } from "../ml/color.js";
import { esc, getTrialInfo, isPro } from "./components.js";

export function renderStudioScreen(state) {
  const pro = isPro(state);
  const trial = getTrialInfo(state);
  const items = state.items || [];
  const totalValue = items.reduce((s, it) => s + (Number(it.price) || 0), 0);
  const unworn = items.filter((it) => !it.wearCount).length;
  const balance = calculateColorBalance(items);
  return `
    <div class="brutal-card ${pro ? "lime" : "yellow"}">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
        <strong class="serif" style="font-size:1.25rem">Crinkle Pro</strong>
        <span class="status-badge ${pro ? "lime" : ""}">${pro ? "PRO ACTIVE" : esc(trial.label.toUpperCase())}</span>
      </div>
      <div style="font-size:0.82rem;color:var(--muted);margin-bottom:10px">
        ${pro ? "All studio tools unlocked: Smart Gaps, Trip Capsule, Wear ROI, Weekly Planner &amp; Backup." : "Every feature is unlocked during your 3-day free trial. Subscribe anytime to keep full access."}
      </div>
      ${pro ? "" : `<button class="brutal-btn full" id="btn-open-pro">Upgrade to Crinkle Pro</button>`}
    </div>

    ${items.length ? `
    <div class="brutal-card" style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;text-align:center">
      <div><div class="serif" style="font-size:1.2rem;font-weight:700">${balance.matchScore}%</div><div style="font-size:0.7rem;color:var(--muted)">Color Balance</div></div>
      <div><div class="serif" style="font-size:1.2rem;font-weight:700">${unworn}</div><div style="font-size:0.7rem;color:var(--muted)">Unworn Pieces</div></div>
      <div><div class="serif" style="font-size:1.2rem;font-weight:700">${balance.neutralPercent}%</div><div style="font-size:0.7rem;color:var(--muted)">Neutrals</div></div>
    </div>` : ""}

    <button class="studio-row" data-nav="studio_profile">
      <div><strong>Style DNA Profile</strong><div style="font-size:0.78rem;color:var(--muted)">${esc(state.profile.styleGender)} • ${esc(state.profile.undertone)}</div></div>
      <span>→</span>
    </button>
    <button class="studio-row" data-nav="shop">
      <div><strong>Closet Gap &amp; Shopping ★</strong><div style="font-size:0.78rem;color:var(--muted)">Missing essentials &amp; capsule staples</div></div>
      <span>→</span>
    </button>
    <button class="studio-row" data-nav="studio_packing">
      <div><strong>Trip &amp; Packing Capsule ★</strong><div style="font-size:0.78rem;color:var(--muted)">2–14 day travel wardrobe planner</div></div>
      <span>→</span>
    </button>
    <button class="studio-row" data-nav="studio_settings">
      <div><strong>Settings &amp; Rules</strong><div style="font-size:0.78rem;color:var(--muted)">Dark Mode, Anti-Repeat Cooldowns &amp; Backup</div></div>
      <span>→</span>
    </button>
    <button class="studio-row" data-nav="studio_guide">
      <div><strong>App Guide</strong><div style="font-size:0.78rem;color:var(--muted)">How to get accurate ML &amp; outfit rails</div></div>
      <span>→</span>
    </button>

    <div class="brutal-card" style="margin-bottom:18px">
      <strong>Rate &amp; Feedback</strong>
      <div style="display:flex;gap:6px;margin:8px 0">
        ${[1, 2, 3, 4, 5].map((n) => `<button class="tag-chip ${state.rating >= n ? "selected" : ""}" data-star="${n}">${n} ★</button>`).join("")}
      </div>
      <textarea class="input" id="fb-msg" rows="2" placeholder="Message (optional)...">${esc(state.feedbackMsg)}</textarea>
      <button class="brutal-btn full" id="btn-send-fb" style="margin-top:8px">Submit Feedback</button>
    </div>
  `;
}
