/* Crinkle 1:1 Web App (PWA) — Real TFLite ML + Exact Editorial Android UI & Pro Suite */
(() => {
  "use strict";

  const APPS_SCRIPT_URL =
    "https://script.google.com/macros/s/AKfycbzydw6LyW8-oEAqZhmrf1qCNcgXQ2xfxz9bXQ8MY6Buveg9r2uXUBVaKTY-4X3e3yvT/exec";
  const DB_NAME = "crinkle_pwa_v2";
  const DB_VERSION = 1;
  const CATEGORIES = ["TOP", "BOTTOM", "OUTERWEAR", "FOOTWEAR", "ETHNIC", "FULL_BODY", "ACCESSORY"];
  const OCCASIONS = [
    "College Daily",
    "Casual Outing",
    "Date / Evening",
    "Office / Smart",
    "Gym / Travel",
    "Festive / Ethnic"
  ];
  const DEFAULT_COOLDOWNS = {
    TOP: 3,
    BOTTOM: 2,
    OUTERWEAR: 2,
    FOOTWEAR: 1,
    FULL_BODY: 4,
    ETHNIC: 5,
    ACCESSORY: 1
  };

  const state = {
    tab: "fit",
    studioSub: "home", // home | dna | gap | trip | cooldowns | backup
    logSub: "lookbook",
    occasion: "College Daily",
    includeCooldown: false,
    closetFilter: "ALL",
    closetSearch: "",
    items: [],
    logs: [],
    planner: {},
    cooldowns: { ...DEFAULT_COOLDOWNS },
    profile: {
      styleGender: "Men",
      skinTone: "Medium Warm",
      undertone: "Warm / Olive",
      bodyType: "Balanced",
      aesthetics: ["Old Money", "Minimalist"]
    },
    railIdx: { TOP: 0, BOTTOM: 0, FOOTWEAR: 0 },
    dark: localStorage.getItem("crinkle_dark") === "1",
    uid: localStorage.getItem("crinkle_uid") || ("pwa_" + Math.random().toString(36).slice(2, 10)),
    proCode: localStorage.getItem("crinkle_pro_code") || "",
    deferredPrompt: null,
    rating: 5,
    feedbackMsg: "",
    scanningProgress: null,
    modal: null, // { type: 'pro' | 'detail' | 'tryon', data: ... }
    tripDays: 4,
    tripClimate: "Moderate",
    tripOccasion: "Casual & Smart"
  };
  localStorage.setItem("crinkle_uid", state.uid);

  const $ = (sel) => document.querySelector(sel);
  const esc = (s) =>
    String(s || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");

  function isIndiaCountry() {
    const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || "";
    const lang = (navigator.language || "").toUpperCase();
    return tz === "Asia/Kolkata" || tz === "Asia/Calcutta" || lang.endsWith("-IN");
  }

  function isPro() {
    return Boolean(state.proCode && state.proCode.trim().length >= 4);
  }

  function showToast(msg) {
    let el = document.getElementById("crinkle-toast");
    if (!el) {
      el = document.createElement("div");
      el.id = "crinkle-toast";
      el.style.cssText =
        "position:fixed;bottom:84px;left:50%;transform:translateX(-50%);background:#181512;color:#FAF7F2;padding:10px 16px;border-radius:999px;font-size:0.82rem;font-weight:600;z-index:99;box-shadow:0 8px 24px rgba(0,0,0,0.22);max-width:90vw;text-align:center;";
      document.body.appendChild(el);
    }
    el.textContent = msg;
    el.style.opacity = "1";
    clearTimeout(el._t);
    el._t = setTimeout(() => { el.style.opacity = "0"; }, 2600);
  }

  /* ---------- IndexedDB ---------- */
  function openDB() {
    return new Promise((resolve, reject) => {
      const req = indexedDB.open(DB_NAME, DB_VERSION);
      req.onupgradeneeded = () => {
        const db = req.result;
        if (!db.objectStoreNames.contains("items")) db.createObjectStore("items", { keyPath: "id" });
        if (!db.objectStoreNames.contains("logs")) db.createObjectStore("logs", { keyPath: "id" });
        if (!db.objectStoreNames.contains("planner")) db.createObjectStore("planner", { keyPath: "day" });
        if (!db.objectStoreNames.contains("meta")) db.createObjectStore("meta", { keyPath: "key" });
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error);
    });
  }

  async function idbGetAll(store) {
    const db = await openDB();
    return new Promise((res, rej) => {
      const req = db.transaction(store, "readonly").objectStore(store).getAll();
      req.onsuccess = () => res(req.result || []);
      req.onerror = () => rej(req.error);
    });
  }

  async function idbGet(store, key) {
    const db = await openDB();
    return new Promise((res, rej) => {
      const req = db.transaction(store, "readonly").objectStore(store).get(key);
      req.onsuccess = () => res(req.result);
      req.onerror = () => rej(req.error);
    });
  }

  async function idbPut(store, val) {
    const db = await openDB();
    return new Promise((res, rej) => {
      const tx = db.transaction(store, "readwrite");
      tx.objectStore(store).put(val);
      tx.oncomplete = () => res();
      tx.onerror = () => rej(tx.error);
    });
  }

  async function idbDelete(store, key) {
    const db = await openDB();
    return new Promise((res, rej) => {
      const tx = db.transaction(store, "readwrite");
      tx.objectStore(store).delete(key);
      tx.oncomplete = () => res();
      tx.onerror = () => rej(tx.error);
    });
  }

  /* ---------- Starter Wardrobe ---------- */
  function makeStarterPng(kind, fillHex, accentHex) {
    const c = document.createElement("canvas");
    c.width = 320;
    c.height = 360;
    const ctx = c.getContext("2d");
    ctx.fillStyle = "#FFFFFF";
    ctx.fillRect(0, 0, 320, 360);
    ctx.fillStyle = fillHex;
    ctx.strokeStyle = "#181512";
    ctx.lineWidth = 4;

    if (kind === "TOP") {
      ctx.beginPath();
      ctx.moveTo(95, 70); ctx.lineTo(130, 58); ctx.quadraticCurveTo(160, 82, 190, 58);
      ctx.lineTo(225, 70); ctx.lineTo(275, 130); ctx.lineTo(240, 165);
      ctx.lineTo(220, 145); ctx.lineTo(220, 300); ctx.lineTo(100, 300);
      ctx.lineTo(100, 145); ctx.lineTo(80, 165); ctx.lineTo(45, 130);
      ctx.closePath(); ctx.fill(); ctx.stroke();
      ctx.fillStyle = accentHex; ctx.fillRect(148, 86, 24, 10);
    } else if (kind === "BOTTOM") {
      ctx.beginPath();
      ctx.moveTo(96, 54); ctx.lineTo(224, 54); ctx.lineTo(238, 310);
      ctx.lineTo(176, 310); ctx.lineTo(160, 158); ctx.lineTo(144, 310); ctx.lineTo(82, 310);
      ctx.closePath(); ctx.fill(); ctx.stroke();
    } else {
      ctx.beginPath();
      ctx.roundRect(56, 175, 92, 90, 22);
      ctx.roundRect(172, 175, 92, 90, 22);
      ctx.fill(); ctx.stroke();
      ctx.fillStyle = accentHex;
      ctx.fillRect(64, 245, 76, 12); ctx.fillRect(180, 245, 76, 12);
    }
    return c.toDataURL("image/png");
  }

  async function seedIfEmpty() {
    const seeded = await idbGet("meta", "seeded");
    if (seeded) return;
    const now = Date.now();
    const starters = [
      { id: "demo_1", name: "Cream Casual Shirt", category: "TOP", subCategory: "Casual Shirt", primaryColor: "Cream", primaryColorHex: "#EDE2CA", formality: "SMART_CASUAL", fabricWeight: "ALL_SEASON", status: "CLEAN", wearCount: 2, lastWornAt: 0, price: 1800, createdAt: now, dataUrl: makeStarterPng("TOP", "#EDE2CA", "#B59D72") },
      { id: "demo_2", name: "Sage T-Shirt", category: "TOP", subCategory: "T-Shirt", primaryColor: "Sage", primaryColorHex: "#8C9C79", formality: "CASUAL", fabricWeight: "LIGHT_SUMMER", status: "CLEAN", wearCount: 3, lastWornAt: 0, price: 900, createdAt: now, dataUrl: makeStarterPng("TOP", "#8C9C79", "#556B2F") },
      { id: "demo_3", name: "Espresso Polo Shirt", category: "TOP", subCategory: "Polo Shirt", primaryColor: "Espresso", primaryColorHex: "#3E2723", formality: "SMART_CASUAL", fabricWeight: "LIGHT_SUMMER", status: "CLEAN", wearCount: 1, lastWornAt: 0, price: 2100, createdAt: now, dataUrl: makeStarterPng("TOP", "#3E2723", "#D2B996") },
      { id: "demo_4", name: "Charcoal Trousers", category: "BOTTOM", subCategory: "Trousers", primaryColor: "Charcoal", primaryColorHex: "#374151", formality: "SMART_CASUAL", fabricWeight: "ALL_SEASON", status: "CLEAN", wearCount: 4, lastWornAt: 0, price: 2600, createdAt: now, dataUrl: makeStarterPng("BOTTOM", "#374151", "#171717") },
      { id: "demo_5", name: "Denim Blue Denim Jeans", category: "BOTTOM", subCategory: "Denim Jeans", primaryColor: "Denim Blue", primaryColorHex: "#3B6091", formality: "COLLEGE_DAILY", fabricWeight: "ALL_SEASON", status: "CLEAN", wearCount: 5, lastWornAt: 0, price: 2400, createdAt: now, dataUrl: makeStarterPng("BOTTOM", "#3B6091", "#1D3256") },
      { id: "demo_6", name: "White Sneakers", category: "FOOTWEAR", subCategory: "Sneakers", primaryColor: "White", primaryColorHex: "#F4F4F5", formality: "CASUAL", fabricWeight: "ALL_SEASON", status: "CLEAN", wearCount: 6, lastWornAt: 0, price: 3200, createdAt: now, dataUrl: makeStarterPng("FOOTWEAR", "#F4F4F5", "#C2C7D0") },
      { id: "demo_7", name: "Beige Casual Shoes", category: "FOOTWEAR", subCategory: "Casual Shoes", primaryColor: "Beige", primaryColorHex: "#D2B996", formality: "SMART_CASUAL", fabricWeight: "ALL_SEASON", status: "CLEAN", wearCount: 2, lastWornAt: 0, price: 3500, createdAt: now, dataUrl: makeStarterPng("FOOTWEAR", "#D2B996", "#6F4934") }
    ];
    for (const item of starters) await idbPut("items", item);
    await idbPut("meta", { key: "seeded", value: true });
  }

  /* ---------- ML Upload Handler ---------- */
  async function handlePhotoUpload(fileList) {
    const files = Array.from(fileList || []).slice(0, 15);
    if (!files.length) return;
    state.scanningProgress = `Loading TFLite model (0/${files.length})...`;
    render();
    let added = 0;
    for (let i = 0; i < files.length; i++) {
      state.scanningProgress = `Analyzing item ${i + 1} of ${files.length} with Crinkle ML...`;
      render();
      try {
        const res = await window.CrinkleML.analyzeGarmentFile(files[i]);
        const item = {
          id: "it_" + Date.now() + "_" + Math.random().toString(36).slice(2, 6),
          name: res.name,
          category: res.category,
          subCategory: res.subCategory,
          primaryColor: res.primaryColor,
          primaryColorHex: res.primaryColorHex,
          pattern: res.pattern,
          fabricWeight: res.fabricWeight,
          formality: res.formality,
          status: "CLEAN",
          wearCount: 0,
          lastWornAt: 0,
          price: 1500,
          createdAt: Date.now(),
          dataUrl: res.dataUrl
        };
        await idbPut("items", item);
        added++;
      } catch (e) {
        console.warn("Failed garment import:", e);
      }
    }
    state.scanningProgress = null;
    state.items = await idbGetAll("items");
    render();
    const mlTag = window.CrinkleML.getStatus() === "ready" ? " (TFLite Neural ML)" : " (Lab Color + Geometry)";
    showToast(`Imported ${added} garment${added === 1 ? "" : "s"}${mlTag}`);
  }

  /* ---------- Cooldown & Rail Filtering ---------- */
  function isItemEligible(item) {
    if (item.status !== "CLEAN") return false;
    if (state.includeCooldown) return true;
    const days = state.cooldowns[item.category] ?? 2;
    if (!item.lastWornAt || days <= 0) return true;
    const elapsedDays = (Date.now() - item.lastWornAt) / (1000 * 60 * 60 * 24);
    return elapsedDays >= days;
  }

  function railItemsFor(railType) {
    return state.items.filter((it) => {
      if (!isItemEligible(it)) return false;
      if (railType === "TOP") return ["TOP", "ETHNIC", "FULL_BODY", "OUTERWEAR"].includes(it.category);
      return it.category === railType;
    });
  }

  function currentCombo() {
    const tops = railItemsFor("TOP");
    const bots = railItemsFor("BOTTOM");
    const shoes = railItemsFor("FOOTWEAR");
    const top = tops.length ? tops[state.railIdx.TOP % tops.length] : null;
    const bot = (top && top.category === "FULL_BODY") ? null : (bots.length ? bots[state.railIdx.BOTTOM % bots.length] : null);
    const foot = shoes.length ? shoes[state.railIdx.FOOTWEAR % shoes.length] : null;
    return [top, bot, foot].filter(Boolean);
  }

  async function wearToday() {
    const pieces = currentCombo();
    if (!pieces.length) return showToast("Add clean clothes in Closet first");
    const now = Date.now();
    for (const p of pieces) {
      p.wearCount = (p.wearCount || 0) + 1;
      p.lastWornAt = now;
      await idbPut("items", p);
    }
    const logEntry = {
      id: "log_" + now,
      date: new Date().toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" }),
      occasion: state.occasion,
      items: pieces.map((p) => ({
        id: p.id,
        name: p.name,
        category: p.category,
        primaryColorHex: p.primaryColorHex,
        dataUrl: p.dataUrl
      }))
    };
    await idbPut("logs", logEntry);
    state.items = await idbGetAll("items");
    state.logs = (await idbGetAll("logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
    state.tab = "log";
    state.logSub = "lookbook";
    render();
    showToast("Logged today's look!");
  }

  async function shareLookCard(pieces, subtitle) {
    if (!pieces.length) return showToast("Nothing to share");
    const c = document.createElement("canvas");
    c.width = 900; c.height = 1125;
    const ctx = c.getContext("2d");
    ctx.fillStyle = "#FAF7F2"; ctx.fillRect(0, 0, 900, 1125);
    ctx.strokeStyle = "#DAD1C3"; ctx.lineWidth = 3; ctx.strokeRect(28, 28, 844, 1069);

    ctx.fillStyle = "#181512"; ctx.font = "700 44px Georgia, serif";
    ctx.fillText("CRINKLE LOOKBOOK", 56, 94);
    ctx.fillStyle = "#6B6257"; ctx.font = "600 22px sans-serif";
    ctx.fillText(subtitle || state.occasion, 56, 130);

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
        const img = new Image();
        img.onload = () => res(img);
        img.onerror = () => res(null);
        img.src = pieces[i].dataUrl;
      });
      if (im) {
        const ratio = Math.min((box.w - 24) / im.width, (box.h - 24) / im.height);
        ctx.drawImage(im, box.x + (box.w - im.width * ratio) / 2, box.y + (box.h - im.height * ratio) / 2, im.width * ratio, im.height * ratio);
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
    a.href = URL.createObjectURL(blob);
    a.download = "crinkle-lookbook.png";
    a.click();
    showToast("Lookbook PNG saved");
  }

  /* ---------- Render Tabs (1:1 Android) ---------- */
  function renderInstallBanner() {
    const isStandalone = window.matchMedia("(display-mode: standalone)").matches || window.navigator.standalone === true;
    if (isStandalone) return "";
    const isIOS = /iPad|iPhone|iPod/.test(navigator.userAgent || "") && !window.MSStream;
    if (isIOS) {
      return `<div class="install-banner"><div><strong>Install on iPhone:</strong> Tap <strong>Share (□↑)</strong> → <strong>Add to Home Screen</strong> to keep your wardrobe saved offline.</div></div>`;
    }
    if (state.deferredPrompt) {
      return `<div class="install-banner"><div><strong>Install Crinkle App</strong> for instant home-screen launch.</div><button class="pill sage" id="btn-install-pwa">Install</button></div>`;
    }
    return "";
  }

  function renderFitTab() {
    const tops = railItemsFor("TOP");
    const bottoms = railItemsFor("BOTTOM");
    const shoes = railItemsFor("FOOTWEAR");
    const selectedTop = tops.length ? tops[state.railIdx.TOP % tops.length] : null;
    const hideBottom = selectedTop && selectedTop.category === "FULL_BODY";
    const combo = currentCombo();

    const buildRail = (label, railKey, list) => {
      if (!list.length) {
        return `<div class="rail-wrap"><div class="rail-head"><span>${label}</span><span>0 ready</span></div><div class="card" style="text-align:center;color:var(--muted);font-size:0.84rem">No eligible ${label.toLowerCase()} ready.</div></div>`;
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

    return `
      ${renderInstallBanner()}
      <div class="card">
        <div class="section-head" style="margin-bottom:8px">Occasion</div>
        <div class="chips-row">
          ${OCCASIONS.map((o) => `<button class="pill ${state.occasion === o ? "active" : ""}" data-occ="${esc(o)}">${esc(o)}</button>`).join("")}
        </div>
        <div class="switch-row" style="margin-top:10px">
          <span style="font-weight:600;font-size:0.86rem">Include cooldown items</span>
          <button class="switch-btn ${state.includeCooldown ? "on" : ""}" id="btn-cooldown-toggle" type="button" aria-label="Include cooldown items">
            <span class="switch-knob"></span>
          </button>
        </div>
      </div>

      <div class="section-head">Mix &amp; Match Rails</div>
      ${buildRail("TOPS RAIL", "TOP", tops)}
      ${hideBottom ? "" : buildRail("BOTTOMS RAIL", "BOTTOM", bottoms)}
      ${buildRail("FOOTWEAR RAIL", "FOOTWEAR", shoes)}

      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
        <button class="btn champagne" id="btn-shuffle">↻ Shuffle All</button>
        <button class="btn" id="btn-wear-today" ${combo.length ? "" : "disabled"}>✓ Wear Today</button>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
        <button class="btn white" id="btn-share-current">Share Lookbook</button>
        <button class="btn coral" id="btn-tryon">✦ Try On Me</button>
      </div>
    `;
  }

  function renderClosetTab() {
    const q = state.closetSearch.trim().toLowerCase();
    const filtered = state.items.filter((it) => {
      if (state.closetFilter !== "ALL" && it.status !== state.closetFilter) return false;
      if (q && !`${it.name} ${it.primaryColor} ${it.category} ${it.subCategory}`.toLowerCase().includes(q)) return false;
      return true;
    });

    const racks = CATEGORIES.map((cat) => {
      const list = filtered.filter((it) => it.category === cat);
      if (!list.length) return "";
      return `
        <div class="rack-section">
          <div class="rail-head"><span>${cat.replace("_", " ")} RACK</span><span>${list.length} items</span></div>
          <div class="rack-row">
            ${list.map((it) => `
              <div class="rack-card" data-open-item="${it.id}">
                <div class="rack-thumb"><img src="${it.dataUrl}" alt="${esc(it.name)}"></div>
                <div style="display:flex;align-items:center;gap:6px;margin-bottom:4px">
                  <span style="width:10px;height:10px;border-radius:50%;background:${esc(it.primaryColorHex)};border:1px solid var(--ink);flex-shrink:0"></span>
                  <span style="font-weight:700;font-size:0.8rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(it.name)}</span>
                </div>
                <div style="display:flex;justify-content:space-between;align-items:center;font-size:0.7rem;color:var(--muted)">
                  <span>${it.status}</span>
                  <span>${it.wearCount || 0}x</span>
                </div>
              </div>
            `).join("")}
          </div>
        </div>`;
    }).join("");

    return `
      ${state.scanningProgress ? `<div class="card" style="background:var(--sage);font-weight:700;font-size:0.85rem">⚙ ${esc(state.scanningProgress)}</div>` : ""}
      <div class="card" style="background:var(--champagne)">
        <div style="font-size:0.82rem;margin-bottom:10px">
          <strong>Photo Tip:</strong> Lay clothes flat on a plain light background in good daylight. Crinkle runs the same on-device neural model as Android to auto-rotate, detect colors &amp; sort racks.
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
          <button class="btn" id="btn-bulk-upload">+ Bulk Gallery</button>
          <button class="btn white" id="btn-cam-upload">📷 Camera</button>
        </div>
      </div>
      <input class="input" id="closet-search" placeholder="Search shirt, navy, sneakers..." value="${esc(state.closetSearch)}">
      <div class="chips-row">
        ${["ALL", "CLEAN", "LAUNDRY"].map((f) => `<button class="pill ${state.closetFilter === f ? "active" : ""}" data-cfilter="${f}">${f}</button>`).join("")}
      </div>
      ${racks || '<div class="card" style="text-align:center;color:var(--muted)">No items match. Tap + Bulk Gallery to scan clothes.</div>'}
    `;
  }

  function renderLogTab() {
    const subs = [
      { id: "lookbook", label: "Lookbook" },
      { id: "planner", label: "Weekly Plan ★" },
      { id: "insights", label: "Insights ★" }
    ];
    let body = "";
    if (state.logSub === "lookbook") {
      if (!state.logs.length) {
        body = `<div class="card" style="text-align:center;color:var(--muted)">No worn outfits logged yet. Tap <strong>Wear Today</strong> in Fit to create your first magazine spread.</div>`;
      } else {
        const positions = [
          "top:10px;left:14px;width:48%;height:125px;z-index:2;",
          "bottom:10px;right:14px;width:48%;height:125px;z-index:3;",
          "bottom:12px;left:18px;width:36%;height:96px;z-index:4;"
        ];
        body = state.logs.map((lg) => `
          <div class="spread-card">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <div>
                <div class="serif" style="font-size:1.15rem;font-weight:700">${esc(lg.date)}</div>
                <div style="font-size:0.75rem;color:var(--muted)">${esc(lg.occasion)}</div>
              </div>
              <button class="pill" data-share-log="${lg.id}">Share PNG</button>
            </div>
            <div class="spread-body">
              <div class="swatch-col">${(lg.items || []).map((p) => `<div class="swatch-dot" style="background:${esc(p.primaryColorHex || "#DDD")}"></div>`).join("")}</div>
              <div class="spread-canvas">
                ${(lg.items || []).slice(0, 3).map((p, i) => `<div class="spread-tile" style="${positions[i]}"><img src="${p.dataUrl}" alt="${esc(p.name)}"></div>`).join("")}
              </div>
            </div>
            <div style="font-size:0.78rem;color:var(--muted)">${(lg.items || []).map((p) => esc(p.name)).join(" • ")}</div>
          </div>
        `).join("");
      }
    } else if (state.logSub === "planner") {
      if (!isPro()) {
        body = `
          <div class="card" style="background:var(--champagne)">
            <h3 class="serif" style="font-size:1.3rem">Weekly Capsule Planner ★</h3>
            <p style="font-size:0.86rem;color:var(--muted);margin:6px 0 12px">Lock Mon–Sun outfits in advance with cooldown protection.</p>
            <button class="btn full" id="btn-open-pro">Unlock Crinkle Pro</button>
          </div>`;
      } else {
        body = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].map((d) => {
          const entry = state.planner[d];
          return `
            <div class="card" style="display:flex;justify-content:space-between;align-items:center;gap:10px">
              <div><strong>${d}</strong><div style="font-size:0.8rem;color:var(--muted)">${entry ? esc(entry.summary) : "Tap Assign to lock current Mix & Match look"}</div></div>
              <button class="pill sage" data-plan-day="${d}">${entry ? "Update" : "Assign"}</button>
            </div>`;
        }).join("");
      }
    } else {
      if (!isPro()) {
        body = `
          <div class="card" style="background:var(--champagne)">
            <h3 class="serif" style="font-size:1.3rem">Wear Analytics &amp; Cost-Per-Wear ★</h3>
            <p style="font-size:0.86rem;color:var(--muted);margin:6px 0 12px">See your best cost-per-wear pieces, 60-day unworn deadweight items, and closet value.</p>
            <button class="btn full" id="btn-open-pro">Unlock Crinkle Pro</button>
          </div>`;
      } else {
        const totalVal = state.items.reduce((s, i) => s + (Number(i.price) || 0), 0);
        const cleanCnt = state.items.filter((i) => i.status === "CLEAN").length;
        const deadweight = state.items.filter((i) => (i.wearCount || 0) === 0).length;
        const bestCpw = [...state.items].filter((i) => (i.wearCount || 0) > 0).sort((a, b) => (a.price / a.wearCount) - (b.price / b.wearCount))[0];
        const sym = isIndiaCountry() ? "₹" : "$";
        body = `
          <div class="card">
            <h3 class="serif" style="font-size:1.25rem;margin-bottom:10px">Wardrobe Insights</h3>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
              <div class="card" style="background:var(--card-alt)"><div class="section-head">Closet Value</div><div style="font-size:1.25rem;font-weight:700">${sym}${totalVal.toLocaleString()}</div></div>
              <div class="card" style="background:var(--card-alt)"><div class="section-head">Clean Ratio</div><div style="font-size:1.25rem;font-weight:700">${cleanCnt} / ${state.items.length}</div></div>
              <div class="card" style="background:var(--card-alt)"><div class="section-head">Unworn Items</div><div style="font-size:1.25rem;font-weight:700">${deadweight}</div></div>
              <div class="card" style="background:var(--card-alt)"><div class="section-head">Looks Logged</div><div style="font-size:1.25rem;font-weight:700">${state.logs.length}</div></div>
            </div>
            ${bestCpw ? `<div style="margin-top:10px;font-size:0.84rem"><strong>Best Cost-Per-Wear:</strong> ${esc(bestCpw.name)} (${sym}${Math.round(bestCpw.price / bestCpw.wearCount)}/wear)</div>` : ""}
          </div>`;
      }
    }

    return `
      <div class="chips-row">
        ${subs.map((s) => `<button class="pill ${state.logSub === s.id ? "active" : ""}" data-logsub="${s.id}">${s.label}</button>`).join("")}
      </div>
      ${body}
    `;
  }

  function renderStudioSub() {
    if (state.studioSub === "dna") {
      return `
        <button class="pill" id="btn-studio-back">← Back to Studio</button>
        <div class="card">
          <h3 class="serif" style="font-size:1.3rem;margin-bottom:8px">Style DNA Profile</h3>
          <label class="section-head">Wardrobe Focus</label>
          <div class="chips-row" style="margin:6px 0 12px">
            ${["Men", "Women", "Unisex"].map((g) => `<button class="pill ${state.profile.styleGender === g ? "active" : ""}" data-dna-gender="${g}">${g}</button>`).join("")}
          </div>
          <label class="section-head">Undertone</label>
          <div class="chips-row" style="margin:6px 0 12px">
            ${["Warm / Olive", "Cool / Neutral", "Deep Neutral"].map((u) => `<button class="pill ${state.profile.undertone === u ? "active" : ""}" data-dna-tone="${u}">${u}</button>`).join("")}
          </div>
          <div style="font-size:0.82rem;color:var(--muted)">Saved automatically on this device.</div>
        </div>`;
    }
    if (state.studioSub === "gap") {
      if (!isPro()) { state.studioSub = "home"; state.modal = { type: "pro" }; return renderStudioTab(); }
      const counts = Object.fromEntries(CATEGORIES.map((c) => [c, state.items.filter((i) => i.category === c).length]));
      const targets = { TOP: 5, BOTTOM: 3, FOOTWEAR: 2, OUTERWEAR: 2 };
      return `
        <button class="pill" id="btn-studio-back">← Back to Studio</button>
        <div class="card">
          <h3 class="serif" style="font-size:1.3rem;margin-bottom:8px">Closet Gap Calculator</h3>
          ${Object.entries(targets).map(([c, tgt]) => {
            const have = counts[c] || 0;
            const need = Math.max(0, tgt - have);
            return `<div style="display:flex;justify-content:space-between;padding:8px 0;border-bottom:1px solid var(--hairline)"><strong>${c}</strong><span>${have} / ${tgt} ${need > 0 ? `(Add ${need} more)` : "✓ Complete"}</span></div>`;
          }).join("")}
        </div>`;
    }
    if (state.studioSub === "trip") {
      if (!isPro()) { state.studioSub = "home"; state.modal = { type: "pro" }; return renderStudioTab(); }
      const packTops = railItemsFor("TOP").slice(0, Math.min(state.tripDays, 5));
      const packBots = railItemsFor("BOTTOM").slice(0, Math.max(2, Math.ceil(state.tripDays / 2)));
      const packShoes = railItemsFor("FOOTWEAR").slice(0, 2);
      return `
        <button class="pill" id="btn-studio-back">← Back to Studio</button>
        <div class="card">
          <h3 class="serif" style="font-size:1.3rem;margin-bottom:8px">Trip &amp; Packing Capsule</h3>
          <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:10px">
            <span>Trip Length: <strong>${state.tripDays} days</strong></span>
            <div style="display:flex;gap:6px">
              <button class="step-btn" id="trip-minus">−</button>
              <button class="step-btn plus" id="trip-plus">+</button>
            </div>
          </div>
          <div class="section-head" style="margin-bottom:6px">Recommended Capsule (${packTops.length + packBots.length + packShoes.length} pieces)</div>
          ${[...packTops, ...packBots, ...packShoes].map((i) => `<div style="padding:5px 0;font-size:0.86rem">• ${esc(i.name)} (${i.category})</div>`).join("")}
        </div>`;
    }
    if (state.studioSub === "cooldowns") {
      return `
        <button class="pill" id="btn-studio-back">← Back to Studio</button>
        <div class="card">
          <h3 class="serif" style="font-size:1.25rem;margin-bottom:4px">Anti-Repeat Cooldown Rules</h3>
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
        </div>`;
    }
    return "";
  }

  function renderStudioTab() {
    if (state.studioSub !== "home") return renderStudioSub();
    return `
      <div class="card" style="background:${isPro() ? "var(--sage)" : "var(--champagne)"}">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
          <strong class="serif" style="font-size:1.25rem">Crinkle Pro</strong>
          <span class="pill ${isPro() ? "sage" : ""}">${isPro() ? "ACTIVE" : "FREE TIER"}</span>
        </div>
        <div style="font-size:0.82rem;color:var(--muted);margin-bottom:10px">
          ${isPro() ? "All 6 Pro tools unlocked on this device." : "Unlock Weekly Planner, Closet Gap, Trip Capsule, Insights & JSON Backup."}
        </div>
        ${isPro() ? "" : `<button class="btn full" id="btn-open-pro">Upgrade to Crinkle Pro</button>`}
      </div>

      <div class="studio-grid">
        <button class="studio-tile" data-studio-go="dna"><strong>Style DNA</strong><span style="font-size:0.76rem;color:var(--muted)">Profile &amp; undertone</span></button>
        <button class="studio-tile" data-studio-go="gap"><strong>Closet Gap ★</strong><span style="font-size:0.76rem;color:var(--muted)">Missing essentials</span></button>
        <button class="studio-tile" data-studio-go="trip"><strong>Trip Capsule ★</strong><span style="font-size:0.76rem;color:var(--muted)">2–14 day packing</span></button>
        <button class="studio-tile" data-studio-go="cooldowns"><strong>Anti-Repeat</strong><span style="font-size:0.76rem;color:var(--muted)">Cooldown day rules</span></button>
      </div>

      <div class="card switch-row">
        <div><strong>Dark Luxury Mode</strong><div style="font-size:0.78rem;color:var(--muted)">Obsidian &amp; Champagne Gold</div></div>
        <button class="switch-btn ${state.dark ? "on" : ""}" id="btn-toggle-dark" type="button"><span class="switch-knob"></span></button>
      </div>

      <div class="card">
        <strong>Private JSON Backup &amp; Restore ★</strong>
        <div style="font-size:0.8rem;color:var(--muted);margin:4px 0 10px">Export your entire wardrobe &amp; spreads offline.</div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
          <button class="btn white" id="btn-export-json">Export JSON</button>
          <button class="btn white" id="btn-import-json">Restore JSON</button>
        </div>
      </div>

      <div class="card" style="margin-bottom:18px">
        <strong>Rate &amp; Feedback</strong>
        <div style="display:flex;gap:6px;margin:8px 0">
          ${[1, 2, 3, 4, 5].map((n) => `<button class="pill ${state.rating >= n ? "active" : ""}" data-star="${n}">${n} ★</button>`).join("")}
        </div>
        <textarea class="input" id="fb-msg" rows="2" placeholder="Message (optional)...">${esc(state.feedbackMsg)}</textarea>
        <button class="btn full" id="btn-send-fb" style="margin-top:8px">Submit Feedback</button>
      </div>
    `;
  }

  /* ---------- Modals (Pro Sheet, Item Detail, Try On Me) ---------- */
  function renderModal() {
    const root = $("#modal-root");
    if (!state.modal) { root.innerHTML = ""; return; }

    if (state.modal.type === "pro") {
      const india = isIndiaCountry();
      const currency = india ? "INR" : "USD";
      const plans = india
        ? [{ k: "monthly", l: "Monthly", p: "₹49 / mo" }, { k: "yearly", l: "Yearly • Best Value", p: "₹299 / yr" }, { k: "lifetime", l: "Lifetime • Early Bird", p: "₹599 once" }]
        : [{ k: "monthly", l: "Monthly", p: "$2.99 / mo" }, { k: "yearly", l: "Yearly • Best Value", p: "$14.99 / yr" }, { k: "lifetime", l: "Lifetime • Launch Offer", p: "$29.99 once" }];
      const picked = state.modal.plan || "yearly";
      root.innerHTML = `
        <div class="sheet-backdrop" id="sheet-bg">
          <div class="sheet-panel">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <span class="pill active">CRINKLE PRO</span>
              <button class="pill" id="close-modal">✕</button>
            </div>
            <h2 class="serif" style="font-size:1.5rem">Master Your Entire Wardrobe</h2>
            <div style="font-size:0.82rem;color:var(--muted)">Weekly Outfit Planner • Closet Gap Calculator • Trip Capsule • Wear Analytics • Unlimited Saved Looks • JSON Backup</div>
            ${plans.map((pl) => `<div class="plan-row ${picked === pl.k ? "selected" : ""}" data-pick-plan="${pl.k}"><strong>${pl.l}</strong><strong>${pl.p}</strong></div>`).join("")}
            <a class="btn full" href="../pro.html?plan=${picked}&currency=${currency}&uid=${encodeURIComponent(state.uid)}">Continue to Dodo Checkout →</a>
            <div style="display:flex;gap:8px">
              <input class="input" id="modal-pro-code" placeholder="Have CRK-... code?" value="${esc(state.proCode)}">
              <button class="btn white" id="btn-apply-pro">Unlock</button>
            </div>
          </div>
        </div>`;
    } else if (state.modal.type === "detail") {
      const it = state.items.find((x) => x.id === state.modal.id);
      if (!it) { state.modal = null; root.innerHTML = ""; return; }
      root.innerHTML = `
        <div class="sheet-backdrop" id="sheet-bg">
          <div class="sheet-panel">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <strong class="serif" style="font-size:1.3rem">${esc(it.name)}</strong>
              <button class="pill" id="close-modal">✕</button>
            </div>
            <div class="rail-img-box" style="height:180px;border:1px solid var(--hairline)"><img src="${it.dataUrl}" alt="${esc(it.name)}"></div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
              <button class="btn white" id="det-rotate">↻ Rotate 90°</button>
              <button class="btn ${it.status === "CLEAN" ? "" : "champagne"}" id="det-status">${it.status}</button>
            </div>
            <label class="section-head">Category</label>
            <div class="chips-row">
              ${CATEGORIES.map((c) => `<button class="pill ${it.category === c ? "active" : ""}" data-det-cat="${c}">${c}</button>`).join("")}
            </div>
            <button class="btn coral full" id="det-delete">Delete Garment</button>
          </div>
        </div>`;
    } else if (state.modal.type === "tryon") {
      const pieces = currentCombo();
      root.innerHTML = `
        <div class="sheet-backdrop" id="sheet-bg">
          <div class="sheet-panel">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <strong class="serif" style="font-size:1.3rem">Try On Me</strong>
              <button class="pill" id="close-modal">✕</button>
            </div>
            <p style="font-size:0.84rem;color:var(--muted)">Download this flat-lay card and upload it with your full-body photo to Gemini Web for a free virtual try-on.</p>
            <button class="btn full" id="tryon-dl">Download Collage &amp; Open Gemini</button>
          </div>
        </div>`;
    }

    const bg = $("#sheet-bg");
    if (bg) bg.onclick = (e) => { if (e.target === bg) { state.modal = null; renderModal(); } };
    const cm = $("#close-modal");
    if (cm) cm.onclick = () => { state.modal = null; renderModal(); };
    document.querySelectorAll("[data-pick-plan]").forEach((el) => {
      el.onclick = () => { state.modal.plan = el.dataset.pickPlan; renderModal(); };
    });
    const ap = $("#btn-apply-pro");
    if (ap) ap.onclick = () => {
      const code = ($("#modal-pro-code").value || "").trim();
      state.proCode = code;
      localStorage.setItem("crinkle_pro_code", code);
      state.modal = null;
      render();
      showToast(isPro() ? "Crinkle Pro unlocked!" : "Invalid code");
    };
    const rot = $("#det-rotate");
    if (rot) rot.onclick = async () => {
      const it = state.items.find((x) => x.id === state.modal.id);
      if (!it) return;
      const img = new Image();
      img.onload = async () => {
        const c = document.createElement("canvas");
        c.width = img.height; c.height = img.width;
        const ctx = c.getContext("2d");
        ctx.translate(c.width / 2, c.height / 2);
        ctx.rotate(Math.PI / 2);
        ctx.drawImage(img, -img.width / 2, -img.height / 2);
        it.dataUrl = c.toDataURL("image/jpeg", 0.86);
        await idbPut("items", it);
        render();
      };
      img.src = it.dataUrl;
    };
    const dst = $("#det-status");
    if (dst) dst.onclick = async () => {
      const it = state.items.find((x) => x.id === state.modal.id);
      if (!it) return;
      it.status = it.status === "CLEAN" ? "LAUNDRY" : "CLEAN";
      await idbPut("items", it);
      render();
    };
    document.querySelectorAll("[data-det-cat]").forEach((b) => {
      b.onclick = async () => {
        const it = state.items.find((x) => x.id === state.modal.id);
        if (!it) return;
        it.category = b.dataset.detCat;
        await idbPut("items", it);
        render();
      };
    });
    const ddel = $("#det-delete");
    if (ddel) ddel.onclick = async () => {
      await idbDelete("items", state.modal.id);
      state.items = await idbGetAll("items");
      state.modal = null;
      render();
    };
    const tdl = $("#tryon-dl");
    if (tdl) tdl.onclick = async () => {
      await shareLookCard(currentCombo(), state.occasion);
      window.open("https://gemini.google.com/app", "_blank", "noopener");
      state.modal = null;
      renderModal();
    };
  }

  /* ---------- Main Render & Events ---------- */
  function render() {
    document.body.classList.toggle("dark", state.dark);
    const cleanCount = state.items.filter((i) => i.status === "CLEAN").length;
    const titles = {
      fit: ["TODAY'S FIT", `${cleanCount} clean ready`],
      closet: ["CLOSET RACKS", `${state.items.length} items • ${cleanCount} clean`],
      log: ["STYLE LOG", `${state.logs.length} editorial spread${state.logs.length === 1 ? "" : "s"}`],
      studio: ["STYLE STUDIO", isPro() ? "Crinkle Pro Active" : "Settings, ML & Pro"]
    };
    const [t, sub] = titles[state.tab];
    $("#topbar-title").textContent = t;
    $("#topbar-sub").textContent = sub;
    $("#topbar-action").innerHTML = `<a class="pill" href="../index.html" style="text-decoration:none">Website</a>`;

    document.querySelectorAll(".nav-tab").forEach((b) => b.classList.toggle("active", b.dataset.tab === state.tab));

    const root = $("#app-root");
    if (state.tab === "fit") root.innerHTML = renderFitTab();
    else if (state.tab === "closet") root.innerHTML = renderClosetTab();
    else if (state.tab === "log") root.innerHTML = renderLogTab();
    else root.innerHTML = renderStudioTab();

    bindEvents();
    renderModal();
  }

  function bindEvents() {
    const inst = $("#btn-install-pwa");
    if (inst && state.deferredPrompt) {
      inst.onclick = async () => { state.deferredPrompt.prompt(); await state.deferredPrompt.userChoice; state.deferredPrompt = null; render(); };
    }
    document.querySelectorAll("[data-occ]").forEach((b) => { b.onclick = () => { state.occasion = b.dataset.occ; render(); }; });
    const cdt = $("#btn-cooldown-toggle");
    if (cdt) cdt.onclick = () => { state.includeCooldown = !state.includeCooldown; render(); };
    document.querySelectorAll("[data-track]").forEach((track) => {
      const key = track.dataset.track;
      const label = track.dataset.label;
      const len = Number(track.dataset.len) || 1;
      const cards = track.querySelectorAll(".rail-item");
      const getStep = () => (cards[0] ? cards[0].offsetWidth + 12 : track.clientWidth);
      const targetIdx = (state.railIdx[key] || 0) % len;
      if (cards[0]) {
        track.scrollTo({ left: targetIdx * getStep(), behavior: "auto" });
      }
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
        if (track && card) {
          track.scrollTo({ left: idx * (card.offsetWidth + 12), behavior: "smooth" });
        }
      };
    });
    const shuf = $("#btn-shuffle");
    if (shuf) shuf.onclick = () => {
      ["TOP", "BOTTOM", "FOOTWEAR"].forEach((k) => { const n = railItemsFor(k).length; if (n > 1) state.railIdx[k] = Math.floor(Math.random() * n); });
      render();
    };
    const wt = $("#btn-wear-today"); if (wt) wt.onclick = wearToday;
    const sc = $("#btn-share-current"); if (sc) sc.onclick = () => shareLookCard(currentCombo(), state.occasion);
    const tryon = $("#btn-tryon"); if (tryon) tryon.onclick = () => { state.modal = { type: "tryon" }; renderModal(); };

    const bulk = $("#btn-bulk-upload"); if (bulk) bulk.onclick = () => $("#photo-picker").click();
    const cam = $("#btn-cam-upload"); if (cam) cam.onclick = () => $("#camera-picker").click();
    const search = $("#closet-search");
    if (search) search.oninput = (e) => {
      state.closetSearch = e.target.value; render();
      const s2 = $("#closet-search"); if (s2) { s2.focus(); s2.setSelectionRange(s2.value.length, s2.value.length); }
    };
    document.querySelectorAll("[data-cfilter]").forEach((b) => { b.onclick = () => { state.closetFilter = b.dataset.cfilter; render(); }; });
    document.querySelectorAll("[data-open-item]").forEach((el) => { el.onclick = () => { state.modal = { type: "detail", id: el.dataset.openItem }; renderModal(); }; });

    document.querySelectorAll("[data-logsub]").forEach((b) => { b.onclick = () => { state.logSub = b.dataset.logsub; render(); }; });
    document.querySelectorAll("[data-share-log]").forEach((b) => {
      b.onclick = () => { const lg = state.logs.find((x) => x.id === b.dataset.shareLog); if (lg) shareLookCard(lg.items, `${lg.date} • ${lg.occasion}`); };
    });
    document.querySelectorAll("[data-plan-day]").forEach((b) => {
      b.onclick = async () => {
        const d = b.dataset.planDay, combo = currentCombo();
        if (!combo.length) return showToast("Add clothes first");
        const summary = combo.map((x) => x.name).join(" + ");
        await idbPut("planner", { day: d, summary });
        state.planner[d] = { day: d, summary };
        render();
        showToast(`Planned ${d}`);
      };
    });

    const openPro = $("#btn-open-pro"); if (openPro) openPro.onclick = () => { state.modal = { type: "pro" }; renderModal(); };
    document.querySelectorAll("[data-studio-go]").forEach((b) => { b.onclick = () => { state.studioSub = b.dataset.studioGo; render(); }; });
    const sb = $("#btn-studio-back"); if (sb) sb.onclick = () => { state.studioSub = "home"; render(); };
    document.querySelectorAll("[data-dna-gender]").forEach((b) => { b.onclick = async () => { state.profile.styleGender = b.dataset.dnaGender; await idbPut("meta", { key: "profile", value: state.profile }); render(); }; });
    document.querySelectorAll("[data-dna-tone]").forEach((b) => { b.onclick = async () => { state.profile.undertone = b.dataset.dnaTone; await idbPut("meta", { key: "profile", value: state.profile }); render(); }; });
    const tmin = $("#trip-minus"); if (tmin) tmin.onclick = () => { state.tripDays = Math.max(2, state.tripDays - 1); render(); };
    const tpls = $("#trip-plus"); if (tpls) tpls.onclick = () => { state.tripDays = Math.min(14, state.tripDays + 1); render(); };

    document.querySelectorAll("[data-cd-dec]").forEach((b) => {
      b.onclick = async () => {
        const c = b.dataset.cdDec;
        state.cooldowns[c] = Math.max(0, (state.cooldowns[c] ?? 2) - 1);
        await idbPut("meta", { key: "cooldowns", value: state.cooldowns });
        render();
      };
    });
    document.querySelectorAll("[data-cd-inc]").forEach((b) => {
      b.onclick = async () => {
        const c = b.dataset.cdInc;
        state.cooldowns[c] = Math.min(30, (state.cooldowns[c] ?? 2) + 1);
        await idbPut("meta", { key: "cooldowns", value: state.cooldowns });
        render();
      };
    });

    const dbtn = $("#btn-toggle-dark");
    if (dbtn) dbtn.onclick = () => { state.dark = !state.dark; localStorage.setItem("crinkle_dark", state.dark ? "1" : "0"); render(); };
    const exp = $("#btn-export-json");
    if (exp) exp.onclick = () => {
      if (!isPro()) { state.modal = { type: "pro" }; renderModal(); return; }
      const payload = JSON.stringify({ items: state.items, logs: state.logs, planner: state.planner, cooldowns: state.cooldowns }, null, 2);
      const a = document.createElement("a");
      a.href = URL.createObjectURL(new Blob([payload], { type: "application/json" }));
      a.download = `crinkle-backup-${new Date().toISOString().slice(0, 10)}.json`;
      a.click();
      showToast("JSON Backup exported");
    };
    const imp = $("#btn-import-json"); if (imp) imp.onclick = () => $("#json-restore-picker").click();
    document.querySelectorAll("[data-star]").forEach((b) => { b.onclick = () => { state.rating = Number(b.dataset.star); render(); }; });
    const fb = $("#fb-msg"); if (fb) fb.oninput = (e) => { state.feedbackMsg = e.target.value; };
    const sfb = $("#btn-send-fb");
    if (sfb) sfb.onclick = async () => {
      try {
        await fetch(APPS_SCRIPT_URL, { method: "POST", mode: "no-cors", headers: { "Content-Type": "text/plain" }, body: JSON.stringify({ event: "feedback", app: "Crinkle PWA", version: "1.6.2-pwa", rating: state.rating, message: state.feedbackMsg, uid: state.uid }) });
        state.feedbackMsg = ""; render(); showToast("Feedback submitted — thank you!");
      } catch (_) { showToast("Offline — try again when online"); }
    };
  }

  async function init() {
    if ("serviceWorker" in navigator) navigator.serviceWorker.register("sw.js").catch(() => {});
    window.addEventListener("beforeinstallprompt", (e) => { e.preventDefault(); state.deferredPrompt = e; if (state.tab === "fit") render(); });
    document.querySelectorAll(".nav-tab").forEach((b) => { b.onclick = () => { state.tab = b.dataset.tab; state.studioSub = "home"; render(); }; });
    $("#photo-picker").onchange = (e) => { handlePhotoUpload(e.target.files); e.target.value = ""; };
    $("#camera-picker").onchange = (e) => { handlePhotoUpload(e.target.files); e.target.value = ""; };
    $("#json-restore-picker").onchange = async (e) => {
      const f = e.target.files[0]; if (!f) return;
      try {
        const parsed = JSON.parse(await f.text());
        for (const it of parsed.items || []) await idbPut("items", it);
        for (const lg of parsed.logs || []) await idbPut("logs", lg);
        state.items = await idbGetAll("items");
        state.logs = (await idbGetAll("logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
        render(); showToast("Backup restored!");
      } catch (_) { showToast("Invalid backup JSON"); }
      e.target.value = "";
    };

    await seedIfEmpty();
    state.items = await idbGetAll("items");
    state.logs = (await idbGetAll("logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
    (await idbGetAll("planner")).forEach((p) => { state.planner[p.day] = p; });
    const cd = await idbGet("meta", "cooldowns"); if (cd?.value) state.cooldowns = cd.value;
    const prof = await idbGet("meta", "profile"); if (prof?.value) state.profile = prof.value;

    // Warm up TFLite model in background
    if (window.CrinkleML) window.CrinkleML.ensureModel();
    render();
  }

  init();
})();
