/* IndexedDB Store mirroring Android Room DB (items, outfits, wear_logs, weekly_plan, meta) */
const DB_NAME = "crinkle_v2_db";
const DB_VERSION = 1;

export const CATEGORIES = ["TOP", "BOTTOM", "OUTERWEAR", "FOOTWEAR", "FULL_BODY", "ETHNIC", "ACCESSORY"];
export const OCCASIONS = ["Everyday Casual", "Smart Casual", "Work / Office", "Date / Evening", "Travel / Active", "Special Occasion"];
export const DEFAULT_COOLDOWNS = {
  TOP: 3, BOTTOM: 2, OUTERWEAR: 2, FOOTWEAR: 1, FULL_BODY: 4, ETHNIC: 5, ACCESSORY: 1
};

function openDB() {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      ["items", "wear_logs", "weekly_plan", "meta"].forEach((s) => {
        if (!db.objectStoreNames.contains(s)) {
          const kp = s === "weekly_plan" ? "day" : s === "meta" ? "key" : "id";
          db.createObjectStore(s, { keyPath: kp });
        }
      });
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

export async function idbGetAll(store) {
  const db = await openDB();
  return new Promise((res, rej) => {
    const req = db.transaction(store, "readonly").objectStore(store).getAll();
    req.onsuccess = () => res(req.result || []);
    req.onerror = () => rej(req.error);
  });
}

export async function idbGet(store, key) {
  const db = await openDB();
  return new Promise((res, rej) => {
    const req = db.transaction(store, "readonly").objectStore(store).get(key);
    req.onsuccess = () => res(req.result);
    req.onerror = () => rej(req.error);
  });
}

export async function idbPut(store, val) {
  const db = await openDB();
  return new Promise((res, rej) => {
    const tx = db.transaction(store, "readwrite");
    tx.objectStore(store).put(val);
    tx.oncomplete = () => res();
    tx.onerror = () => rej(tx.error);
  });
}

export async function idbDelete(store, key) {
  const db = await openDB();
  return new Promise((res, rej) => {
    const tx = db.transaction(store, "readwrite");
    tx.objectStore(store).delete(key);
    tx.oncomplete = () => res();
    tx.onerror = () => rej(tx.error);
  });
}

function makeStarterPng(kind, fillHex, accentHex) {
  const c = document.createElement("canvas");
  c.width = 320; c.height = 360;
  const ctx = c.getContext("2d");
  ctx.clearRect(0, 0, 320, 360);

  // Subtle editorial flat-lay drop shadow
  ctx.save();
  ctx.shadowColor = "rgba(24, 21, 18, 0.14)";
  ctx.shadowBlur = 18;
  ctx.shadowOffsetY = 10;

  ctx.fillStyle = fillHex;
  ctx.strokeStyle = "rgba(24, 21, 18, 0.22)";
  ctx.lineWidth = 2;
  ctx.lineJoin = "round";

  if (kind === "TOP") {
    ctx.beginPath();
    ctx.moveTo(118, 56);
    ctx.quadraticCurveTo(160, 76, 202, 56);
    ctx.lineTo(234, 68);
    ctx.lineTo(278, 134);
    ctx.lineTo(240, 166);
    ctx.lineTo(216, 138);
    ctx.lineTo(218, 304);
    ctx.quadraticCurveTo(160, 312, 102, 304);
    ctx.lineTo(104, 138);
    ctx.lineTo(80, 166);
    ctx.lineTo(42, 134);
    ctx.lineTo(86, 68);
    ctx.closePath();
    ctx.fill();
    ctx.restore();
    ctx.stroke();

    // Subtle fabric fold / collar / placket details
    ctx.save();
    ctx.fillStyle = accentHex;
    ctx.globalAlpha = 0.22;
    ctx.beginPath();
    ctx.moveTo(118, 56);
    ctx.quadraticCurveTo(160, 86, 202, 56);
    ctx.lineTo(192, 68);
    ctx.quadraticCurveTo(160, 94, 128, 68);
    ctx.closePath();
    ctx.fill();
    ctx.globalAlpha = 0.35;
    ctx.fillRect(157, 74, 6, 98);
    ctx.globalAlpha = 0.65;
    for (let y = 94; y <= 154; y += 20) {
      ctx.beginPath(); ctx.arc(160, y, 2.5, 0, Math.PI * 2); ctx.fill();
    }
    ctx.strokeStyle = "rgba(24,21,18,0.12)";
    ctx.lineWidth = 1.5;
    ctx.beginPath(); ctx.moveTo(104, 294); ctx.quadraticCurveTo(160, 302, 216, 294); ctx.stroke();
    ctx.restore();
  } else if (kind === "BOTTOM") {
    ctx.beginPath();
    ctx.moveTo(96, 48);
    ctx.lineTo(224, 48);
    ctx.lineTo(240, 312);
    ctx.lineTo(176, 312);
    ctx.lineTo(160, 148);
    ctx.lineTo(144, 312);
    ctx.lineTo(80, 312);
    ctx.closePath();
    ctx.fill();
    ctx.restore();
    ctx.stroke();

    // Waistband, seam & pocket hints
    ctx.save();
    ctx.fillStyle = accentHex;
    ctx.globalAlpha = 0.18;
    ctx.fillRect(96, 48, 128, 22);
    ctx.strokeStyle = "rgba(255,255,255,0.22)";
    ctx.lineWidth = 1.5;
    ctx.beginPath();
    ctx.moveTo(160, 70); ctx.lineTo(160, 140);
    ctx.moveTo(98, 72); ctx.quadraticCurveTo(118, 92, 122, 114);
    ctx.moveTo(222, 72); ctx.quadraticCurveTo(202, 92, 198, 114);
    ctx.stroke();
    ctx.fillStyle = "rgba(24,21,18,0.16)";
    ctx.fillRect(80, 302, 64, 10);
    ctx.fillRect(176, 302, 64, 10);
    ctx.restore();
  } else {
    // Editorial shoe pair
    ctx.beginPath();
    ctx.moveTo(46, 226); ctx.quadraticCurveTo(54, 168, 96, 170);
    ctx.lineTo(132, 196); ctx.quadraticCurveTo(150, 212, 148, 240);
    ctx.quadraticCurveTo(146, 258, 122, 260); ctx.lineTo(66, 260);
    ctx.quadraticCurveTo(44, 258, 46, 226); ctx.closePath();
    ctx.fill();
    ctx.stroke();

    ctx.beginPath();
    ctx.moveTo(172, 226); ctx.quadraticCurveTo(180, 168, 222, 170);
    ctx.lineTo(258, 196); ctx.quadraticCurveTo(276, 212, 274, 240);
    ctx.quadraticCurveTo(272, 258, 248, 260); ctx.lineTo(192, 260);
    ctx.quadraticCurveTo(170, 258, 172, 226); ctx.closePath();
    ctx.fill();
    ctx.restore();
    ctx.stroke();

    ctx.save();
    ctx.fillStyle = accentHex;
    ctx.globalAlpha = 0.7;
    ctx.beginPath(); ctx.roundRect(48, 246, 98, 12, 5); ctx.fill();
    ctx.beginPath(); ctx.roundRect(174, 246, 98, 12, 5); ctx.fill();
    ctx.strokeStyle = "rgba(24,21,18,0.22)";
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.moveTo(92, 184); ctx.lineTo(114, 196);
    ctx.moveTo(218, 184); ctx.lineTo(240, 196);
    ctx.stroke();
    ctx.restore();
  }
  return c.toDataURL("image/png");
}

export async function seedIfEmpty() {
  const seeded = await idbGet("meta", "seeded");
  if (seeded) return;
  const now = Date.now();
  const starters = [
    { id: "demo_1", isDemo: true, name: "Cream Casual Shirt", category: "TOP", subCategory: "Casual Shirt", primaryColor: "Cream", primaryColorHex: "#EDE2CA", formality: "SMART_CASUAL", fabricWeight: "ALL_SEASON", availabilityStatus: "CLEAN", wearCount: 2, lastWornAt: 0, price: 1800, createdAt: now, dataUrl: makeStarterPng("TOP", "#EDE2CA", "#B59D72") },
    { id: "demo_2", isDemo: true, name: "Sage T-Shirt", category: "TOP", subCategory: "T-Shirt", primaryColor: "Sage", primaryColorHex: "#8C9C79", formality: "CASUAL", fabricWeight: "LIGHT_SUMMER", availabilityStatus: "CLEAN", wearCount: 3, lastWornAt: 0, price: 900, createdAt: now, dataUrl: makeStarterPng("TOP", "#8C9C79", "#556B2F") },
    { id: "demo_3", isDemo: true, name: "Espresso Polo Shirt", category: "TOP", subCategory: "Polo Shirt", primaryColor: "Espresso", primaryColorHex: "#3E2723", formality: "SMART_CASUAL", fabricWeight: "LIGHT_SUMMER", availabilityStatus: "CLEAN", wearCount: 1, lastWornAt: 0, price: 2100, createdAt: now, dataUrl: makeStarterPng("TOP", "#3E2723", "#D2B996") },
    { id: "demo_4", isDemo: true, name: "Charcoal Trousers", category: "BOTTOM", subCategory: "Trousers", primaryColor: "Charcoal", primaryColorHex: "#374151", formality: "SMART_CASUAL", fabricWeight: "ALL_SEASON", availabilityStatus: "CLEAN", wearCount: 4, lastWornAt: 0, price: 2600, createdAt: now, dataUrl: makeStarterPng("BOTTOM", "#374151", "#171717") },
    { id: "demo_5", isDemo: true, name: "Denim Blue Jeans", category: "BOTTOM", subCategory: "Denim Jeans", primaryColor: "Denim Blue", primaryColorHex: "#3B6091", formality: "EVERYDAY", fabricWeight: "ALL_SEASON", availabilityStatus: "CLEAN", wearCount: 5, lastWornAt: 0, price: 2400, createdAt: now, dataUrl: makeStarterPng("BOTTOM", "#3B6091", "#1D3256") },
    { id: "demo_6", isDemo: true, name: "White Sneakers", category: "FOOTWEAR", subCategory: "Sneakers", primaryColor: "White", primaryColorHex: "#F4F4F5", formality: "CASUAL", fabricWeight: "ALL_SEASON", availabilityStatus: "CLEAN", wearCount: 6, lastWornAt: 0, price: 3200, createdAt: now, dataUrl: makeStarterPng("FOOTWEAR", "#F4F4F5", "#C2C7D0") },
    { id: "demo_7", isDemo: true, name: "Beige Loafers", category: "FOOTWEAR", subCategory: "Casual Shoes", primaryColor: "Beige", primaryColorHex: "#D2B996", formality: "SMART_CASUAL", fabricWeight: "ALL_SEASON", availabilityStatus: "CLEAN", wearCount: 2, lastWornAt: 0, price: 3500, createdAt: now, dataUrl: makeStarterPng("FOOTWEAR", "#D2B996", "#6F4934") }
  ];
  for (const item of starters) await idbPut("items", item);
  await idbPut("meta", { key: "profile", value: {
    onboardingCompleted: true,
    styleGender: "Men",
    skinTone: "Medium Warm",
    undertone: "Warm / Olive",
    bodyType: "Balanced",
    aesthetics: ["Old Money", "Minimalist"]
  }});
  await idbPut("meta", { key: "cooldown_rules", value: { ...DEFAULT_COOLDOWNS } });
  await idbPut("meta", { key: "seeded", value: true });
}
