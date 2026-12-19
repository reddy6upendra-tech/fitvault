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
  ctx.fillStyle = "#FFFFFF"; ctx.fillRect(0, 0, 320, 360);
  ctx.fillStyle = fillHex; ctx.strokeStyle = "#181512"; ctx.lineWidth = 4;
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
    onboardingCompleted: false,
    styleGender: "Men",
    skinTone: "Medium Warm",
    undertone: "Warm / Olive",
    bodyType: "Balanced",
    aesthetics: ["Old Money", "Minimalist"]
  }});
  await idbPut("meta", { key: "cooldown_rules", value: { ...DEFAULT_COOLDOWNS } });
  await idbPut("meta", { key: "seeded", value: true });
}
