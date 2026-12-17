/* OnboardingScreen.kt 1:1 — 3-Step Crinkle Setup */
import { esc } from "./components.js";

export function renderOnboarding(state) {
  const step = state.onboardingStep || 1;
  return `
    <div class="brutal-card yellow">
      <div class="status-badge">STEP ${step} OF 3</div>
      <h2 class="serif" style="font-size:1.6rem;margin:6px 0">Welcome to Crinkle</h2>
      <p style="font-size:0.85rem;color:var(--muted)">Your 100% private, offline pocket wardrobe. Zero account or cloud uploads.</p>
    </div>

    ${step === 1 ? `
      <div class="brutal-card">
        <div class="section-header" style="margin-bottom:8px">1. Wardrobe Focus</div>
        <div class="chips-row">
          ${["Men", "Women", "Unisex"].map((g) => `<button class="tag-chip ${state.profile.styleGender === g ? "selected" : ""}" data-ob-gender="${g}">${g}</button>`).join("")}
        </div>
        <div class="section-header" style="margin:12px 0 8px">Style Aesthetics</div>
        <div class="chips-row">
          ${["Old Money", "Minimalist", "Streetwear", "Smart Casual"].map((a) => `<button class="tag-chip ${state.profile.aesthetics.includes(a) ? "selected lime" : ""}" data-ob-aes="${esc(a)}">${esc(a)}</button>`).join("")}
        </div>
        <button class="brutal-btn full" style="margin-top:14px" id="ob-next">Next: Undertone →</button>
      </div>
    ` : step === 2 ? `
      <div class="brutal-card">
        <div class="section-header" style="margin-bottom:8px">2. Complexion &amp; Undertone</div>
        <div class="chips-row">
          ${["Warm / Olive", "Cool / Neutral", "Deep Neutral"].map((u) => `<button class="tag-chip ${state.profile.undertone === u ? "selected" : ""}" data-ob-tone="${esc(u)}">${esc(u)}</button>`).join("")}
        </div>
        <button class="brutal-btn full" style="margin-top:14px" id="ob-next">Next: Ready →</button>
      </div>
    ` : `
      <div class="brutal-card lime">
        <h3 class="serif" style="font-size:1.35rem">Your Style DNA is Ready</h3>
        <p style="font-size:0.84rem;color:var(--muted);margin:6px 0 12px">
          Focus: <strong>${esc(state.profile.styleGender)}</strong> • Undertone: <strong>${esc(state.profile.undertone)}</strong>
        </p>
        <button class="brutal-btn full" id="ob-finish">Open My Wardrobe →</button>
      </div>
    `}
  `;
}
