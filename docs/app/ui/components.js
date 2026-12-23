/* Shared Editorial UI Helpers + Single-Currency Auto-Detected CrinkleProSheet */
export const APPS_SCRIPT_URL =
  "https://script.google.com/macros/s/AKfycbzydw6LyW8-oEAqZhmrf1qCNcgXQ2xfxz9bXQ8MY6Buveg9r2uXUBVaKTY-4X3e3yvT/exec";

export const esc = (s) =>
  String(s || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");

export function isIndiaCountry() {
  const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || "";
  const lang = (navigator.language || "").toUpperCase();
  return tz === "Asia/Kolkata" || tz === "Asia/Calcutta" || lang.endsWith("-IN");
}

export const DEMO_PRO_CODE = "CRK-DEMO-VIP";

export function isPro(state) {
  const code = String(state.proCode || "").trim().toUpperCase();
  if (!code) return false;
  if (code === DEMO_PRO_CODE) return true;
  return localStorage.getItem("crinkle_pro_verified") === "1" && code.startsWith("CRK-") && code.length >= 10;
}

export async function verifyProCode(rawCode, uid) {
  const code = String(rawCode || "").trim().toUpperCase();
  if (!code) return { ok: false, error: "Please enter a Pro code." };
  if (code === DEMO_PRO_CODE) {
    localStorage.setItem("crinkle_pro_code", code);
    localStorage.setItem("crinkle_pro_verified", "1");
    return { ok: true, isPro: true, code, plan: "vip_demo" };
  }
  if (!code.startsWith("CRK-") || code.length < 10) {
    return { ok: false, error: "Invalid code format. Codes start with CRK-." };
  }
  try {
    const resp = await fetch(`${APPS_SCRIPT_URL}?action=verifyCode&code=${encodeURIComponent(code)}&uid=${encodeURIComponent(uid || "")}`);
    const data = await resp.json();
    if (data && data.isPro) {
      localStorage.setItem("crinkle_pro_code", code);
      localStorage.setItem("crinkle_pro_verified", "1");
      return { ok: true, isPro: true, code, plan: data.plan || "yearly" };
    }
    return { ok: false, error: (data && data.error) || "Code not found or expired." };
  } catch (_) {
    return { ok: false, error: "Could not verify right now. Check your internet connection." };
  }
}

export function showToast(msg, actionLabel, onAction) {
  let el = document.getElementById("crinkle-toast");
  if (!el) {
    el = document.createElement("div");
    el.id = "crinkle-toast";
    el.setAttribute("role", "status");
    el.setAttribute("aria-live", "polite");
    el.style.cssText =
      "position:fixed;bottom:calc(84px + env(safe-area-inset-bottom, 0px));left:50%;transform:translateX(-50%) translateY(8px);background:#181512;color:#FAF7F2;padding:10px 16px;border-radius:999px;font-size:0.82rem;font-weight:600;z-index:99;box-shadow:0 8px 24px rgba(0,0,0,0.22);max-width:92vw;display:inline-flex;align-items:center;gap:10px;opacity:0;pointer-events:none;transition:opacity 0.2s ease,transform 0.2s ease;";
    document.body.appendChild(el);
  }
  el.innerHTML = "";
  const span = document.createElement("span");
  span.textContent = msg;
  el.appendChild(span);
  if (actionLabel && typeof onAction === "function") {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.textContent = actionLabel;
    btn.style.cssText = "background:#EDE2CE;color:#181512;border:none;border-radius:999px;padding:3px 10px;font-size:0.74rem;font-weight:700;cursor:pointer;";
    btn.onclick = () => {
      onAction();
      el.style.opacity = "0";
      el.style.pointerEvents = "none";
    };
    el.appendChild(btn);
  }
  requestAnimationFrame(() => {
    el.style.opacity = "1";
    el.style.transform = "translateX(-50%) translateY(0)";
    el.style.pointerEvents = actionLabel ? "auto" : "none";
  });
  clearTimeout(el._t);
  el._t = setTimeout(() => {
    el.style.opacity = "0";
    el.style.transform = "translateX(-50%) translateY(8px)";
    el.style.pointerEvents = "none";
  }, actionLabel ? 4200 : 2600);
}

export async function shareLookCard(pieces, subtitle) {
  if (!pieces.length) return showToast("Nothing to share");
  const c = document.createElement("canvas");
  c.width = 900; c.height = 1125;
  const ctx = c.getContext("2d");
  ctx.fillStyle = "#FAF7F2"; ctx.fillRect(0, 0, 900, 1125);
  ctx.strokeStyle = "#DAD1C3"; ctx.lineWidth = 3; ctx.strokeRect(28, 28, 844, 1069);

  ctx.fillStyle = "#181512"; ctx.font = "700 44px Georgia, serif";
  ctx.fillText("CRINKLE LOOKBOOK", 56, 94);
  ctx.fillStyle = "#6B6257"; ctx.font = "600 22px sans-serif";
  ctx.fillText(subtitle || "Daily Editorial Mix", 56, 130);

  const boxes = [
    { x: 160, y: 185, w: 380, h: 360 },
    { x: 340, y: 460, w: 380, h: 360 },
    { x: 130, y: 710, w: 310, h: 270 }
  ];
  for (let i = 0; i < Math.min(3, pieces.length); i++) {
    const box = boxes[i];
    ctx.fillStyle = "#FFFFFF"; ctx.fillRect(box.x, box.y, box.w, box.h);
    ctx.strokeStyle = "#DAD1C3"; ctx.strokeRect(box.x, box.y, box.w, box.h);
    const im = await new Promise((res) => {
      const img = new Image(); img.onload = () => res(img); img.onerror = () => res(null); img.src = pieces[i].dataUrl;
    });
    if (im) {
      const r = Math.min((box.w - 24) / im.width, (box.h - 24) / im.height);
      ctx.drawImage(im, box.x + (box.w - im.width * r) / 2, box.y + (box.h - im.height * r) / 2, im.width * r, im.height * r);
    }
  }
  ctx.fillStyle = "#181512"; ctx.font = "600 22px sans-serif";
  ctx.fillText(pieces.map((p) => p.name).join("  •  "), 56, 1045);
  ctx.fillStyle = "#6B6257"; ctx.font = "500 18px sans-serif";
  ctx.fillText("Crinkle — 100% Private Pocket Wardrobe", 56, 1076);

  const blob = await new Promise((res) => c.toBlob(res, "image/png"));
  const file = new File([blob], "crinkle-lookbook.png", { type: "image/png" });
  if (navigator.share && navigator.canShare && navigator.canShare({ files: [file] })) {
    try { await navigator.share({ title: "My Crinkle Look", files: [file] }); return; } catch (_) {}
  }
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob); a.download = "crinkle-lookbook.png"; a.click();
  showToast("Lookbook PNG saved");
}

export const TRIAL_DURATION_MS = 3 * 24 * 60 * 60 * 1000;

export function getTrialInfo(state) {
  if (isPro(state)) return { status: "pro", active: true, remainingMs: 0, label: "Pro Active" };
  const start = Number(state.trialStartMs) || Date.now();
  const remainingMs = Math.max(0, TRIAL_DURATION_MS - (Date.now() - start));
  if (remainingMs <= 0) return { status: "expired", active: false, remainingMs: 0, label: "Trial ended" };
  const hrs = Math.floor(remainingMs / (60 * 60 * 1000));
  const d = Math.floor(hrs / 24);
  const h = hrs % 24;
  const label = d > 0 ? `${d}d ${h}h left` : `${Math.max(1, hrs)}h left`;
  return { status: "trial", active: true, remainingMs, label };
}

export function hasFullAccess(state) {
  return isPro(state) || getTrialInfo(state).active;
}

export function renderTrialBanner(state) {
  const info = getTrialInfo(state);
  if (info.status !== "trial") return "";
  return `
    <div class="brutal-card yellow" style="padding:10px 12px;display:flex;justify-content:space-between;align-items:center;gap:10px">
      <div style="font-size:0.8rem"><strong>3-Day Free Trial</strong> • ${esc(info.label)}</div>
      <button class="tag-chip selected lime" id="btn-trial-upgrade" type="button">Upgrade</button>
    </div>`;
}

export function renderHardPaywall(state) {
  const india = isIndiaCountry();
  const currency = india ? "INR" : "USD";
  const plans = india
    ? [{ k: "monthly", l: "Monthly", p: "₹49 / mo" }, { k: "yearly", l: "Yearly • Best Value (Save 49%)", p: "₹299 / yr" }, { k: "lifetime", l: "Lifetime • One-Time", p: "₹999 once" }]
    : [{ k: "monthly", l: "Monthly", p: "$2.99 / mo" }, { k: "yearly", l: "Yearly • Best Value (Save 58%)", p: "$14.99 / yr" }, { k: "lifetime", l: "Lifetime • One-Time", p: "$49.99 once" }];
  const picked = state.paywallPlan || "yearly";
  return `
    <div class="brutal-card yellow" style="text-align:center">
      <span class="status-badge">3-DAY TRIAL ENDED</span>
      <h2 class="serif" style="font-size:1.75rem;margin:8px 0 6px">Keep Your Crinkle Wardrobe</h2>
      <p style="font-size:0.86rem;color:var(--muted)">
        Your 3-day full-access trial has ended. Subscribe to unlock Mix &amp; Match Rails, Closet Racks, Calendar, Weekly Planner, Closet Gap, Trip Capsule, Insights &amp; Backup.
      </p>
    </div>
    <div class="brutal-card" style="display:flex;flex-direction:column;gap:10px">
      ${plans.map((pl) => `<div class="plan-row ${picked === pl.k ? "selected" : ""}" data-pw-plan="${pl.k}"><strong>${pl.l}</strong><strong>${pl.p}</strong></div>`).join("")}
      <a class="brutal-btn full" id="btn-pw-checkout" href="../pro.html?plan=${picked}&currency=${currency}&uid=${encodeURIComponent(state.uid)}">
        Subscribe to Crinkle Pro →
      </a>
      <div style="display:flex;gap:8px;margin-top:4px">
        <input class="input" id="pw-pro-code" placeholder="Have CRK-... activation code?" value="${esc(state.proCode)}">
        <button class="brutal-btn white" id="btn-pw-apply" type="button">Unlock</button>
      </div>
      ${state.paywallError ? `<div style="font-size:0.8rem;color:#991B1B;font-weight:600">${esc(state.paywallError)}</div>` : ""}
    </div>`;
}

export function renderProSheet(state) {
  const india = isIndiaCountry();
  const currency = india ? "INR" : "USD";
  const plans = india
    ? [{ k: "monthly", l: "Monthly", p: "₹49 / mo" }, { k: "yearly", l: "Yearly • Best Value (Save 49%)", p: "₹299 / yr" }, { k: "lifetime", l: "Lifetime • One-Time", p: "₹999 once" }]
    : [{ k: "monthly", l: "Monthly", p: "$2.99 / mo" }, { k: "yearly", l: "Yearly • Best Value (Save 58%)", p: "$14.99 / yr" }, { k: "lifetime", l: "Lifetime • One-Time", p: "$49.99 once" }];
  const picked = state.modal?.plan || "yearly";
  return `
    <div class="sheet-backdrop" id="sheet-bg">
      <div class="sheet-panel">
        <div style="display:flex;justify-content:space-between;align-items:center">
          <span class="status-badge yellow">CRINKLE PRO</span>
          <button class="tag-chip" id="close-modal">✕</button>
        </div>
        <h2 class="serif" style="font-size:1.5rem">Upgrade Your Daily Styling</h2>
        <div style="display:grid;gap:6px;font-size:0.81rem;color:var(--ink);margin:6px 0">
          <div>✦ <strong>Smart Closet Gap &amp; ROI</strong> — shows missing staples &amp; how many new outfits each unlocks</div>
          <div>✦ <strong>Day-by-Day Trip Capsule</strong> — climate-aware neutral packing schedule (2–14 days)</div>
          <div>✦ <strong>Weekly Planner &amp; Wear Insights</strong> — unworn alerts, cost-per-wear &amp; rotation balance</div>
          <div>✦ <strong>Lookbook PNG Studio &amp; Full Backup</strong> — export editorial flat-lays &amp; offline JSON backup</div>
        </div>
        ${plans.map((pl) => `<div class="plan-row ${picked === pl.k ? "selected" : ""}" data-pick-plan="${pl.k}"><strong>${pl.l}</strong><strong>${pl.p}</strong></div>`).join("")}
        <a class="brutal-btn full" id="btn-pro-checkout" href="../pro.html?plan=${picked}&currency=${currency}&uid=${encodeURIComponent(state.uid)}">
          Continue to Dodo Checkout →
        </a>
        <div style="display:flex;gap:8px">
          <input class="input" id="modal-pro-code" placeholder="Have CRK-... code?" value="${esc(state.proCode)}">
          <button class="brutal-btn white" id="btn-apply-pro" type="button">Unlock</button>
        </div>
        ${state.modal?.error ? `<div style="font-size:0.8rem;color:#991B1B;font-weight:600">${esc(state.modal.error)}</div>` : ""}
      </div>
    </div>`;
}
