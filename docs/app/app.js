/* Crinkle PWA Router & State Controller (1:1 FitVaultNavGraph.kt) */
import { CATEGORIES, DEFAULT_COOLDOWNS, idbDelete, idbGet, idbGetAll, idbPut, seedIfEmpty } from "./db/store.js";
import { analyzeGarmentFile, ensureModel, getMlStatus } from "./ml/vision.js";
import { railPools } from "./engines/stylist.js";
import { APPS_SCRIPT_URL, esc, getTrialInfo, hasFullAccess, isPro, renderHardPaywall, renderProSheet, renderTrialBanner, shareLookCard, showToast, verifyProCode } from "./ui/components.js";
import { trackEvent, trackFeedback } from "./ui/analytics.js";
import { renderOnboarding } from "./ui/onboarding.js";
import { bindRailScrollSync, renderFitScreen } from "./ui/fit.js";
import { renderAddSheet, renderClosetRacksHtml, renderClosetScreen } from "./ui/closet.js";
import { renderItemDetailScreen } from "./ui/item-detail.js";
import { renderLogScreen } from "./ui/log.js";
import { renderStudioScreen } from "./ui/studio.js";
import { renderProfileScreen } from "./ui/profile.js";
import { renderSettingsScreen } from "./ui/settings.js";
import { renderPackingScreen } from "./ui/packing.js";
import { renderShopScreen } from "./ui/shop.js";
import { renderGuideScreen } from "./ui/guide.js";

const state = {
  route: "fit",
  onboardingStep: 1,
  detailItemId: null,
  occasion: "Everyday Casual",
  includeCooldown: false,
  closetFilter: "ALL",
  closetSearch: "",
  selectMode: false,
  selectedIds: [],
  logSub: "DAILY",
  calYear: new Date().getFullYear(),
  calMonth: new Date().getMonth(),
  selectedCalDay: null,
  items: [],
  logs: [],
  planner: {},
  cooldowns: { ...DEFAULT_COOLDOWNS },
  profile: { onboardingCompleted: true, styleGender: "Men", undertone: "Warm / Olive", aesthetics: ["Old Money", "Minimalist"] },
  railIdx: { TOP: 0, BOTTOM: 0, FOOTWEAR: 0 },
  railLocked: { TOP: false, BOTTOM: false, FOOTWEAR: false },
  dark: localStorage.getItem("crinkle_dark") === "1",
  uid: localStorage.getItem("crinkle_uid") || ("pwa_" + Math.random().toString(36).slice(2, 10)),
  proCode: localStorage.getItem("crinkle_pro_code") || "",
  trialStartMs: Number(localStorage.getItem("crinkle_trial_start_ms") || 0),
  paywallPlan: "yearly",
  paywallError: "",
  trialExpiredTracked: false,
  deferredPrompt: null,
  rating: 5,
  feedbackMsg: "",
  scanningProgress: null,
  scanPct: 0,
  modal: null,
  tripDays: 4,
  tripClimate: "Moderate"
};
localStorage.setItem("crinkle_uid", state.uid);
const urlUnlock = new URLSearchParams(window.location.search).get("unlock");
if (urlUnlock && urlUnlock.trim().toUpperCase().startsWith("CRK-")) {
  state.proCode = urlUnlock.trim().toUpperCase();
  localStorage.setItem("crinkle_pro_code", state.proCode);
  localStorage.setItem("crinkle_pro_verified", "1");
  window.history.replaceState({}, "", window.location.pathname);
}

const $ = (s) => document.querySelector(s);

function currentCombo() {
  const pools = railPools(state.items, state.cooldowns, state.includeCooldown, state.occasion);
  const top = pools.TOP.length ? pools.TOP[state.railIdx.TOP % pools.TOP.length] : null;
  const bot = (top && top.category === "FULL_BODY") ? null : (pools.BOTTOM.length ? pools.BOTTOM[state.railIdx.BOTTOM % pools.BOTTOM.length] : null);
  const foot = pools.FOOTWEAR.length ? pools.FOOTWEAR[state.railIdx.FOOTWEAR % pools.FOOTWEAR.length] : null;
  return [top, bot, foot].filter(Boolean);
}

async function handleUpload(fileList) {
  const files = Array.from(fileList || []).slice(0, 15);
  if (!files.length) return;
  state.modal = null;
  state.scanPct = 10;
  state.scanningProgress = `Preparing Crinkle ML (0/${files.length})...`;
  trackEvent("closet_upload_start", state.uid, { count: files.length });
  render();
  let added = 0;
  const imported = [];
  for (let i = 0; i < files.length; i++) {
    state.scanPct = Math.round(((i + 0.5) / files.length) * 100);
    state.scanningProgress = `Scanning ${i + 1} of ${files.length} with TFLite...`;
    render();
    try {
      const res = await analyzeGarmentFile(files[i]);
      const newItem = {
        id: "it_" + Date.now() + "_" + Math.random().toString(36).slice(2, 6),
        ...res, isDemo: false, availabilityStatus: "CLEAN", wearCount: 0, lastWornAt: 0, price: 1500, createdAt: Date.now()
      };
      imported.push(newItem);
      added++;
    } catch (e) { console.warn(e); }
  }
  let removedDemo = 0;
  if (added > 0) {
    // Automatically clear starter demo clothes once the user uploads their first real garment
    const demoItems = state.items.filter((it) => it.isDemo || String(it.id).startsWith("demo_"));
    for (const d of demoItems) {
      await idbDelete("items", d.id);
      removedDemo++;
    }
    if (removedDemo > 0) {
      state.railIdx = { TOP: 0, BOTTOM: 0, FOOTWEAR: 0 };
      state.railLocked = { TOP: false, BOTTOM: false, FOOTWEAR: false };
    }
    for (const ni of imported) {
      await idbPut("items", ni);
    }
  }
  state.scanningProgress = null;
  state.scanPct = 0;
  state.items = await idbGetAll("items");
  render();
  if (added > 0) {
    trackEvent("closet_upload_success", state.uid, { count: added, mlStatus: getMlStatus(), clearedDemo: removedDemo > 0 });
  }
  const suffix = removedDemo > 0 ? " • Demo clothes cleared!" : ` (${getMlStatus() === "ready" ? "LiteRT Neural" : "Lab Color"})`;
  showToast(`Imported ${added} item${added === 1 ? "" : "s"}${suffix}`);
}

function renderModal() {
  const root = $("#modal-root");
  if (!state.modal) { root.innerHTML = ""; return; }
  if (state.modal.type === "pro") root.innerHTML = renderProSheet(state);
  else if (state.modal.type === "add") root.innerHTML = renderAddSheet();
  else if (state.modal.type === "tryon") {
    root.innerHTML = `
      <div class="sheet-backdrop" id="sheet-bg"><div class="sheet-panel">
        <div style="display:flex;justify-content:space-between;align-items:center">
          <strong class="serif" style="font-size:1.3rem">Try On Me</strong>
          <button class="tag-chip" id="close-modal">✕</button>
        </div>
        <p style="font-size:0.84rem;color:var(--muted)">Download this outfit collage and upload it with your full-body photo to Gemini Web for a free virtual try-on.</p>
        <button class="brutal-btn full" id="tryon-dl">Download Collage &amp; Open Gemini</button>
      </div></div>`;
  }

  const bg = $("#sheet-bg"); if (bg) bg.onclick = (e) => { if (e.target === bg) { state.modal = null; renderModal(); } };
  const cm = $("#close-modal"); if (cm) cm.onclick = () => { state.modal = null; renderModal(); };
  document.querySelectorAll("[data-pick-plan]").forEach((el) => {
    el.onclick = () => {
      state.modal.plan = el.dataset.pickPlan;
      state.modal.error = "";
      trackEvent("pro_plan_click", state.uid, { plan: state.modal.plan });
      renderModal();
    };
  });
  const chk = $("#btn-pro-checkout");
  if (chk) chk.onclick = () => { trackEvent("pro_checkout_start", state.uid, { plan: state.modal?.plan || "yearly" }); };
  const ap = $("#btn-apply-pro");
  if (ap) ap.onclick = async () => {
    const raw = ($("#modal-pro-code").value || "").trim();
    ap.disabled = true; ap.textContent = "Checking...";
    const res = await verifyProCode(raw, state.uid);
    if (res.isPro) {
      state.proCode = res.code;
      state.modal = null;
      trackEvent("pro_code_unlock", state.uid, { code: res.code, plan: res.plan });
      render();
      showToast("Crinkle Pro unlocked! 🎉");
    } else {
      state.modal.error = res.error || "Invalid activation code.";
      renderModal();
    }
  };
  const bulk = $("#btn-bulk-upload"); if (bulk) bulk.onclick = () => $("#photo-picker").click();
  const cam = $("#btn-cam-upload"); if (cam) cam.onclick = () => $("#camera-picker").click();
  const tdl = $("#tryon-dl");
  if (tdl) tdl.onclick = async () => {
    await shareLookCard(currentCombo(), state.occasion);
    window.open("https://gemini.google.com/app", "_blank", "noopener");
    state.modal = null; renderModal();
  };
}

function render() {
  document.body.classList.toggle("dark", state.dark);
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) metaTheme.setAttribute("content", state.dark ? "#111010" : "#FAF7F2");
  const unlocked = hasFullAccess(state);
  if (!unlocked) {
    $("#topbar-title").textContent = "CRINKLE PRO";
    $("#topbar-sub").textContent = "3-Day Free Trial Ended";
    $("#topbar-action").innerHTML = `<a class="tag-chip" href="../index.html" style="text-decoration:none">Website</a>`;
    $(".bottom-nav").style.display = "none";
    $("#app-root").innerHTML = renderHardPaywall(state);
    if (!state.trialExpiredTracked) {
      state.trialExpiredTracked = true;
      trackEvent("trial_expired_paywall", state.uid);
    }
    bindPaywallEvents();
    renderModal();
    return;
  }

  const trialBanner = renderTrialBanner(state);
  const cleanCount = state.items.filter((i) => i.availabilityStatus === "CLEAN").length;
  const topBarMeta = {
    onboarding: ["CRINKLE SETUP", "100% On-Device Wardrobe", `<button class="tag-chip" id="ob-skip">Skip</button>`],
    fit: ["TODAY'S FIT", `${cleanCount} clean ready`, `<a class="tag-chip" href="../index.html" style="text-decoration:none">Website</a>`],
    closet: ["CLOSET RACKS", `${state.items.length} items • ${cleanCount} clean`, `<div style="display:flex;gap:6px"><button class="tag-chip ${state.selectMode ? "selected" : ""}" id="btn-select-mode">${state.selectMode ? "Done" : "Select"}</button><button class="tag-chip selected lime" id="btn-open-add">+ Add</button></div>`],
    closet_detail: ["GARMENT DETAIL", "Edit, Rotate & Care", `<button class="tag-chip" data-nav="closet">← Back</button>`],
    log: ["STYLE LOG", `${state.logs.length} editorial spread${state.logs.length === 1 ? "" : "s"}`, `<a class="tag-chip" href="../index.html" style="text-decoration:none">Website</a>`],
    studio: ["STYLE STUDIO", isPro(state) ? "Crinkle Pro Active" : "Profile, Rules & Pro", `<a class="tag-chip" href="../index.html" style="text-decoration:none">Website</a>`],
    studio_profile: ["STYLE DNA", "Complexion & Focus", `<button class="tag-chip" data-nav="studio">← Back</button>`],
    studio_settings: ["SETTINGS & RULES", "Cooldowns, Dark Mode & Backup", `<button class="tag-chip" data-nav="studio">← Back</button>`],
    studio_packing: ["TRIP CAPSULE", "2–14 Day Packing", `<button class="tag-chip" data-nav="studio">← Back</button>`],
    shop: ["CLOSET GAP & SHOP", "Missing Essentials", `<button class="tag-chip" data-nav="studio">← Back</button>`],
    studio_guide: ["APP GUIDE", "How Crinkle Works", `<button class="tag-chip" data-nav="studio">← Back</button>`]
  }[state.route];

  $("#topbar-title").textContent = topBarMeta[0];
  $("#topbar-sub").textContent = topBarMeta[1];
  $("#topbar-action").innerHTML = topBarMeta[2];

  const isTopTab = ["fit", "closet", "log", "studio"].includes(state.route);
  $(".bottom-nav").style.display = state.route === "onboarding" ? "none" : "grid";
  document.querySelectorAll(".nav-tab").forEach((b) => b.classList.toggle("active", isTopTab && b.dataset.tab === state.route));

  const root = $("#app-root");
  if (state.route === "onboarding") root.innerHTML = renderOnboarding(state);
  else if (state.route === "fit") root.innerHTML = trialBanner + renderFitScreen(state);
  else if (state.route === "closet") root.innerHTML = trialBanner + renderClosetScreen(state);
  else if (state.route === "closet_detail") root.innerHTML = renderItemDetailScreen(state);
  else if (state.route === "log") root.innerHTML = trialBanner + renderLogScreen(state);
  else if (state.route === "studio") root.innerHTML = trialBanner + renderStudioScreen(state);
  else if (state.route === "studio_profile") root.innerHTML = renderProfileScreen(state);
  else if (state.route === "studio_settings") root.innerHTML = renderSettingsScreen(state);
  else if (state.route === "studio_packing") root.innerHTML = renderPackingScreen(state);
  else if (state.route === "shop") root.innerHTML = renderShopScreen(state);
  else if (state.route === "studio_guide") root.innerHTML = renderGuideScreen();

  bindEvents();
  if (state.route === "fit") bindRailScrollSync(state, (itemId) => { state.detailItemId = itemId; state.route = "closet_detail"; render(); });
  renderModal();
}

function bindPaywallEvents() {
  document.querySelectorAll("[data-pw-plan]").forEach((el) => {
    el.onclick = () => {
      state.paywallPlan = el.dataset.pwPlan;
      state.paywallError = "";
      trackEvent("pro_plan_click", state.uid, { plan: state.paywallPlan, source: "hard_paywall" });
      render();
    };
  });
  const chk = $("#btn-pw-checkout");
  if (chk) chk.onclick = () => { trackEvent("pro_checkout_start", state.uid, { plan: state.paywallPlan, source: "hard_paywall" }); };
  const ap = $("#btn-pw-apply");
  if (ap) ap.onclick = async () => {
    const raw = ($("#pw-pro-code").value || "").trim();
    ap.disabled = true; ap.textContent = "Checking...";
    const res = await verifyProCode(raw, state.uid);
    if (res.isPro) {
      state.proCode = res.code;
      state.paywallError = "";
      trackEvent("pro_code_unlock", state.uid, { code: res.code, plan: res.plan, source: "hard_paywall" });
      render();
      showToast("Crinkle Pro unlocked! 🎉");
    } else {
      state.paywallError = res.error || "Invalid activation code.";
      render();
    }
  };
}

function bindEvents() {
  const tu = $("#btn-trial-upgrade"); if (tu) tu.onclick = () => { trackEvent("pro_sheet_open", state.uid, { route: "trial_banner" }); state.modal = { type: "pro" }; renderModal(); };
  document.querySelectorAll("[data-nav]").forEach((el) => {
    el.onclick = () => {
      state.route = el.dataset.nav;
      if (isPro(state) && ["studio_packing", "shop"].includes(state.route)) {
        trackEvent("pro_feature_use", state.uid, { feature: state.route });
      }
      render();
    };
  });
  const obSkip = $("#ob-skip"); if (obSkip) obSkip.onclick = async () => { state.profile.onboardingCompleted = true; await idbPut("meta", { key: "profile", value: state.profile }); trackEvent("onboarding_complete", state.uid, { skipped: true }); state.route = "fit"; render(); };
  const obNext = $("#ob-next"); if (obNext) obNext.onclick = () => { state.onboardingStep++; render(); };
  const obFin = $("#ob-finish"); if (obFin) obFin.onclick = async () => { state.profile.onboardingCompleted = true; await idbPut("meta", { key: "profile", value: state.profile }); trackEvent("onboarding_complete", state.uid, { skipped: false, gender: state.profile.styleGender }); state.route = "fit"; render(); };
  document.querySelectorAll("[data-ob-gender]").forEach((b) => { b.onclick = () => { state.profile.styleGender = b.dataset.obGender; render(); }; });
  document.querySelectorAll("[data-ob-tone]").forEach((b) => { b.onclick = () => { state.profile.undertone = b.dataset.obTone; render(); }; });
  document.querySelectorAll("[data-ob-aes]").forEach((b) => {
    b.onclick = () => {
      const a = b.dataset.obAes;
      state.profile.aesthetics = state.profile.aesthetics.includes(a) ? state.profile.aesthetics.filter((x) => x !== a) : [...state.profile.aesthetics, a];
      render();
    };
  });

  const inst = $("#btn-install-pwa");
  if (inst && state.deferredPrompt) inst.onclick = async () => { state.deferredPrompt.prompt(); await state.deferredPrompt.userChoice; state.deferredPrompt = null; render(); };
  document.querySelectorAll("[data-occ]").forEach((b) => {
    b.onclick = () => {
      state.occasion = b.dataset.occ;
      ["TOP", "BOTTOM", "FOOTWEAR"].forEach((k) => { if (!state.railLocked[k]) state.railIdx[k] = 0; });
      render();
      showToast(`Sorted for ${state.occasion}`);
    };
  });
  document.querySelectorAll("[data-lock-rail]").forEach((b) => {
    b.onclick = () => {
      const k = b.dataset.lockRail;
      state.railLocked[k] = !state.railLocked[k];
      render();
    };
  });
  const cdt = $("#btn-cooldown-toggle"); if (cdt) cdt.onclick = () => { state.includeCooldown = !state.includeCooldown; render(); };
  const shuf = $("#btn-shuffle");
  if (shuf) shuf.onclick = () => {
    const pools = railPools(state.items, state.cooldowns, state.includeCooldown, state.occasion);
    ["TOP", "BOTTOM", "FOOTWEAR"].forEach((k) => {
      if (!state.railLocked[k] && pools[k].length > 1) {
        const cur = state.railIdx[k] % pools[k].length;
        let next = cur;
        while (next === cur) next = Math.floor(Math.random() * pools[k].length);
        state.railIdx[k] = next;
      }
    });
    render();
    trackEvent("fit_shuffle", state.uid, { occasion: state.occasion });
  };
  const wt = $("#btn-wear-today");
  if (wt) wt.onclick = async () => {
    const pieces = currentCombo();
    if (!pieces.length) return showToast("Add clean clothes first");
    const now = Date.now(), d = new Date();
    const dayKey = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
    for (const p of pieces) { p.wearCount = (p.wearCount || 0) + 1; p.lastWornAt = now; await idbPut("items", p); }
    await idbPut("wear_logs", { id: "log_" + now, dayKey, date: d.toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" }), occasion: state.occasion, items: pieces.map((p) => ({ id: p.id, name: p.name, category: p.category, primaryColorHex: p.primaryColorHex, dataUrl: p.dataUrl })) });
    state.items = await idbGetAll("items");
    state.logs = (await idbGetAll("wear_logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
    trackEvent("fit_wear_today", state.uid, { occasion: state.occasion, pieces: pieces.length });
    state.route = "log"; state.logSub = "DAILY"; render(); showToast("Logged today's look!");
  };
  const sc = $("#btn-share-current"); if (sc) sc.onclick = () => { trackEvent("fit_share_look", state.uid, { occasion: state.occasion }); shareLookCard(currentCombo(), state.occasion); };
  const tryon = $("#btn-tryon"); if (tryon) tryon.onclick = () => { trackEvent("fit_tryon_open", state.uid); state.modal = { type: "tryon" }; renderModal(); };

  const bindClosetCardClicks = () => {
    document.querySelectorAll("[data-closet-card]").forEach((el) => {
      el.onclick = () => {
        const id = el.dataset.closetCard;
        if (state.selectMode) {
          state.selectedIds = state.selectedIds.includes(id) ? state.selectedIds.filter((x) => x !== id) : [...state.selectedIds, id];
          render();
        } else { state.detailItemId = id; state.route = "closet_detail"; render(); }
      };
    });
  };
  const addBtn = $("#btn-open-add"); if (addBtn) addBtn.onclick = () => { state.modal = { type: "add" }; renderModal(); };
  const selBtn = $("#btn-select-mode"); if (selBtn) selBtn.onclick = () => { state.selectMode = !state.selectMode; state.selectedIds = []; render(); };
  const clearDemo = $("#btn-clear-demo");
  if (clearDemo) clearDemo.onclick = async () => {
    const demos = state.items.filter((it) => it.isDemo || String(it.id).startsWith("demo_"));
    if (!demos.length) return;
    for (const d of demos) await idbDelete("items", d.id);
    state.items = await idbGetAll("items");
    render();
    showToast(`Cleared ${demos.length} demo items`, "Undo", async () => {
      for (const d of demos) await idbPut("items", d);
      state.items = await idbGetAll("items");
      render();
    });
  };
  const search = $("#closet-search");
  if (search) search.oninput = (e) => {
    state.closetSearch = e.target.value;
    const racksEl = $("#closet-racks-container");
    if (racksEl) {
      racksEl.innerHTML = renderClosetRacksHtml(state);
      bindClosetCardClicks();
    }
  };
  document.querySelectorAll("[data-cfilter]").forEach((b) => { b.onclick = () => { state.closetFilter = b.dataset.cfilter; render(); }; });
  bindClosetCardClicks();
  const bc = $("#batch-clean"); if (bc) bc.onclick = async () => { for (const id of state.selectedIds) { const it = state.items.find((x) => x.id === id); if (it) { it.availabilityStatus = "CLEAN"; await idbPut("items", it); } } state.selectMode = false; state.selectedIds = []; state.items = await idbGetAll("items"); render(); };
  const bl = $("#batch-laundry"); if (bl) bl.onclick = async () => { for (const id of state.selectedIds) { const it = state.items.find((x) => x.id === id); if (it) { it.availabilityStatus = "LAUNDRY"; await idbPut("items", it); } } state.selectMode = false; state.selectedIds = []; state.items = await idbGetAll("items"); render(); };
  const bd = $("#batch-delete");
  if (bd) bd.onclick = async () => {
    if (!state.selectedIds.length) return;
    if (state.selectedIds.length > 1 && !confirm(`Delete ${state.selectedIds.length} selected items?`)) return;
    const removed = state.items.filter((x) => state.selectedIds.includes(x.id));
    for (const id of state.selectedIds) await idbDelete("items", id);
    state.selectMode = false; state.selectedIds = []; state.items = await idbGetAll("items"); render();
    showToast(`Deleted ${removed.length} item${removed.length === 1 ? "" : "s"}`, "Undo", async () => {
      for (const it of removed) await idbPut("items", it);
      state.items = await idbGetAll("items"); render();
    });
  };

  // Detail screen
  const drot = $("#det-rotate");
  if (drot) drot.onclick = () => {
    const it = state.items.find((x) => x.id === state.detailItemId); if (!it) return;
    const im = new Image(); im.onload = async () => {
      const c = document.createElement("canvas"); c.width = im.height; c.height = im.width;
      const ctx = c.getContext("2d"); ctx.translate(c.width/2, c.height/2); ctx.rotate(Math.PI/2); ctx.drawImage(im, -im.width/2, -im.height/2);
      it.dataUrl = c.toDataURL("image/jpeg", 0.88); await idbPut("items", it); render();
    }; im.src = it.dataUrl;
  };
  const dst = $("#det-status"); if (dst) dst.onclick = async () => { const it = state.items.find((x) => x.id === state.detailItemId); if (it) { it.availabilityStatus = it.availabilityStatus === "CLEAN" ? "LAUNDRY" : "CLEAN"; await idbPut("items", it); render(); } };
  document.querySelectorAll("[data-det-cat]").forEach((b) => { b.onclick = async () => { const it = state.items.find((x) => x.id === state.detailItemId); if (it) { it.category = b.dataset.detCat; await idbPut("items", it); render(); } }; });
  document.querySelectorAll("[data-det-form]").forEach((b) => { b.onclick = async () => { const it = state.items.find((x) => x.id === state.detailItemId); if (it) { it.formality = b.dataset.detForm; await idbPut("items", it); render(); } }; });
  const dsv = $("#det-save"); if (dsv) dsv.onclick = async () => { const it = state.items.find((x) => x.id === state.detailItemId); if (it) { it.name = ($("#det-name").value || it.name).trim(); it.price = Number($("#det-price").value) || 0; await idbPut("items", it); showToast("Saved!"); state.route = "closet"; render(); } };
  const ddel = $("#det-delete");
  if (ddel) ddel.onclick = async () => {
    const it = state.items.find((x) => x.id === state.detailItemId);
    if (!it) return;
    await idbDelete("items", it.id);
    state.items = await idbGetAll("items");
    state.route = "closet"; render();
    showToast(`Deleted "${it.name}"`, "Undo", async () => {
      await idbPut("items", it);
      state.items = await idbGetAll("items"); render();
    });
  };

  // Log & Calendar
  document.querySelectorAll("[data-logsub]").forEach((b) => {
    b.onclick = () => {
      state.logSub = b.dataset.logsub;
      if (isPro(state) && ["WEEKLY", "INSIGHTS"].includes(state.logSub)) {
        trackEvent("pro_feature_use", state.uid, { feature: state.logSub.toLowerCase() });
      }
      render();
    };
  });
  const cp = $("#cal-prev"); if (cp) cp.onclick = () => { if (state.calMonth === 0) { state.calMonth = 11; state.calYear--; } else state.calMonth--; render(); };
  const cn = $("#cal-next"); if (cn) cn.onclick = () => { if (state.calMonth === 11) { state.calMonth = 0; state.calYear++; } else state.calMonth++; render(); };
  document.querySelectorAll("[data-cal-day]").forEach((b) => { b.onclick = () => { state.selectedCalDay = state.selectedCalDay === b.dataset.calDay ? null : b.dataset.calDay; trackEvent("log_calendar_filter", state.uid); render(); }; });
  const ccd = $("#cal-clear-day"); if (ccd) ccd.onclick = () => { state.selectedCalDay = null; render(); };
  document.querySelectorAll("[data-share-log]").forEach((b) => { b.onclick = () => { const lg = state.logs.find((x) => x.id === b.dataset.shareLog); if (lg) shareLookCard(lg.items, `${lg.date} • ${lg.occasion}`); }; });
  document.querySelectorAll("[data-del-log]").forEach((b) => {
    b.onclick = async () => {
      const lg = state.logs.find((x) => x.id === b.dataset.delLog);
      await idbDelete("wear_logs", b.dataset.delLog);
      state.logs = (await idbGetAll("wear_logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
      render();
      if (lg) showToast("Removed wear log", "Undo", async () => {
        await idbPut("wear_logs", lg);
        state.logs = (await idbGetAll("wear_logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
        render();
      });
    };
  });
  document.querySelectorAll("[data-plan-day]").forEach((b) => {
    b.onclick = async () => {
      const d = b.dataset.planDay, combo = currentCombo();
      if (!combo.length) return showToast("Add clothes first");
      const summary = combo.map((x) => x.name).join(" + ");
      await idbPut("weekly_plan", { day: d, summary }); state.planner[d] = { day: d, summary }; render(); showToast(`Planned ${d}`);
    };
  });

  // Studio, Pro, Settings, Packing, Feedback
  const openPro = $("#btn-open-pro"); if (openPro) openPro.onclick = () => { trackEvent("pro_sheet_open", state.uid, { route: state.route }); state.modal = { type: "pro" }; renderModal(); };
  document.querySelectorAll("[data-dna-gender]").forEach((b) => { b.onclick = async () => { state.profile.styleGender = b.dataset.dnaGender; await idbPut("meta", { key: "profile", value: state.profile }); render(); }; });
  document.querySelectorAll("[data-dna-tone]").forEach((b) => { b.onclick = async () => { state.profile.undertone = b.dataset.dnaTone; await idbPut("meta", { key: "profile", value: state.profile }); render(); }; });
  document.querySelectorAll("[data-dna-aes]").forEach((b) => { b.onclick = async () => { const a = b.dataset.dnaAes; state.profile.aesthetics = state.profile.aesthetics.includes(a) ? state.profile.aesthetics.filter((x) => x !== a) : [...state.profile.aesthetics, a]; await idbPut("meta", { key: "profile", value: state.profile }); render(); }; });
  const tmin = $("#trip-minus"); if (tmin) tmin.onclick = () => { state.tripDays = Math.max(2, state.tripDays - 1); render(); };
  const tpls = $("#trip-plus"); if (tpls) tpls.onclick = () => { state.tripDays = Math.min(14, state.tripDays + 1); render(); };
  document.querySelectorAll("[data-trip-clim]").forEach((b) => { b.onclick = () => { state.tripClimate = b.dataset.tripClim; render(); }; });
  document.querySelectorAll("[data-cd-dec]").forEach((b) => { b.onclick = async () => { const c = b.dataset.cdDec; state.cooldowns[c] = Math.max(0, (state.cooldowns[c] ?? 2) - 1); await idbPut("meta", { key: "cooldown_rules", value: state.cooldowns }); render(); }; });
  document.querySelectorAll("[data-cd-inc]").forEach((b) => { b.onclick = async () => { const c = b.dataset.cdInc; state.cooldowns[c] = Math.min(30, (state.cooldowns[c] ?? 2) + 1); await idbPut("meta", { key: "cooldown_rules", value: state.cooldowns }); render(); }; });
  const dbtn = $("#btn-toggle-dark"); if (dbtn) dbtn.onclick = () => { state.dark = !state.dark; localStorage.setItem("crinkle_dark", state.dark ? "1" : "0"); render(); };
  const exp = $("#btn-export-json"); if (exp) exp.onclick = () => { if (!hasFullAccess(state)) { trackEvent("pro_sheet_open", state.uid, { route: "json_export" }); state.modal = { type: "pro" }; renderModal(); return; } trackEvent("pro_feature_use", state.uid, { feature: "json_export" }); const a = document.createElement("a"); a.href = URL.createObjectURL(new Blob([JSON.stringify({ items: state.items, logs: state.logs, planner: state.planner, cooldowns: state.cooldowns }, null, 2)], { type: "application/json" })); a.download = `crinkle-backup-${new Date().toISOString().slice(0, 10)}.json`; a.click(); showToast("JSON Backup exported"); };
  const imp = $("#btn-import-json"); if (imp) imp.onclick = () => $("#json-restore-picker").click();
  document.querySelectorAll("[data-star]").forEach((b) => { b.onclick = () => { state.rating = Number(b.dataset.star); render(); }; });
  const fb = $("#fb-msg"); if (fb) fb.oninput = (e) => { state.feedbackMsg = e.target.value; };
  const sfb = $("#btn-send-fb"); if (sfb) sfb.onclick = async () => {
    try {
      await trackFeedback({ uid: state.uid, rating: state.rating, message: state.feedbackMsg });
      state.feedbackMsg = ""; render(); showToast("Feedback submitted — thank you!");
    } catch (_) { showToast("Offline — try again when online"); }
  };
}

async function init() {
  if ("serviceWorker" in navigator) navigator.serviceWorker.register("sw.js").catch(() => {});
  window.addEventListener("beforeinstallprompt", (e) => { e.preventDefault(); state.deferredPrompt = e; if (state.route === "fit") render(); });
  document.querySelectorAll(".nav-tab").forEach((b) => { b.onclick = () => { state.route = b.dataset.tab; state.selectMode = false; render(); }; });
  $("#photo-picker").onchange = (e) => { handleUpload(e.target.files); e.target.value = ""; };
  $("#camera-picker").onchange = (e) => { handleUpload(e.target.files); e.target.value = ""; };
  $("#json-restore-picker").onchange = async (e) => {
    const f = e.target.files[0]; if (!f) return;
    try {
      const parsed = JSON.parse(await f.text());
      for (const it of parsed.items || []) await idbPut("items", it);
      for (const lg of parsed.logs || []) await idbPut("wear_logs", lg);
      if (parsed.planner && typeof parsed.planner === "object") {
        for (const [day, val] of Object.entries(parsed.planner)) {
          await idbPut("weekly_plan", { day, summary: val.summary || String(val) });
        }
        (await idbGetAll("weekly_plan")).forEach((p) => { state.planner[p.day] = p; });
      }
      if (parsed.cooldowns && typeof parsed.cooldowns === "object") {
        state.cooldowns = { ...DEFAULT_COOLDOWNS, ...parsed.cooldowns };
        await idbPut("meta", { key: "cooldown_rules", value: state.cooldowns });
      }
      state.items = await idbGetAll("items");
      state.logs = (await idbGetAll("wear_logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
      render(); showToast("Backup restored!");
    } catch (_) { showToast("Invalid backup JSON"); }
    e.target.value = "";
  };

  await seedIfEmpty();
  state.items = await idbGetAll("items");
  state.logs = (await idbGetAll("wear_logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
  (await idbGetAll("weekly_plan")).forEach((p) => { state.planner[p.day] = p; });
  const cd = await idbGet("meta", "cooldown_rules"); if (cd?.value) state.cooldowns = cd.value;
  const prof = await idbGet("meta", "profile"); if (prof?.value) state.profile = prof.value;
  if (!state.profile.onboardingCompleted) state.route = "onboarding";

  const savedTrial = await idbGet("meta", "trial_start_ms");
  const lsTrial = Number(localStorage.getItem("crinkle_trial_start_ms") || 0);
  const idbTrial = Number(savedTrial?.value || 0);
  if (lsTrial > 0 && idbTrial > 0) state.trialStartMs = Math.min(lsTrial, idbTrial);
  else if (lsTrial > 0 || idbTrial > 0) state.trialStartMs = lsTrial || idbTrial;
  else state.trialStartMs = Date.now();
  localStorage.setItem("crinkle_trial_start_ms", String(state.trialStartMs));
  await idbPut("meta", { key: "trial_start_ms", value: state.trialStartMs });

  const isFirstOpen = !localStorage.getItem("crinkle_seen_pwa");
  localStorage.setItem("crinkle_seen_pwa", "1");
  trackEvent(isFirstOpen ? "app_install" : "daily_active", state.uid, { source: "pwa" });
  trackEvent("pwa_open", state.uid, { firstOpen: isFirstOpen, isPro: isPro(state) });

  ensureModel();
  render();
}

init();
