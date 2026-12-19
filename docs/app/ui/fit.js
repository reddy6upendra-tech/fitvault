/* FitScreen.kt 1:1 — Occasion, Cooldown Switch, Smooth HorizontalPager Mix & Match Rails */
import { OCCASIONS } from "../db/store.js";
import { railPools } from "../engines/stylist.js";
import { esc } from "./components.js";

function renderInstallBanner(state) {
  const isStandalone = window.matchMedia("(display-mode: standalone)").matches || window.navigator.standalone === true;
  if (isStandalone) return "";
  const isIOS = /iPad|iPhone|iPod/.test(navigator.userAgent || "") && !window.MSStream;
  if (isIOS) {
    return `<div class="install-banner"><div><strong>Install on iPhone:</strong> Tap <strong>Share (□↑)</strong> → <strong>Add to Home Screen</strong> to keep your wardrobe saved offline.</div></div>`;
  }
  if (state.deferredPrompt) {
    return `<div class="install-banner"><div><strong>Install Crinkle App</strong> for instant offline launch.</div><button class="tag-chip selected lime" id="btn-install-pwa">Install</button></div>`;
  }
  return "";
}

export function renderFitScreen(state) {
  const pools = railPools(state.items, state.cooldowns, state.includeCooldown);
  const tops = pools.TOP, bottoms = pools.BOTTOM, shoes = pools.FOOTWEAR;
  const selTop = tops.length ? tops[state.railIdx.TOP % tops.length] : null;
  const hideBottom = selTop && selTop.category === "FULL_BODY";
  const hasCombo = Boolean(selTop || bottoms.length || shoes.length);

  const buildRail = (label, railKey, list) => {
    if (!list.length) {
      return `
        <div class="rail-wrap">
          <div class="rail-head"><span>${label}</span><span>0 ready</span></div>
          <div class="brutal-card soft" style="text-align:center;color:var(--muted);font-size:0.84rem">
            No eligible ${label.toLowerCase()} ready.
          </div>
        </div>`;
    }
    const idx = state.railIdx[railKey] % list.length;
    return `
      <div class="rail-wrap">
        <div class="rail-head"><span id="rail-label-${railKey}">${label} • ${idx + 1} / ${list.length}</span><span>&lt; SWIPE &gt;</span></div>
        <div class="rail-track" data-track="${railKey}" data-label="${label}" data-len="${list.length}">
          ${list.map((p, i) => `
            <div class="rail-item ${i === idx ? "" : "dim"}" data-rail-key="${railKey}" data-rail-i="${i}">
              <div class="rail-img-box"><img src="${p.dataUrl}" alt="${esc(p.name)}"></div>
              <div style="font-weight:700;font-size:0.88rem">${esc(p.name)}</div>
              <div style="font-size:0.74rem;color:var(--muted)">${esc(p.primaryColor)} • ${p.wearCount || 0}x worn</div>
            </div>
          `).join("")}
        </div>
      </div>`;
  };

  const hasDemo = state.items.some((i) => i.isDemo || String(i.id).startsWith("demo_"));
  return `
    ${renderInstallBanner(state)}
    ${hasDemo ? `<div class="brutal-card yellow" style="font-size:0.8rem;display:flex;justify-content:space-between;align-items:center;gap:8px"><span><strong>Demo Closet:</strong> Swipe rails to try Crinkle! Upload your own clothes to replace these automatically.</span><button class="tag-chip selected lime" data-nav="closet">Add Mine</button></div>` : ""}
    <div class="brutal-card">
      <div class="section-header" style="margin-bottom:8px">Occasion</div>
      <div class="chips-row">
        ${OCCASIONS.map((o) => `<button class="tag-chip ${state.occasion === o ? "selected" : ""}" data-occ="${esc(o)}">${esc(o)}</button>`).join("")}
      </div>
      <div class="switch-row" style="margin-top:10px">
        <span style="font-weight:600;font-size:0.86rem">Include cooldown items</span>
        <button class="switch-btn ${state.includeCooldown ? "on" : ""}" id="btn-cooldown-toggle" type="button" aria-label="Include cooldown items">
          <span class="switch-knob"></span>
        </button>
      </div>
    </div>

    <div class="section-header">Mix &amp; Match Rails</div>
    ${buildRail("TOPS RAIL", "TOP", tops)}
    ${hideBottom ? "" : buildRail("BOTTOMS RAIL", "BOTTOM", bottoms)}
    ${buildRail("FOOTWEAR RAIL", "FOOTWEAR", shoes)}

    <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
      <button class="brutal-btn compact yellow" id="btn-shuffle">↻ Shuffle All</button>
      <button class="brutal-btn compact" id="btn-wear-today" ${hasCombo ? "" : "disabled"}>✓ Wear Today</button>
    </div>
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
      <button class="brutal-btn compact white" id="btn-share-current" ${hasCombo ? "" : "disabled"}>Share Lookbook</button>
      <button class="brutal-btn compact coral" id="btn-tryon" ${hasCombo ? "" : "disabled"}>✦ Try On Me</button>
    </div>
  `;
}

export function bindRailScrollSync(state) {
  document.querySelectorAll("[data-track]").forEach((track) => {
    const key = track.dataset.track;
    const label = track.dataset.label;
    const len = Number(track.dataset.len) || 1;
    const cards = track.querySelectorAll(".rail-item");
    const getStep = () => (cards[0] ? cards[0].offsetWidth + 12 : track.clientWidth);
    const targetIdx = (state.railIdx[key] || 0) % len;
    if (cards[0]) track.scrollTo({ left: targetIdx * getStep(), behavior: "auto" });

    let rafId = null;
    track.addEventListener("scroll", () => {
      if (rafId) cancelAnimationFrame(rafId);
      rafId = requestAnimationFrame(() => {
        const step = getStep();
        if (step <= 0) return;
        const idx = Math.max(0, Math.min(len - 1, Math.round(track.scrollLeft / step)));
        if (state.railIdx[key] !== idx) {
          state.railIdx[key] = idx;
          const lbl = document.getElementById(`rail-label-${key}`);
          if (lbl) lbl.textContent = `${label} • ${idx + 1} / ${len}`;
          cards.forEach((c, ci) => c.classList.toggle("dim", ci !== idx));
        }
      });
    }, { passive: true });
  });

  document.querySelectorAll("[data-rail-key]").forEach((el) => {
    el.onclick = () => {
      const key = el.dataset.railKey;
      const idx = Number(el.dataset.railI);
      state.railIdx[key] = idx;
      const track = document.querySelector(`[data-track="${key}"]`);
      const card = track && track.querySelector(".rail-item");
      if (track && card) track.scrollTo({ left: idx * (card.offsetWidth + 12), behavior: "smooth" });
    };
  });
}
