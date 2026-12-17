/* Crinkle PWA — Offline-First Wardrobe & Mix-and-Match Studio */
(() => {
  "use strict";

  const APPS_SCRIPT_URL =
    "https://script.google.com/macros/s/AKfycbzydw6LyW8-oEAqZhmrf1qCNcgXQ2xfxz9bXQ8MY6Buveg9r2uXUBVaKTY-4X3e3yvT/exec";
  const DB_NAME = "crinkle_pwa_db";
  const DB_VERSION = 1;
  const CATEGORIES = ["TOP", "BOTTOM", "FOOTWEAR", "OUTERWEAR", "FULL_BODY"];

  const state = {
    tab: "fit",
    logSub: "lookbook",
    vibe: "All",
    closetFilter: "ALL",
    closetSearch: "",
    items: [],
    logs: [],
    planner: {},
    railIdx: { TOP: 0, BOTTOM: 0, FOOTWEAR: 0 },
    dark: localStorage.getItem("crinkle_dark") === "1",
    uid: localStorage.getItem("crinkle_uid") || ("pwa_" + Math.random().toString(36).slice(2, 10)),
    proCode: localStorage.getItem("crinkle_pro_code") || "",
    deferredPrompt: null,
    rating: 5,
    feedbackMsg: ""
  };
  localStorage.setItem("crinkle_uid", state.uid);

  const $ = (sel) => document.querySelector(sel);
  const esc = (s) =>
    String(s || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");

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
    el._t = setTimeout(() => {
      el.style.opacity = "0";
    }, 2600);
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
      const tx = db.transaction(store, "readonly");
      const req = tx.objectStore(store).getAll();
      req.onsuccess = () => res(req.result || []);
      req.onerror = () => rej(req.error);
    });
  }

  async function idbGet(store, key) {
    const db = await openDB();
    return new Promise((res, rej) => {
      const tx = db.transaction(store, "readonly");
      const req = tx.objectStore(store).get(key);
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

  /* ---------- Demo Starter Wardrobe (Drawn Cleanly on Canvas) ---------- */
  function makeStarterGarmentPng(kind, fillHex, accentHex) {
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
      ctx.moveTo(95, 70);
      ctx.lineTo(130, 58);
      ctx.quadraticCurveTo(160, 82, 190, 58);
      ctx.lineTo(225, 70);
      ctx.lineTo(275, 130);
      ctx.lineTo(240, 165);
      ctx.lineTo(220, 145);
      ctx.lineTo(220, 300);
      ctx.lineTo(100, 300);
      ctx.lineTo(100, 145);
      ctx.lineTo(80, 165);
      ctx.lineTo(45, 130);
      ctx.closePath();
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = accentHex;
      ctx.fillRect(148, 86, 24, 10);
    } else if (kind === "BOTTOM") {
      ctx.beginPath();
      ctx.moveTo(96, 54);
      ctx.lineTo(224, 54);
      ctx.lineTo(238, 310);
      ctx.lineTo(176, 310);
      ctx.lineTo(160, 158);
      ctx.lineTo(144, 310);
      ctx.lineTo(82, 310);
      ctx.closePath();
      ctx.fill();
      ctx.stroke();
    } else {
      ctx.beginPath();
      ctx.roundRect(56, 175, 92, 90, 22);
      ctx.roundRect(172, 175, 92, 90, 22);
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = accentHex;
      ctx.fillRect(64, 245, 76, 12);
      ctx.fillRect(180, 245, 76, 12);
    }
    return c.toDataURL("image/png");
  }

  async function seedIfEmpty() {
    const seeded = await idbGet("meta", "seeded");
    if (seeded) return;
    const starters = [
      { id: "demo_1", title: "Ivory Oxford Shirt", category: "TOP", colorName: "Ivory", colorHex: "#EFE9DC", vibe: "Smart", status: "CLEAN", wearCount: 2, price: 1800, dataUrl: makeStarterGarmentPng("TOP", "#EFE9DC", "#C8B89A") },
      { id: "demo_2", title: "Sage Relaxed Tee", category: "TOP", colorName: "Sage", colorHex: "#9CAF96", vibe: "Casual", status: "CLEAN", wearCount: 3, price: 900, dataUrl: makeStarterGarmentPng("TOP", "#9CAF96", "#6D8067") },
      { id: "demo_3", title: "Espresso Knit Polo", category: "TOP", colorName: "Espresso", colorHex: "#4B362A", vibe: "Minimal", status: "CLEAN", wearCount: 1, price: 2100, dataUrl: makeStarterGarmentPng("TOP", "#4B362A", "#D8C3A5") },
      { id: "demo_4", title: "Charcoal Pleated Trousers", category: "BOTTOM", colorName: "Charcoal", colorHex: "#2F2E2D", vibe: "Smart", status: "CLEAN", wearCount: 4, price: 2600, dataUrl: makeStarterGarmentPng("BOTTOM", "#2F2E2D", "#181512") },
      { id: "demo_5", title: "Indigo Straight Denim", category: "BOTTOM", colorName: "Navy", colorHex: "#2E4365", vibe: "Casual", status: "CLEAN", wearCount: 5, price: 2400, dataUrl: makeStarterGarmentPng("BOTTOM", "#2E4365", "#1E2D45") },
      { id: "demo_6", title: "Crisp White Sneakers", category: "FOOTWEAR", colorName: "White", colorHex: "#F4F2EE", vibe: "Casual", status: "CLEAN", wearCount: 6, price: 3200, dataUrl: makeStarterGarmentPng("FOOTWEAR", "#F4F2EE", "#D5CEC2") },
      { id: "demo_7", title: "Sand Suede Loafers", category: "FOOTWEAR", colorName: "Beige", colorHex: "#C7B293", vibe: "Smart", status: "CLEAN", wearCount: 2, price: 3500, dataUrl: makeStarterGarmentPng("FOOTWEAR", "#C7B293", "#6B563E") }
    ];
    for (const item of starters) await idbPut("items", item);
    await idbPut("meta", { key: "seeded", value: true });
  }

  /* ---------- Color & Image Processing ---------- */
  function rgbToNamedColor(r, g, b) {
    const max = Math.max(r, g, b) / 255;
    const min = Math.min(r, g, b) / 255;
    const l = (max + min) / 2;
    const d = max - min;
    const s = d === 0 ? 0 : d / (1 - Math.abs(2 * l - 1));
    let h = 0;
    if (d !== 0) {
      if (max === r / 255) h = ((g - b) / 255 / d + (g < b ? 6 : 0)) * 60;
      else if (max === g / 255) h = ((b - r) / 255 / d + 2) * 60;
      else h = ((r - g) / 255 / d + 4) * 60;
    }
    const hex =
      "#" +
      [r, g, b]
        .map((v) => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, "0"))
        .join("");

    if (l < 0.16) return { name: "Black", hex };
    if (l > 0.88 && s < 0.18) return { name: "White", hex };
    if (s < 0.14) return { name: l < 0.4 ? "Charcoal" : l < 0.7 ? "Grey" : "Ivory", hex };
    if (h < 20 || h >= 340) return { name: l < 0.35 ? "Burgundy" : "Coral", hex };
    if (h < 48) return { name: l < 0.38 ? "Espresso" : l > 0.72 ? "Beige" : "Camel", hex };
    if (h < 70) return { name: "Sand", hex };
    if (h < 165) return { name: s < 0.35 ? "Sage" : "Olive", hex };
    if (h < 255) return { name: l < 0.35 ? "Navy" : "Blue", hex };
    return { name: "Plum", hex };
  }

  function inferCategoryFromFile(file, width, height) {
    const name = (file.name || "").toLowerCase();
    if (/shoe|sneaker|boot|loafer|sandal|heel|slipper/.test(name)) return "FOOTWEAR";
    if (/pant|jean|trouser|short|skirt|chino|cargo/.test(name)) return "BOTTOM";
    if (/jacket|coat|blazer|hoodie|cardigan/.test(name)) return "OUTERWEAR";
    if (/dress|jumpsuit|kurta|suit/.test(name)) return "FULL_BODY";
    const ratio = height / Math.max(1, width);
    if (ratio > 1.38) return "BOTTOM";
    if (ratio < 0.85) return "FOOTWEAR";
    return "TOP";
  }

  async function processUploadedFiles(fileList) {
    const files = Array.from(fileList || []).slice(0, 15);
    if (!files.length) return;
    let added = 0;
    for (const file of files) {
      try {
        const url = URL.createObjectURL(file);
        const img = await new Promise((res, rej) => {
          const i = new Image();
          i.onload = () => res(i);
          i.onerror = rej;
          i.src = url;
        });
        const maxDim = 560;
        const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
        const w = Math.max(40, Math.round(img.width * scale));
        const h = Math.max(40, Math.round(img.height * scale));
        const c = document.createElement("canvas");
        c.width = w;
        c.height = h;
        const ctx = c.getContext("2d");
        ctx.fillStyle = "#FFFFFF";
        ctx.fillRect(0, 0, w, h);
        ctx.drawImage(img, 0, 0, w, h);
        URL.revokeObjectURL(url);

        // Center-box color average (ignores white background edges)
        const sx = Math.floor(w * 0.28);
        const sy = Math.floor(h * 0.28);
        const sw = Math.max(8, Math.floor(w * 0.44));
        const sh = Math.max(8, Math.floor(h * 0.44));
        const data = ctx.getImageData(sx, sy, sw, sh).data;
        let rSum = 0, gSum = 0, bSum = 0, cnt = 0;
        for (let i = 0; i < data.length; i += 16) {
          const r = data[i], g = data[i + 1], b = data[i + 2];
          if (r > 244 && g > 244 && b > 244) continue;
          rSum += r; gSum += g; bSum += b; cnt++;
        }
        const color = cnt > 0
          ? rgbToNamedColor(rSum / cnt, gSum / cnt, bSum / cnt)
          : { name: "Neutral", hex: "#CFC7B8" };

        const cat = inferCategoryFromFile(file, img.width, img.height);
        const labelMap = {
          TOP: "Top",
          BOTTOM: "Bottom",
          FOOTWEAR: "Footwear",
          OUTERWEAR: "Outerwear",
          FULL_BODY: "Full Outfit"
        };
        const item = {
          id: "it_" + Date.now() + "_" + Math.random().toString(36).slice(2, 6),
          title: `${color.name} ${labelMap[cat]}`,
          category: cat,
          colorName: color.name,
          colorHex: color.hex,
          vibe: "Casual",
          status: "CLEAN",
          wearCount: 0,
          price: 1500,
          dataUrl: c.toDataURL("image/jpeg", 0.84)
        };
        await idbPut("items", item);
        added++;
      } catch (_) {
        // skip unreadable file
      }
    }
    state.items = await idbGetAll("items");
    render();
    showToast(`Added ${added} item${added === 1 ? "" : "s"} to Closet`);
  }

  /* ---------- Helpers ---------- */
  function cleanItemsByCat(cat) {
    const matches = state.items.filter((it) => {
      if (it.status !== "CLEAN") return false;
      if (cat === "TOP") return it.category === "TOP" || it.category === "OUTERWEAR";
      return it.category === cat;
    });
    if (state.vibe === "All") return matches;
    const vibeFiltered = matches.filter((it) => it.vibe === state.vibe);
    return vibeFiltered.length ? vibeFiltered : matches;
  }

  function currentSelectedLook() {
    const tops = cleanItemsByCat("TOP");
    const bottoms = cleanItemsByCat("BOTTOM");
    const shoes = cleanItemsByCat("FOOTWEAR");
    const t = tops.length ? tops[state.railIdx.TOP % tops.length] : null;
    const b = bottoms.length ? bottoms[state.railIdx.BOTTOM % bottoms.length] : null;
    const f = shoes.length ? shoes[state.railIdx.FOOTWEAR % shoes.length] : null;
    return { top: t, bottom: b, footwear: f };
  }

  async function wearTodayCurrentLook() {
    const { top, bottom, footwear } = currentSelectedLook();
    const pieces = [top, bottom, footwear].filter(Boolean);
    if (!pieces.length) {
      showToast("Add clean clothes in Closet first");
      return;
    }
    for (const p of pieces) {
      p.wearCount = (p.wearCount || 0) + 1;
      await idbPut("items", p);
    }
    const logEntry = {
      id: "log_" + Date.now(),
      date: new Date().toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" }),
      vibe: state.vibe === "All" ? "Daily Editorial" : state.vibe,
      items: pieces.map((p) => ({
        id: p.id,
        title: p.title,
        category: p.category,
        colorHex: p.colorHex,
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

  async function shareLookCard(itemsList, subtitle) {
    const pieces = itemsList.filter(Boolean);
    if (!pieces.length) return showToast("Nothing to share yet");
    const c = document.createElement("canvas");
    c.width = 900;
    c.height = 1125;
    const ctx = c.getContext("2d");
    ctx.fillStyle = "#FAF7F2";
    ctx.fillRect(0, 0, 900, 1125);
    ctx.strokeStyle = "#DAD1C3";
    ctx.lineWidth = 3;
    ctx.strokeRect(28, 28, 844, 1069);

    ctx.fillStyle = "#181512";
    ctx.font = "700 44px Georgia, serif";
    ctx.fillText("CRINKLE LOOKBOOK", 56, 94);
    ctx.fillStyle = "#6B6257";
    ctx.font = "600 22px sans-serif";
    ctx.fillText(subtitle || "Daily Capsule Mix & Match", 56, 130);

    const boxes = [
      { x: 160, y: 185, w: 380, h: 360 },
      { x: 340, y: 460, w: 380, h: 360 },
      { x: 130, y: 710, w: 310, h: 270 }
    ];
    for (let i = 0; i < Math.min(3, pieces.length); i++) {
      const box = boxes[i];
      ctx.fillStyle = "#FFFFFF";
      ctx.fillRect(box.x, box.y, box.w, box.h);
      ctx.strokeStyle = "#DAD1C3";
      ctx.strokeRect(box.x, box.y, box.w, box.h);
      const im = await new Promise((res) => {
        const img = new Image();
        img.onload = () => res(img);
        img.onerror = () => res(null);
        img.src = pieces[i].dataUrl;
      });
      if (im) {
        const ratio = Math.min((box.w - 24) / im.width, (box.h - 24) / im.height);
        const dw = im.width * ratio;
        const dh = im.height * ratio;
        ctx.drawImage(im, box.x + (box.w - dw) / 2, box.y + (box.h - dh) / 2, dw, dh);
      }
    }

    ctx.fillStyle = "#181512";
    ctx.font = "600 22px sans-serif";
    ctx.fillText(pieces.map((p) => p.title).join("  •  "), 56, 1045);
    ctx.fillStyle = "#6B6257";
    ctx.font = "500 18px sans-serif";
    ctx.fillText("crinkle.app — 100% Private Digital Closet", 56, 1076);

    const blob = await new Promise((res) => c.toBlob(res, "image/png"));
    const file = new File([blob], "crinkle-lookbook.png", { type: "image/png" });
    if (navigator.share && navigator.canShare && navigator.canShare({ files: [file] })) {
      try {
        await navigator.share({
          title: "My Crinkle Look",
          text: "Styled in Crinkle — private pocket wardrobe",
          files: [file]
        });
        return;
      } catch (_) {
        // fallback to download
      }
    }
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = "crinkle-lookbook.png";
    a.click();
    showToast("Lookbook card downloaded");
  }

  /* ---------- Install Banner Helper ---------- */
  function renderInstallBanner() {
    const isStandalone =
      window.matchMedia("(display-mode: standalone)").matches || window.navigator.standalone === true;
    if (isStandalone) return "";
    const ua = navigator.userAgent || "";
    const isIOS = /iPad|iPhone|iPod/.test(ua) && !window.MSStream;
    if (isIOS) {
      return `
        <div class="install-banner">
          <div><strong>Install on iPhone:</strong> Tap <strong>Share (□↑)</strong> → <strong>Add to Home Screen</strong> to keep your closet saved permanently offline.</div>
        </div>
      `;
    }
    if (state.deferredPrompt) {
      return `
        <div class="install-banner">
          <div><strong>Install Crinkle App</strong> for instant offline home-screen access.</div>
          <button class="pill sage" id="btn-install-pwa">Install</button>
        </div>
      `;
    }
    return "";
  }

  /* ---------- Render Tabs ---------- */
  function renderFitTab() {
    const vibes = ["All", "Casual", "Smart", "Minimal"];
    const tops = cleanItemsByCat("TOP");
    const bottoms = cleanItemsByCat("BOTTOM");
    const shoes = cleanItemsByCat("FOOTWEAR");

    const buildRail = (label, cat, list) => {
      if (!list.length) {
        return `
          <div class="rail-wrap">
            <div class="rail-head"><span>${label}</span><span>0 clean</span></div>
            <div class="card" style="text-align:center;color:var(--muted);font-size:0.86rem">
              No clean ${label.toLowerCase()} yet. Add one in Closet.
            </div>
          </div>`;
      }
      const idx = state.railIdx[cat] % list.length;
      const cards = list
        .map(
          (it, i) => `
          <div class="rail-item" data-rail-cat="${cat}" data-rail-i="${i}" style="${i === idx ? "border-width:2px" : "opacity:0.82"}">
            <div class="rail-img-box"><img src="${it.dataUrl}" alt="${esc(it.title)}"></div>
            <div style="font-weight:700;font-size:0.88rem">${esc(it.title)}</div>
            <div style="font-size:0.74rem;color:var(--muted)">${esc(it.colorName)} • ${it.wearCount || 0}x worn</div>
          </div>`
        )
        .join("");

      return `
        <div class="rail-wrap">
          <div class="rail-head">
            <span>${label}</span>
            <span>${idx + 1} / ${list.length} • Tap or swipe</span>
          </div>
          <div class="rail-track" data-track="${cat}">${cards}</div>
        </div>`;
    };

    return `
      ${renderInstallBanner()}
      <div class="chips-row">
        ${vibes
          .map((v) => `<button class="pill ${state.vibe === v ? "active" : ""}" data-vibe="${v}">${v}</button>`)
          .join("")}
      </div>
      ${buildRail("TOPS", "TOP", tops)}
      ${buildRail("BOTTOMS", "BOTTOM", bottoms)}
      ${buildRail("FOOTWEAR", "FOOTWEAR", shoes)}
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-top:4px">
        <button class="btn champagne" id="btn-shuffle">↻ Shuffle All</button>
        <button class="btn" id="btn-wear-today">✓ Wear Today</button>
      </div>
      <button class="btn white full" id="btn-share-current">Share Lookbook Card (PNG)</button>
    `;
  }

  function renderClosetTab() {
    const q = state.closetSearch.trim().toLowerCase();
    const filtered = state.items.filter((it) => {
      if (state.closetFilter === "CLEAN" && it.status !== "CLEAN") return false;
      if (state.closetFilter === "LAUNDRY" && it.status !== "LAUNDRY") return false;
      if (q && !`${it.title} ${it.colorName} ${it.category}`.toLowerCase().includes(q)) return false;
      return true;
    });

    const racks = CATEGORIES.map((cat) => {
      const list = filtered.filter((it) => it.category === cat);
      if (!list.length) return "";
      return `
        <div class="rack-section">
          <div class="rail-head"><span>${cat.replace("_", " ")} RACK</span><span>${list.length} items</span></div>
          <div class="rack-row">
            ${list
              .map(
                (it) => `
              <div class="rack-card">
                <div class="rack-thumb">
                  <img src="${it.dataUrl}" alt="${esc(it.title)}">
                </div>
                <div style="display:flex;align-items:center;gap:6px;margin-bottom:4px">
                  <span style="width:10px;height:10px;border-radius:50%;background:${esc(it.colorHex)};border:1px solid var(--ink);flex-shrink:0"></span>
                  <span style="font-weight:700;font-size:0.8rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(it.title)}</span>
                </div>
                <div style="display:flex;gap:4px;flex-wrap:wrap">
                  <button class="pill" style="padding:3px 8px;font-size:0.68rem" data-cycle-cat="${it.id}">${it.category}</button>
                  <button class="pill ${it.status === "CLEAN" ? "sage" : ""}" style="padding:3px 8px;font-size:0.68rem" data-toggle-status="${it.id}">${it.status}</button>
                  <button class="pill" style="padding:3px 7px;font-size:0.68rem" data-del-item="${it.id}">×</button>
                </div>
              </div>`
              )
              .join("")}
          </div>
        </div>`;
    }).join("");

    return `
      <div class="card" style="background:var(--champagne);display:flex;justify-content:space-between;align-items:center;gap:10px">
        <div style="font-size:0.8rem">
          <strong>Photo Tip:</strong> Lay clothes flat on a plain light background in daylight for accurate color & rail matching.
        </div>
        <button class="btn" id="btn-add-clothes" style="flex-shrink:0">+ Add</button>
      </div>
      <input class="input" id="closet-search" placeholder="Search shirt, navy, sneakers..." value="${esc(state.closetSearch)}">
      <div class="chips-row">
        ${["ALL", "CLEAN", "LAUNDRY"]
          .map((f) => `<button class="pill ${state.closetFilter === f ? "active" : ""}" data-cfilter="${f}">${f}</button>`)
          .join("")}
      </div>
      ${racks || '<div class="card" style="text-align:center;color:var(--muted)">No matching items. Tap + Add to upload clothes.</div>'}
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
        body = state.logs
          .map((lg) => {
            const swatches = (lg.items || [])
              .map((p) => `<div class="swatch-dot" style="background:${esc(p.colorHex || "#DDD")}"></div>`)
              .join("");
            const positions = [
              "top:10px;left:14px;width:48%;height:125px;z-index:2;",
              "bottom:10px;right:14px;width:48%;height:125px;z-index:3;",
              "bottom:12px;left:18px;width:36%;height:96px;z-index:4;"
            ];
            const tiles = (lg.items || [])
              .slice(0, 3)
              .map(
                (p, i) => `
              <div class="spread-tile" style="${positions[i]}">
                <img src="${p.dataUrl}" alt="${esc(p.title)}">
              </div>`
              )
              .join("");
            return `
              <div class="spread-card">
                <div style="display:flex;justify-content:space-between;align-items:center">
                  <div>
                    <div class="serif" style="font-size:1.15rem;font-weight:700">${esc(lg.date)}</div>
                    <div style="font-size:0.75rem;color:var(--muted)">${esc(lg.vibe)}</div>
                  </div>
                  <button class="pill" data-share-log="${lg.id}">Share PNG</button>
                </div>
                <div class="spread-body">
                  <div class="swatch-col">${swatches}</div>
                  <div class="spread-canvas">${tiles}</div>
                </div>
                <div style="font-size:0.78rem;color:var(--muted)">${(lg.items || []).map((p) => esc(p.title)).join(" • ")}</div>
              </div>`;
          })
          .join("");
      }
    } else if (state.logSub === "planner") {
      const days = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
      if (!isPro()) {
        body = `
          <div class="card" style="background:var(--champagne)">
            <h3 class="serif" style="font-size:1.3rem">Weekly Capsule Planner ★</h3>
            <p style="font-size:0.86rem;color:var(--muted);margin:6px 0 12px">Plan Mon–Sun outfits in advance and unlock Cost-Per-Wear Insights & JSON Backup with Crinkle Pro.</p>
            <a class="btn full" href="../pro.html?plan=yearly&uid=${encodeURIComponent(state.uid)}" style="text-decoration:none">Unlock Crinkle Pro</a>
          </div>`;
      } else {
        body = days
          .map((d) => {
            const entry = state.planner[d];
            return `
              <div class="card" style="display:flex;justify-content:space-between;align-items:center;gap:10px">
                <div>
                  <strong>${d}</strong>
                  <div style="font-size:0.8rem;color:var(--muted)">${entry ? esc(entry.summary) : "Tap Assign to lock current Fit rail"}</div>
                </div>
                <button class="pill sage" data-plan-day="${d}">${entry ? "Update" : "Assign"}</button>
              </div>`;
          })
          .join("");
      }
    } else {
      const total = state.items.length;
      const clean = state.items.filter((i) => i.status === "CLEAN").length;
      const topWorn = [...state.items].sort((a, b) => (b.wearCount || 0) - (a.wearCount || 0))[0];
      body = `
        <div class="card">
          <h3 class="serif" style="font-size:1.25rem;margin-bottom:8px">Wardrobe Insights</h3>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px">
            <div class="card" style="background:var(--card-alt)"><div style="font-size:0.75rem;color:var(--muted)">CLEAN RATIO</div><div style="font-size:1.3rem;font-weight:700">${clean} / ${total}</div></div>
            <div class="card" style="background:var(--card-alt)"><div style="font-size:0.75rem;color:var(--muted)">LOOKS LOGGED</div><div style="font-size:1.3rem;font-weight:700">${state.logs.length}</div></div>
          </div>
          ${topWorn ? `<div style="margin-top:10px;font-size:0.84rem"><strong>Most Worn:</strong> ${esc(topWorn.title)} (${topWorn.wearCount || 0}x)</div>` : ""}
        </div>`;
    }

    return `
      <div class="chips-row">
        ${subs
          .map((s) => `<button class="pill ${state.logSub === s.id ? "active" : ""}" data-logsub="${s.id}">${s.label}</button>`)
          .join("")}
      </div>
      ${body}
    `;
  }

  function renderStudioTab() {
    return `
      <div class="card" style="display:flex;justify-content:space-between;align-items:center">
        <div>
          <strong>Dark Luxury Mode</strong>
          <div style="font-size:0.78rem;color:var(--muted)">Switch between Editorial Linen & Obsidian</div>
        </div>
        <button class="pill ${state.dark ? "sage" : ""}" id="btn-toggle-dark">${state.dark ? "Dark ON" : "Light ON"}</button>
      </div>

      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
          <strong>Crinkle Pro</strong>
          <span class="pill ${isPro() ? "sage" : ""}">${isPro() ? "ACTIVE" : "FREE"}</span>
        </div>
        <div style="font-size:0.82rem;color:var(--muted);margin-bottom:10px">
          Device ID: <code>${esc(state.uid)}</code>
        </div>
        <div style="display:flex;gap:8px;margin-bottom:10px">
          <input class="input" id="pro-code-input" placeholder="Enter activation code (e.g. CRINKLE-PRO-...)" value="${esc(state.proCode)}">
          <button class="btn" id="btn-save-pro">Apply</button>
        </div>
        <a class="btn champagne full" href="../pro.html?plan=yearly&uid=${encodeURIComponent(state.uid)}" style="text-decoration:none">Get Pro via Dodo Payments</a>
      </div>

      <div class="card">
        <strong>Private JSON Backup & Restore</strong>
        <div style="font-size:0.8rem;color:var(--muted);margin:4px 0 10px">Your wardrobe lives locally on this device. Export a backup before clearing browser data.</div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
          <button class="btn white" id="btn-export-json">Export JSON</button>
          <button class="btn white" id="btn-import-json">Restore JSON</button>
        </div>
      </div>

      <div class="card" style="margin-bottom:18px">
        <strong>Send Feedback</strong>
        <div style="display:flex;gap:6px;margin:8px 0">
          ${[1, 2, 3, 4, 5]
            .map((n) => `<button class="pill ${state.rating >= n ? "active" : ""}" data-star="${n}">${n} ★</button>`)
            .join("")}
        </div>
        <textarea class="input" id="fb-msg" rows="2" placeholder="What would make Crinkle better?">${esc(state.feedbackMsg)}</textarea>
        <button class="btn full" id="btn-send-fb" style="margin-top:8px">Submit Feedback</button>
      </div>
    `;
  }

  function render() {
    document.body.classList.toggle("dark", state.dark);
    const titles = {
      fit: ["TODAY'S FIT", `${state.items.filter((i) => i.status === "CLEAN").length} clean pieces ready`],
      closet: ["CLOSET RACKS", `${state.items.length} items stored privately`],
      log: ["STYLE LOG", `${state.logs.length} editorial spread${state.logs.length === 1 ? "" : "s"}`],
      studio: ["STUDIO", "Theme, Backup & Pro"]
    };
    const [t, sub] = titles[state.tab];
    $("#topbar-title").textContent = t;
    $("#topbar-sub").textContent = sub;
    $("#topbar-action").innerHTML =
      state.tab === "closet"
        ? `<button class="pill sage" id="top-add-btn">+ Upload</button>`
        : `<a class="pill" href="../index.html" style="text-decoration:none">Website</a>`;

    document.querySelectorAll(".nav-tab").forEach((b) => {
      b.classList.toggle("active", b.dataset.tab === state.tab);
    });

    const root = $("#app-root");
    if (state.tab === "fit") root.innerHTML = renderFitTab();
    else if (state.tab === "closet") root.innerHTML = renderClosetTab();
    else if (state.tab === "log") root.innerHTML = renderLogTab();
    else root.innerHTML = renderStudioTab();

    bindDynamicEvents();
  }

  function bindDynamicEvents() {
    const installBtn = $("#btn-install-pwa");
    if (installBtn && state.deferredPrompt) {
      installBtn.onclick = async () => {
        state.deferredPrompt.prompt();
        await state.deferredPrompt.userChoice;
        state.deferredPrompt = null;
        render();
      };
    }

    document.querySelectorAll("[data-vibe]").forEach((el) => {
      el.onclick = () => {
        state.vibe = el.dataset.vibe;
        render();
      };
    });

    document.querySelectorAll("[data-rail-cat]").forEach((el) => {
      el.onclick = () => {
        const cat = el.dataset.railCat;
        const i = Number(el.dataset.railI);
        state.railIdx[cat] = i;
        render();
      };
    });

    const shuf = $("#btn-shuffle");
    if (shuf) {
      shuf.onclick = () => {
        ["TOP", "BOTTOM", "FOOTWEAR"].forEach((c) => {
          const len = cleanItemsByCat(c).length;
          if (len > 1) state.railIdx[c] = Math.floor(Math.random() * len);
        });
        render();
      };
    }

    const wearBtn = $("#btn-wear-today");
    if (wearBtn) wearBtn.onclick = wearTodayCurrentLook;

    const shareCur = $("#btn-share-current");
    if (shareCur) {
      shareCur.onclick = () => {
        const l = currentSelectedLook();
        shareLookCard([l.top, l.bottom, l.footwear], state.vibe === "All" ? "Daily Editorial Mix" : state.vibe);
      };
    }

    const addBtn = $("#btn-add-clothes") || $("#top-add-btn");
    if (addBtn) addBtn.onclick = () => $("#photo-picker").click();
    const topAdd = $("#top-add-btn");
    if (topAdd) topAdd.onclick = () => $("#photo-picker").click();

    const search = $("#closet-search");
    if (search) {
      search.oninput = (e) => {
        state.closetSearch = e.target.value;
        render();
        const s2 = $("#closet-search");
        if (s2) {
          s2.focus();
          s2.setSelectionRange(s2.value.length, s2.value.length);
        }
      };
    }

    document.querySelectorAll("[data-cfilter]").forEach((b) => {
      b.onclick = () => {
        state.closetFilter = b.dataset.cfilter;
        render();
      };
    });

    document.querySelectorAll("[data-cycle-cat]").forEach((b) => {
      b.onclick = async () => {
        const it = state.items.find((x) => x.id === b.dataset.cycleCat);
        if (!it) return;
        const next = CATEGORIES[(CATEGORIES.indexOf(it.category) + 1) % CATEGORIES.length];
        it.category = next;
        await idbPut("items", it);
        render();
      };
    });

    document.querySelectorAll("[data-toggle-status]").forEach((b) => {
      b.onclick = async () => {
        const it = state.items.find((x) => x.id === b.dataset.toggleStatus);
        if (!it) return;
        it.status = it.status === "CLEAN" ? "LAUNDRY" : "CLEAN";
        await idbPut("items", it);
        render();
      };
    });

    document.querySelectorAll("[data-del-item]").forEach((b) => {
      b.onclick = async () => {
        await idbDelete("items", b.dataset.delItem);
        state.items = await idbGetAll("items");
        render();
      };
    });

    document.querySelectorAll("[data-logsub]").forEach((b) => {
      b.onclick = () => {
        state.logSub = b.dataset.logsub;
        render();
      };
    });

    document.querySelectorAll("[data-share-log]").forEach((b) => {
      b.onclick = () => {
        const lg = state.logs.find((x) => x.id === b.dataset.shareLog);
        if (lg) shareLookCard(lg.items, `${lg.date} • ${lg.vibe}`);
      };
    });

    document.querySelectorAll("[data-plan-day]").forEach((b) => {
      b.onclick = async () => {
        const day = b.dataset.planDay;
        const l = currentSelectedLook();
        const summary = [l.top, l.bottom, l.footwear].filter(Boolean).map((x) => x.title).join(" + ");
        if (!summary) return showToast("Add clothes first");
        await idbPut("planner", { day, summary });
        state.planner[day] = { day, summary };
        render();
        showToast(`Planned ${day}`);
      };
    });

    const darkBtn = $("#btn-toggle-dark");
    if (darkBtn) {
      darkBtn.onclick = () => {
        state.dark = !state.dark;
        localStorage.setItem("crinkle_dark", state.dark ? "1" : "0");
        render();
      };
    }

    const savePro = $("#btn-save-pro");
    if (savePro) {
      savePro.onclick = () => {
        const code = ($("#pro-code-input").value || "").trim();
        state.proCode = code;
        localStorage.setItem("crinkle_pro_code", code);
        render();
        showToast(isPro() ? "Crinkle Pro activated!" : "Pro code cleared");
      };
    }

    const expBtn = $("#btn-export-json");
    if (expBtn) {
      expBtn.onclick = () => {
        const payload = JSON.stringify({ items: state.items, logs: state.logs, planner: state.planner }, null, 2);
        const a = document.createElement("a");
        a.href = URL.createObjectURL(new Blob([payload], { type: "application/json" }));
        a.download = `crinkle-backup-${new Date().toISOString().slice(0, 10)}.json`;
        a.click();
        showToast("JSON Backup exported");
      };
    }

    const impBtn = $("#btn-import-json");
    if (impBtn) impBtn.onclick = () => $("#json-restore-picker").click();

    document.querySelectorAll("[data-star]").forEach((b) => {
      b.onclick = () => {
        state.rating = Number(b.dataset.star);
        render();
      };
    });

    const fbMsg = $("#fb-msg");
    if (fbMsg) fbMsg.oninput = (e) => { state.feedbackMsg = e.target.value; };

    const sendFb = $("#btn-send-fb");
    if (sendFb) {
      sendFb.onclick = async () => {
        try {
          await fetch(APPS_SCRIPT_URL, {
            method: "POST",
            mode: "no-cors",
            headers: { "Content-Type": "text/plain" },
            body: JSON.stringify({
              event: "feedback",
              app: "Crinkle PWA",
              version: "1.6.0-pwa",
              rating: state.rating,
              message: state.feedbackMsg,
              uid: state.uid
            })
          });
          state.feedbackMsg = "";
          render();
          showToast("Feedback submitted — thank you!");
        } catch (_) {
          showToast("Offline — feedback will retry later");
        }
      };
    }
  }

  /* ---------- Init ---------- */
  async function init() {
    if ("serviceWorker" in navigator) {
      navigator.serviceWorker.register("sw.js").catch(() => {});
    }
    window.addEventListener("beforeinstallprompt", (e) => {
      e.preventDefault();
      state.deferredPrompt = e;
      if (state.tab === "fit") render();
    });

    document.querySelectorAll(".nav-tab").forEach((btn) => {
      btn.onclick = () => {
        state.tab = btn.dataset.tab;
        render();
      };
    });

    $("#photo-picker").onchange = (e) => {
      processUploadedFiles(e.target.files);
      e.target.value = "";
    };

    $("#json-restore-picker").onchange = async (e) => {
      const f = e.target.files[0];
      if (!f) return;
      try {
        const parsed = JSON.parse(await f.text());
        for (const it of parsed.items || []) await idbPut("items", it);
        for (const lg of parsed.logs || []) await idbPut("logs", lg);
        state.items = await idbGetAll("items");
        state.logs = (await idbGetAll("logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
        render();
        showToast("Backup restored!");
      } catch (_) {
        showToast("Invalid backup JSON");
      }
      e.target.value = "";
    };

    await seedIfEmpty();
    state.items = await idbGetAll("items");
    state.logs = (await idbGetAll("logs")).sort((a, b) => (a.id < b.id ? 1 : -1));
    const planRows = await idbGetAll("planner");
    planRows.forEach((p) => { state.planner[p.day] = p; });
    render();
  }

  init();
})();
