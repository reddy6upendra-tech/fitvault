/* ProfileScreen.kt 1:1 — Style DNA Editor */
import { esc } from "./components.js";

export function renderProfileScreen(state) {
  return `
    <div class="brutal-card">
      <div class="section-header" style="margin-bottom:8px">Wardrobe Focus</div>
      <div class="chips-row">
        ${["Men", "Women", "Unisex"].map((g) => `<button class="tag-chip ${state.profile.styleGender === g ? "selected" : ""}" data-dna-gender="${g}">${g}</button>`).join("")}
      </div>
      <div class="section-header" style="margin:12px 0 8px">Undertone</div>
      <div class="chips-row">
        ${["Warm / Olive", "Cool / Neutral", "Deep Neutral"].map((u) => `<button class="tag-chip ${state.profile.undertone === u ? "selected" : ""}" data-dna-tone="${esc(u)}">${esc(u)}</button>`).join("")}
      </div>
      <div class="section-header" style="margin:12px 0 8px">Target Aesthetics</div>
      <div class="chips-row">
        ${["Old Money", "Minimalist", "Streetwear", "Smart Casual"].map((a) => `<button class="tag-chip ${state.profile.aesthetics.includes(a) ? "selected lime" : ""}" data-dna-aes="${esc(a)}">${esc(a)}</button>`).join("")}
      </div>
    </div>
  `;
}
