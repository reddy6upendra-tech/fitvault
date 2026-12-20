/* Crinkle PWA On-Device Vision Pipeline
 * - Self-hosted TFLite (EfficientNetV2B1 dual-head: 21 garment classes + 4-way orientation)
 * - Adaptive CIELAB border flood-fill + connected-components isolation + pair preservation
 * - Capped ambient white-balance compensation applied to BOTH color stats AND neural input
 * - Shadow/highlight-trimmed color bucketing + secondary color extraction + 5-class pattern detection
 * - Adaptive orientation-aware TTA (0° + H-flip; adds 90°/270° only when confidence < 0.68)
 * - Neural + silhouette fusion with confidence scoring and top-3 predictions
 */
import { matchClosestColor, FASHION_PALETTE, rgbToLab, labDistance } from "./color.js";

const MODEL_URL = new URL("../models/fitvault_fashion_v5_static.tflite", import.meta.url).href;
const LITERT_ESM = "https://cdn.jsdelivr.net/npm/@litertjs/core/+esm";
const LITERT_WASM = "https://cdn.jsdelivr.net/npm/@litertjs/core/wasm/";
const FASHION_CLASSES = [
  "TShirt", "PoloShirt", "CasualShirt", "Sweater",
  "Jeans", "Trousers", "Shorts", "Skirt",
  "Jacket", "Hoodie",
  "Sneakers", "CasualShoes", "Sandals",
  "Watch", "Belt", "Sunglasses", "Cap", "Bag", "Tie",
  "KurtaEthnic", "Dress"
];
const PATTERN_CLASSES = ["Solid", "Striped", "Checked", "Printed", "Colorblock"];
const FORMALITY_CLASSES = ["CASUAL", "EVERYDAY", "SMART_CASUAL", "SPECIAL_OCCASION"];

// Keras SavedModel sorts dict outputs alphabetically:
//   :0 = formality [1,4], :1 = garment [1,21], :2 = orientation [1,4], :3 = pattern [1,5]
const OUTPUT_NAME_TO_HEAD = {
  "StatefulPartitionedCall_1:0": "formality",
  "StatefulPartitionedCall_1:1": "garment",
  "StatefulPartitionedCall_1:2": "orientation",
  "StatefulPartitionedCall_1:3": "pattern",
  "formality": "formality",
  "garment": "garment",
  "orientation": "orientation",
  "pattern": "pattern"
};
const CLASS_INDEX = Object.fromEntries(FASHION_CLASSES.map((c, i) => [c, i]));
const SKIP_UPSIDE_DOWN_FLIP = new Set([
  "Sandals", "CasualShoes", "Sneakers", "Watch", "Belt", "Sunglasses", "Cap"
]);
const TALL_GARMENTS = new Set(["Jeans", "Trousers", "Dress", "KurtaEthnic", "Skirt"]);

let modelPromise = null;
let modelStatus = "idle";
let modelError = null;

export function getMlStatus() { return modelStatus; }
export function getMlError() { return modelError; }

let liteRtMod = null;

export async function ensureModel() {
  if (modelPromise) return modelPromise;
  modelPromise = (async () => {
    modelStatus = "loading";
    modelError = null;
    try {
      liteRtMod = await import(LITERT_ESM);
      await liteRtMod.loadLiteRt(LITERT_WASM);
      const m = await liteRtMod.loadAndCompile(MODEL_URL, { accelerator: "wasm" });
      // Warm up once silently so the first garment scan feels instant
      try {
        const dummy = new liteRtMod.Tensor(new Float32Array(1 * 224 * 224 * 3).fill(255), [1, 224, 224, 3]);
        await m.run(dummy);
        dummy.delete?.();
      } catch (_) { /* ignore warmup failure */ }
      modelStatus = "ready";
      console.info("[CrinkleML] LiteRT v5 ready (4-head WASM/XNNPACK)");
      return m;
    } catch (e) {
      console.warn("CrinkleML LiteRT load failed:", e);
      modelStatus = "fallback";
      modelError = e?.message || String(e);
      modelPromise = null; // allow retry on next upload
      return null;
    }
  })();
  return modelPromise;
}

function softmax(arr) {
  let max = -Infinity;
  for (let i = 0; i < arr.length; i++) if (arr[i] > max) max = arr[i];
  const out = new Float32Array(arr.length);
  let sum = 0;
  for (let i = 0; i < arr.length; i++) {
    const e = Math.exp(arr[i] - max);
    out[i] = e;
    sum += e;
  }
  const inv = sum > 0 ? 1 / sum : 1;
  for (let i = 0; i < arr.length; i++) out[i] *= inv;
  return out;
}

function median(values) {
  if (!values.length) return 245;
  const sorted = values.slice().sort((a, b) => a - b);
  const mid = sorted.length >> 1;
  return sorted.length % 2 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) * 0.5;
}

function estimateBorderBackgroundAndWB(d, w, h) {
  const rs = [], gs = [], bs = [];
  let wbR = 0, wbG = 0, wbB = 0, wbCnt = 0;
  const step = Math.max(2, Math.floor(Math.min(w, h) / 48));
  const marginX = Math.max(4, Math.floor(w * 0.08));
  const marginY = Math.max(4, Math.floor(h * 0.08));

  for (let y = 0; y < h; y += step) {
    for (let x = 0; x < w; x += step) {
      const onRing = x < marginX || x >= w - marginX || y < marginY || y >= h - marginY;
      if (!onRing) continue;
      const i = (y * w + x) * 4;
      const r = d[i], g = d[i + 1], b = d[i + 2];
      rs.push(r); gs.push(g); bs.push(b);
      const spread = Math.max(r, g, b) - Math.min(r, g, b);
      if (r > 155 && g > 155 && b > 155 && spread <= 38) {
        wbR += r; wbG += g; wbB += b; wbCnt++;
      }
    }
  }

  const bgR = median(rs), bgG = median(gs), bgB = median(bs);
  const bgLab = rgbToLab(bgR, bgG, bgB);

  let gainR = 1, gainG = 1, gainB = 1;
  if (wbCnt >= 18) {
    const mR = wbR / wbCnt, mG = wbG / wbCnt, mB = wbB / wbCnt;
    const gray = (mR + mG + mB) / 3;
    gainR = Math.min(1.16, Math.max(0.86, gray / Math.max(1, mR)));
    gainG = Math.min(1.16, Math.max(0.86, gray / Math.max(1, mG)));
    gainB = Math.min(1.16, Math.max(0.86, gray / Math.max(1, mB)));
  }

  return { bgR, bgG, bgB, bgLab, gainR, gainG, gainB };
}

function isolatePrimaryComponents(isBg, w, h) {
  const gw = 96, gh = 96;
  const gridFg = new Uint8Array(gw * gh);
  for (let gy = 0; gy < gh; gy++) {
    const sy = Math.min(h - 1, Math.floor(((gy + 0.5) * h) / gh));
    for (let gx = 0; gx < gw; gx++) {
      const sx = Math.min(w - 1, Math.floor(((gx + 0.5) * w) / gw));
      gridFg[gy * gw + gx] = isBg[sy * w + sx] ? 0 : 1;
    }
  }

  const labels = new Int32Array(gw * gh);
  const areas = new Map();
  const scores = new Map();
  const sumX = new Map();
  const sumY = new Map();
  const queue = new Int32Array(gw * gh);
  let cur = 0;

  for (let i = 0; i < gw * gh; i++) {
    if (!gridFg[i] || labels[i]) continue;
    cur++;
    let head = 0, tail = 0;
    queue[tail++] = i;
    labels[i] = cur;
    let cnt = 0, weighted = 0, sx = 0, sy = 0;
    while (head < tail) {
      const idx = queue[head++];
      const gx = idx % gw, gy = (idx / gw) | 0;
      cnt++; sx += gx; sy += gy;
      const inCenter = gx >= gw * 0.18 && gx <= gw * 0.82 && gy >= gh * 0.18 && gy <= gh * 0.82;
      weighted += inCenter ? 1.65 : 0.75;
      if (gx > 0 && gridFg[idx - 1] && !labels[idx - 1]) { labels[idx - 1] = cur; queue[tail++] = idx - 1; }
      if (gx + 1 < gw && gridFg[idx + 1] && !labels[idx + 1]) { labels[idx + 1] = cur; queue[tail++] = idx + 1; }
      if (gy > 0 && gridFg[idx - gw] && !labels[idx - gw]) { labels[idx - gw] = cur; queue[tail++] = idx - gw; }
      if (gy + 1 < gh && gridFg[idx + gw] && !labels[idx + gw]) { labels[idx + gw] = cur; queue[tail++] = idx + gw; }
    }
    areas.set(cur, cnt);
    scores.set(cur, weighted);
    sumX.set(cur, sx);
    sumY.set(cur, sy);
  }

  if (areas.size <= 1) return isBg;
  let primary = 0, bestScore = -1;
  for (const [lbl, sc] of scores.entries()) {
    if (sc > bestScore) { bestScore = sc; primary = lbl; }
  }
  const pArea = areas.get(primary) || 1;
  const pCx = (sumX.get(primary) || 0) / pArea;
  const pCy = (sumY.get(primary) || 0) / pArea;

  const keep = new Set([primary]);
  for (const [lbl, area] of areas.entries()) {
    if (lbl === primary) continue;
    const cx = (sumX.get(lbl) || 0) / Math.max(1, area);
    const cy = (sumY.get(lbl) || 0) / Math.max(1, area);
    const distNorm = Math.hypot(cx - pCx, cy - pCy) / gw;
    // Keep paired shoe/sandal blob if comparable size and nearby
    if (area >= pArea * 0.28 && pArea < gw * gh * 0.42 && distNorm <= 0.55) {
      keep.add(lbl);
    }
  }
  if (keep.size === areas.size) return isBg;

  for (let y = 0; y < h; y++) {
    const gy = Math.min(gh - 1, Math.floor((y * gh) / h));
    const rowOff = y * w;
    const gOff = gy * gw;
    for (let x = 0; x < w; x++) {
      const gx = Math.min(gw - 1, Math.floor((x * gw) / w));
      const lbl = labels[gOff + gx];
      if (lbl && !keep.has(lbl)) isBg[rowOff + x] = 1;
    }
  }
  return isBg;
}

function buildBorderBgClusters(d, w, h, maxClusters = 6) {
  const buckets = new Map();
  const step = Math.max(2, Math.floor(Math.min(w, h) / 48));
  const marginX = Math.max(5, Math.floor(w * 0.08));
  const marginY = Math.max(5, Math.floor(h * 0.08));
  for (let y = 0; y < h; y += step) {
    for (let x = 0; x < w; x += step) {
      if (!(x < marginX || x >= w - marginX || y < marginY || y >= h - marginY)) continue;
      const i = (y * w + x) * 4;
      const r = d[i], g = d[i + 1], b = d[i + 2];
      // 4-bit quantized RGB key groups similar shades of bedsheet / wood / wall
      const key = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
      let acc = buckets.get(key);
      if (!acc) { acc = { count: 0, sr: 0, sg: 0, sb: 0 }; buckets.set(key, acc); }
      acc.count++; acc.sr += r; acc.sg += g; acc.sb += b;
    }
  }
  const ranked = Array.from(buckets.values()).sort((a, b) => b.count - a.count);
  const clusters = [];
  for (const bkt of ranked) {
    if (clusters.length >= maxClusters) break;
    const r = bkt.sr / bkt.count, g = bkt.sg / bkt.count, b = bkt.sb / bkt.count;
    const lab = rgbToLab(r, g, b);
    // Keep only perceptually distinct border clusters
    if (clusters.every((c) => labDistance(c.lab, lab) >= 12)) {
      clusters.push({ r, g, b, lab, count: bkt.count });
    }
  }
  return clusters;
}

function createCleanCutoutAndStats(srcCanvas, options = {}) {
  const skipBgRemoval = Boolean(options.skipBgRemoval);
  const w = srcCanvas.width, h = srcCanvas.height;
  const ctx = srcCanvas.getContext("2d", { willReadFrequently: true });
  const imgData = ctx.getImageData(0, 0, w, h);
  const d = imgData.data;

  const { gainR, gainG, gainB } = estimateBorderBackgroundAndWB(d, w, h);
  const bgClusters = buildBorderBgClusters(d, w, h, 4);
  const totalBorderCnt = bgClusters.reduce((s, c) => s + c.count, 0) || 1;
  const domBg = bgClusters[0] || null;
  const isUniformBorder = Boolean(domBg && (domBg.count / totalBorderCnt) >= 0.62);

  let isBg = new Uint8Array(w * h);
  let bgRemoved = false;
  if (!skipBgRemoval && isUniformBorder) {
    // Conservative single-dominant-cluster flood-fill (tight tolerance prevents eating white/grey/cream clothes)
    const queue = new Int32Array(w * h);
    let qHead = 0, qTail = 0;
    const labTol = 11.5;

    const pushBg = (x, y) => {
      if (x < 0 || x >= w || y < 0 || y >= h) return;
      const p = y * w + x;
      if (isBg[p]) return;
      const i = p * 4;
      if (labDistance(rgbToLab(d[i], d[i + 1], d[i + 2]), domBg.lab) <= labTol) {
        isBg[p] = 1;
        queue[qTail++] = p;
      }
    };

    for (let x = 0; x < w; x++) { pushBg(x, 0); pushBg(x, h - 1); }
    for (let y = 0; y < h; y++) { pushBg(0, y); pushBg(w - 1, y); }
    while (qHead < qTail) {
      const p = queue[qHead++];
      const x = p % w, y = (p / w) | 0;
      pushBg(x + 1, y); pushBg(x - 1, y); pushBg(x, y + 1); pushBg(x, y - 1);
    }

    let bgCount = 0;
    for (let p = 0; p < w * h; p++) if (isBg[p]) bgCount++;
    const bgRatio = bgCount / (w * h);
    const fgRatio = 1 - bgRatio;
    if (bgRatio > 0.85 || bgRatio < 0.03 || fgRatio < 0.12) {
      // Never shred the garment — keep original crisp photo intact
      isBg = new Uint8Array(w * h);
    } else {
      isBg = isolatePrimaryComponents(isBg, w, h);
      let fgAfter = 0;
      for (let p = 0; p < w * h; p++) if (!isBg[p]) fgAfter++;
      if (fgAfter < w * h * 0.12) {
        isBg = new Uint8Array(w * h);
      } else {
        bgRemoved = true;
      }
    }
  }

  let minX = w, minY = h, maxX = 0, maxY = 0, fgCount = 0;
  const rawPixels = [];
  const rawPixelsAllCenter = [];
  let lumSum = 0, lumSqSum = 0, hTrans = 0, hSamples = 0;
  const step = Math.max(1, Math.floor(Math.min(w, h) / 140));
  const cX0 = Math.floor(w * 0.22), cX1 = Math.floor(w * 0.78);
  const cY0 = Math.floor(h * 0.18), cY1 = Math.floor(h * 0.82);

  for (let y = 0; y < h; y++) {
    let prevLumH = -1;
    const sampleRow = y % step === 0;
    for (let x = 0; x < w; x++) {
      const p = y * w + x, i = p * 4;
      if (bgRemoved && isBg[p]) {
        d[i] = 255; d[i + 1] = 255; d[i + 2] = 255; d[i + 3] = 255;
        prevLumH = -1;
        continue;
      }
      fgCount++;
      if (x < minX) minX = x; if (x > maxX) maxX = x;
      if (y < minY) minY = y; if (y > maxY) maxY = y;

      if (sampleRow && x % step === 0) {
        const inSampleZone = bgRemoved
          ? (x > 2 && x + 2 < w && y > 2 && y + 2 < h &&
             !isBg[p - 2] && !isBg[p + 2] && !isBg[p - 2 * w] && !isBg[p + 2 * w])
          : (x >= cX0 && x <= cX1 && y >= cY0 && y <= cY1);
        if (inSampleZone) {
          const r = d[i], g = d[i + 1], b = d[i + 2];
          const lum = 0.2126 * r + 0.7152 * g + 0.0722 * b;
          const pxObj = { r, g, b, lum };
          rawPixelsAllCenter.push(pxObj);
          // When background wasn't cleanly removed, reject pixels matching the dominant border color
          // so grey floors / blue bedsheets don't overpower the garment's real color
          const matchesBorder = !bgRemoved && domBg &&
            labDistance(rgbToLab(r, g, b), domBg.lab) <= 14.5;
          if (!matchesBorder) {
            rawPixels.push(pxObj);
            lumSum += lum;
            lumSqSum += lum * lum;
            if (prevLumH >= 0 && Math.abs(lum - prevLumH) > 22) hTrans++;
            prevLumH = lum;
            hSamples++;
          } else {
            prevLumH = -1;
          }
        } else {
          prevLumH = -1;
        }
      }
    }
  }
  if (rawPixels.length < 30 && rawPixelsAllCenter.length > 0) {
    rawPixels.push(...rawPixelsAllCenter);
  }

  // Write cleaned background back only when we actually produced a clean non-destructive cutout
  if (bgRemoved) {
    ctx.putImageData(imgData, 0, 0);
  }

  // Vertical luminance transitions for Striped vs Checked distinction
  const vX0 = bgRemoved ? minX : cX0;
  const vX1 = bgRemoved ? maxX : cX1;
  const vY0 = bgRemoved ? minY : cY0;
  const vY1 = bgRemoved ? maxY : cY1;
  let vTrans = 0, vSamples = 0;
  for (let x = vX0; x <= vX1; x += step) {
    let prevLumV = -1;
    for (let y = vY0; y <= vY1; y += step) {
      const p = y * w + x;
      if (!bgRemoved || !isBg[p]) {
        const i = p * 4;
        const lum = 0.2126 * d[i] + 0.7152 * d[i + 1] + 0.0722 * d[i + 2];
        if (prevLumV >= 0 && Math.abs(lum - prevLumV) > 22) vTrans++;
        prevLumV = lum;
        vSamples++;
      } else {
        prevLumV = -1;
      }
    }
  }

  // Trim shadow/glare extremes & bucket colors with white balance
  let primary = FASHION_PALETTE[5];
  const secondaryColors = [];
  let midtoneList = rawPixels;
  if (rawPixels.length >= 50) {
    const sorted = rawPixels.slice().sort((a, b) => a.lum - b.lum);
    const startIdx = Math.floor(sorted.length * 0.10);
    const endIdx = Math.max(startIdx + 1, Math.floor(sorted.length * 0.92));
    midtoneList = sorted.slice(startIdx, endIdx);
  }

  if (midtoneList.length > 0) {
    const buckets = new Map();
    let totalSamples = 0;
    for (const px of midtoneList) {
      const cr = Math.min(255, Math.max(0, Math.round(px.r * gainR)));
      const cg = Math.min(255, Math.max(0, Math.round(px.g * gainG)));
      const cb = Math.min(255, Math.max(0, Math.round(px.b * gainB)));
      const key = ((cr >> 3) << 10) | ((cg >> 3) << 5) | (cb >> 3);
      let acc = buckets.get(key);
      if (!acc) { acc = { count: 0, sumR: 0, sumG: 0, sumB: 0 }; buckets.set(key, acc); }
      acc.count++; acc.sumR += cr; acc.sumG += cg; acc.sumB += cb;
      totalSamples++;
    }
    const ranked = Array.from(buckets.values()).sort((a, b) => b.count - a.count);
    const top = ranked[0];
    const topR = top.sumR / top.count, topG = top.sumG / top.count, topB = top.sumB / top.count;
    let cohR = 0, cohG = 0, cohB = 0, cohCnt = 0;
    for (const bkt of ranked.slice(0, 4)) {
      const br = bkt.sumR / bkt.count, bg = bkt.sumG / bkt.count, bb = bkt.sumB / bkt.count;
      if (Math.abs(br - topR) + Math.abs(bg - topG) + Math.abs(bb - topB) <= 45) {
        cohR += bkt.sumR; cohG += bkt.sumG; cohB += bkt.sumB; cohCnt += bkt.count;
      }
    }
    const pR = Math.round(cohCnt > 0 ? cohR / cohCnt : topR);
    const pG = Math.round(cohCnt > 0 ? cohG / cohCnt : topG);
    const pB = Math.round(cohCnt > 0 ? cohB / cohCnt : topB);
    primary = matchClosestColor(pR, pG, pB);
    const primaryLab = rgbToLab(pR, pG, pB);

    // Smooth lit-surface boost: prevent room-lit white cotton collapsing to Light Grey
    const spread = Math.max(pR, pG, pB) - Math.min(pR, pG, pB);
    if ((primary.name === "Light Grey" || primary.name === "Grey") &&
        primaryLab.l >= 66 && primaryLab.l <= 74 && spread <= 14 && midtoneList.length >= 40) {
      const p78 = midtoneList[Math.min(midtoneList.length - 1, Math.floor(midtoneList.length * 0.78))];
      const lr = Math.min(255, Math.round(p78.r * gainR));
      const lg = Math.min(255, Math.round(p78.g * gainG));
      const lb = Math.min(255, Math.round(p78.b * gainB));
      const litMatch = matchClosestColor(lr, lg, lb);
      if (litMatch.name === "White" || litMatch.name === "Off-White") primary = litMatch;
    }

    for (const bkt of ranked.slice(1)) {
      if (secondaryColors.length >= 2) break;
      if (bkt.count / Math.max(1, totalSamples) < 0.07) break;
      const sr = Math.round(bkt.sumR / bkt.count);
      const sg = Math.round(bkt.sumG / bkt.count);
      const sb = Math.round(bkt.sumB / bkt.count);
      const sLab = rgbToLab(sr, sg, sb);
      if (labDistance(primaryLab, sLab) >= 15) {
        const m = matchClosestColor(sr, sg, sb);
        if (m.name !== primary.name && !secondaryColors.includes(m.name)) {
          secondaryColors.push(m.name);
        }
      }
    }
  }

  // Pattern classification
  const lumCount = Math.max(1, rawPixels.length);
  const meanLum = lumSum / lumCount;
  const lumVariance = Math.max(0, lumSqSum / lumCount - meanLum * meanLum);
  const hRate = hSamples > 0 ? hTrans / hSamples : 0;
  const vRate = vSamples > 0 ? vTrans / vSamples : 0;
  const strongCheckered = hRate >= 0.135 && vRate >= 0.135 && lumVariance > 1400;

  let pattern = "Solid";
  if (hRate >= 0.115 && vRate >= 0.115 && (lumVariance >= 1150 || (secondaryColors.length > 0 && hRate >= 0.145 && vRate >= 0.145))) {
    pattern = "Checked";
  } else if (Math.max(hRate, vRate) >= 0.115 && (lumVariance >= 1150 || (secondaryColors.length > 0 && Math.max(hRate, vRate) >= 0.145))) {
    pattern = "Striped";
  } else if (secondaryColors.length >= 2 && hRate > 0.16) {
    pattern = "Printed";
  } else if (lumVariance > 1850 && secondaryColors.length > 0) {
    pattern = "Colorblock";
  }

  // Geometry: elongation, fillRatio, split-legs, paired blobs
  const boxW = Math.max(1, maxX - minX + 1);
  const boxH = Math.max(1, maxY - minY + 1);
  const elongation = Math.max(boxW / boxH, boxH / boxW);
  const fillRatio = fgCount / Math.max(1, boxW * boxH);

  let hasSplitLegs = false;
  let twoSideBySideBlobs = false;
  if (fgCount > w * h * 0.03 && boxW >= 24 && boxH >= 24) {
    const isFg = (px, py) => px >= 0 && px < w && py >= 0 && py < h && !isBg[py * w + px];
    const vBand = (yA, yB) => {
      const ys = Math.max(0, Math.floor(minY + boxH * yA));
      const ye = Math.min(h - 1, Math.floor(minY + boxH * yB));
      const mA = Math.floor(minX + boxW * 0.43), mB = Math.floor(minX + boxW * 0.57);
      const lA = Math.floor(minX + boxW * 0.14), lB = Math.floor(minX + boxW * 0.36);
      const rA = Math.floor(minX + boxW * 0.64), rB = Math.floor(minX + boxW * 0.86);
      let mT = 0, mO = 0, lT = 0, lO = 0;
      for (let sy = ys; sy <= ye; sy += 2) {
        for (let sx = mA; sx <= mB; sx += 2) { mT++; if (isFg(sx, sy)) mO++; }
        for (let sx = lA; sx <= lB; sx += 2) { lT++; if (isFg(sx, sy)) lO++; }
        for (let sx = rA; sx <= rB; sx += 2) { lT++; if (isFg(sx, sy)) lO++; }
      }
      return [mT ? mO / mT : 1, lT ? lO / lT : 0];
    };
    const hBand = (xA, xB) => {
      const xs = Math.max(0, Math.floor(minX + boxW * xA));
      const xe = Math.min(w - 1, Math.floor(minX + boxW * xB));
      const mA = Math.floor(minY + boxH * 0.43), mB = Math.floor(minY + boxH * 0.57);
      const tA = Math.floor(minY + boxH * 0.14), tB = Math.floor(minY + boxH * 0.36);
      const bA = Math.floor(minY + boxH * 0.64), bB = Math.floor(minY + boxH * 0.86);
      let mT = 0, mO = 0, lT = 0, lO = 0;
      for (let sx = xs; sx <= xe; sx += 2) {
        for (let sy = mA; sy <= mB; sy += 2) { mT++; if (isFg(sx, sy)) mO++; }
        for (let sy = tA; sy <= tB; sy += 2) { lT++; if (isFg(sx, sy)) lO++; }
        for (let sy = bA; sy <= bB; sy += 2) { lT++; if (isFg(sx, sy)) lO++; }
      }
      return [mT ? mO / mT : 1, lT ? lO / lT : 0];
    };

    const [topMid, topLeg] = vBand(0.12, 0.34);
    const [botMid, botLeg] = vBand(0.64, 0.88);
    const [leftMid, leftLeg] = hBand(0.12, 0.36);
    const [rightMid, rightLeg] = hBand(0.64, 0.88);

    const vTop = topMid >= 0.42 && botMid < 0.28 && botLeg > 0.32;
    const vBot = botMid >= 0.42 && topMid < 0.28 && topLeg > 0.32;
    const hLeft = leftMid >= 0.42 && rightMid < 0.28 && rightLeg > 0.32;
    const hRight = rightMid >= 0.42 && leftMid < 0.28 && leftLeg > 0.32;
    const bothV = topMid < 0.24 && botMid < 0.24 && topLeg > 0.30 && botLeg > 0.30;
    const bothH = leftMid < 0.24 && rightMid < 0.24 && leftLeg > 0.30 && rightLeg > 0.30;

    hasSplitLegs = vTop || vBot || hLeft || hRight;
    twoSideBySideBlobs = !hasSplitLegs && (bothV || bothH);
  }

  let outCanvas = srcCanvas;
  if (bgRemoved && fgCount > w * h * 0.03 && maxX > minX && maxY > minY) {
    const pad = 14;
    const cx0 = Math.max(0, minX - pad), cy0 = Math.max(0, minY - pad);
    const cw = Math.min(w - cx0, maxX - minX + 1 + pad * 2);
    const ch = Math.min(h - cy0, maxY - minY + 1 + pad * 2);
    outCanvas = document.createElement("canvas");
    outCanvas.width = cw;
    outCanvas.height = ch;
    const octx = outCanvas.getContext("2d");
    octx.fillStyle = "#FFFFFF";
    octx.fillRect(0, 0, cw, ch);
    octx.drawImage(srcCanvas, cx0, cy0, cw, ch, 0, 0, cw, ch);
  }

  return {
    cutoutCanvas: outCanvas,
    stats: {
      elongation,
      aspectRatio: boxH / boxW,
      fillRatio,
      hasSplitLegs,
      twoSideBySideBlobs,
      isCheckedPattern: pattern === "Checked",
      strongCheckered,
      primary,
      secondaryColors,
      pattern,
      wbGain: { r: gainR, g: gainG, b: gainB }
    }
  };
}

function rotateCanvas(src, deg) {
  if (!deg || deg % 360 === 0) return src;
  const swap = deg % 180 !== 0;
  const c = document.createElement("canvas");
  c.width = swap ? src.height : src.width;
  c.height = swap ? src.width : src.height;
  const ctx = c.getContext("2d");
  ctx.fillStyle = "#FFFFFF";
  ctx.fillRect(0, 0, c.width, c.height);
  ctx.translate(c.width / 2, c.height / 2);
  ctx.rotate((deg * Math.PI) / 180);
  ctx.drawImage(src, -src.width / 2, -src.height / 2);
  return c;
}

function flipCanvasHorizontal(src) {
  const c = document.createElement("canvas");
  c.width = src.width;
  c.height = src.height;
  const ctx = c.getContext("2d");
  ctx.fillStyle = "#FFFFFF";
  ctx.fillRect(0, 0, c.width, c.height);
  ctx.translate(c.width, 0);
  ctx.scale(-1, 1);
  ctx.drawImage(src, 0, 0);
  return c;
}

function applyWbToLetterbox(canvas, wbGain) {
  const lb = document.createElement("canvas");
  lb.width = 224;
  lb.height = 224;
  const lctx = lb.getContext("2d", { willReadFrequently: true });
  lctx.fillStyle = "#FFFFFF";
  lctx.fillRect(0, 0, 224, 224);
  const scale = Math.min((224 * 0.92) / canvas.width, (224 * 0.92) / canvas.height);
  const dw = Math.max(8, Math.round(canvas.width * scale));
  const dh = Math.max(8, Math.round(canvas.height * scale));
  lctx.drawImage(canvas, Math.round((224 - dw) / 2), Math.round((224 - dh) / 2), dw, dh);

  if (wbGain && (Math.abs(wbGain.r - 1) > 0.02 || Math.abs(wbGain.g - 1) > 0.02 || Math.abs(wbGain.b - 1) > 0.02)) {
    const id = lctx.getImageData(0, 0, 224, 224);
    const px = id.data;
    for (let i = 0; i < px.length; i += 4) {
      px[i] = Math.min(255, Math.round(px[i] * wbGain.r));
      px[i + 1] = Math.min(255, Math.round(px[i + 1] * wbGain.g));
      px[i + 2] = Math.min(255, Math.round(px[i + 2] * wbGain.b));
    }
    lctx.putImageData(id, 0, 0);
  }
  return lb;
}

async function runSingle(model, canvas, wbGain) {
  const lb = applyWbToLetterbox(canvas, wbGain);
  const px = lb.getContext("2d", { willReadFrequently: true }).getImageData(0, 0, 224, 224).data;
  const f32 = new Float32Array(224 * 224 * 3);
  for (let i = 0, j = 0; i < px.length; i += 4, j += 3) {
    f32[j] = px[i];
    f32[j + 1] = px[i + 1];
    f32[j + 2] = px[i + 2];
  }
  const input = new liteRtMod.Tensor(f32, [1, 224, 224, 3]);
  const rawOut = await model.run(input);
  input.delete?.();

  const read = (t) => {
    const d = t.toTypedArray();
    const copy = new Float32Array(d);
    t.delete?.();
    return copy;
  };
  let classProbs = null, patternProbs = null, oriProbs = null, formalityProbs = null;
  const assign = (key, t) => {
    const copy = read(t);
    const mapped = OUTPUT_NAME_TO_HEAD[key] || null;
    if (mapped === "garment" || (!mapped && copy.length === FASHION_CLASSES.length)) {
      classProbs = softmax(copy);
    } else if (mapped === "pattern" || (!mapped && copy.length === PATTERN_CLASSES.length)) {
      patternProbs = softmax(copy);
    } else if (mapped === "orientation") {
      oriProbs = softmax(copy);
    } else if (mapped === "formality") {
      formalityProbs = softmax(copy);
    } else if (copy.length === 4) {
      if (!formalityProbs) formalityProbs = softmax(copy);
      else if (!oriProbs) oriProbs = softmax(copy);
    }
  };

  if (Array.isArray(rawOut)) {
    // Prefer signature-sorted metadata order when named keys are absent:
    //   [formality(4), garment(21), orientation(4), pattern(5)]
    if (rawOut.length === 4 && rawOut[0]?.toTypedArray) {
      const shapes = rawOut.map((t) => t.toTypedArray ? t.toTypedArray().length : 0);
      if (shapes[0] === 4 && shapes[1] === 21 && shapes[2] === 4 && shapes[3] === 5) {
        formalityProbs = softmax(read(rawOut[0]));
        classProbs = softmax(read(rawOut[1]));
        oriProbs = softmax(read(rawOut[2]));
        patternProbs = softmax(read(rawOut[3]));
      } else {
        rawOut.forEach((t, idx) => assign(String(idx), t));
      }
    } else {
      rawOut.forEach((t, idx) => assign(String(idx), t));
    }
  } else if (rawOut && typeof rawOut === "object") {
    for (const [k, t] of Object.entries(rawOut)) assign(k, t);
  }
  return { classProbs, oriProbs, patternProbs, formalityProbs };
}

function argmaxWithConf(probs) {
  if (!probs || !probs.length) return { idx: 0, conf: 0 };
  let idx = 0, conf = probs[0];
  for (let i = 1; i < probs.length; i++) {
    if (probs[i] > conf) { conf = probs[i]; idx = i; }
  }
  return { idx, conf };
}

function topConfidence(probs) {
  return argmaxWithConf(probs).conf;
}

/**
 * Adaptive Multi-Head TTA:
 * - Always blends upright (0°) + horizontal flip (fast, symmetry-preserving, avoids rotated misfires)
 * - Adds 90° / 270° only when upright garment confidence < 0.68
 * - Simultaneously averages garment, pattern, and formality heads
 */
async function runAdaptiveTta(model, uprightCanvas, initialOut, wbGain) {
  const nG = FASHION_CLASSES.length;
  const nP = PATTERN_CLASSES.length;
  const nF = FORMALITY_CLASSES.length;
  const gSum = new Float32Array(nG), gMax = new Float32Array(nG);
  const pSum = new Float32Array(nP);
  const fSum = new Float32Array(nF);
  let wG = 0, wP = 0, wF = 0;

  const add = (out, w) => {
    if (!out) return;
    if (out.classProbs) {
      wG += w;
      for (let j = 0; j < nG; j++) {
        gSum[j] += out.classProbs[j] * w;
        if (out.classProbs[j] > gMax[j]) gMax[j] = out.classProbs[j];
      }
    }
    if (out.patternProbs) {
      wP += w;
      for (let j = 0; j < nP; j++) pSum[j] += out.patternProbs[j] * w;
    }
    if (out.formalityProbs) {
      wF += w;
      for (let j = 0; j < nF; j++) fSum[j] += out.formalityProbs[j] * w;
    }
  };

  add(initialOut, 1.45);
  const flipped = flipCanvasHorizontal(uprightCanvas);
  add(await runSingle(model, flipped, wbGain), 1.25);

  const uprightConf = topConfidence(initialOut?.classProbs);
  if (uprightConf < 0.68) {
    for (const ang of [90, 270]) {
      const rot = rotateCanvas(uprightCanvas, ang);
      add(await runSingle(model, rot, wbGain), 0.70);
    }
  }

  if (!wG) return null;
  return {
    garmentProbs: Float32Array.from({ length: nG }, (_, j) => 0.80 * (gSum[j] / wG) + 0.20 * gMax[j]),
    patternProbs: wP > 0 ? Float32Array.from({ length: nP }, (_, j) => pSum[j] / wP) : null,
    formalityProbs: wF > 0 ? Float32Array.from({ length: nF }, (_, j) => fSum[j] / wF) : null
  };
}

function fuseClassification(probs, stats, categoryHint = null) {
  const p = Float32Array.from(probs);
  const idx = (n) => CLASS_INDEX[n] ?? 0;
  const prob = (n) => p[idx(n)] || 0;

  // 1. Physical impossible masks
  if (stats.elongation < 1.95 && stats.fillRatio > 0.30) {
    p[idx("Tie")] = 0;
    p[idx("Belt")] = 0;
  }

  // 2. Joined-waist split legs confirm bottoms (never override clear footwear)
  const rawFootwear = prob("Sandals") + prob("CasualShoes") + prob("Sneakers");
  if (stats.hasSplitLegs && rawFootwear < 0.35) {
    if (stats.elongation < 1.24 && prob("Shorts") >= 0.08 && prob("Shorts") >= prob("Jeans") * 0.4) {
      p[idx("Shorts")] += 0.50;
    } else if (prob("Jeans") + prob("Trousers") + prob("Shorts") >= 0.14) {
      const jP = prob("Jeans"), tP = prob("Trousers"), den = Math.max(0.01, jP + tP);
      p[idx("Jeans")] += 0.65 * ((jP + 0.01) / (den + 0.02));
      p[idx("Trousers")] += 0.65 * ((tP + 0.01) / (den + 0.02));
    }
  }

  // 3. Separate paired blobs boost footwear
  if (stats.twoSideBySideBlobs && !stats.hasSplitLegs) {
    p[idx("Sandals")] *= 1.35;
    p[idx("CasualShoes")] *= 1.35;
    p[idx("Sneakers")] *= 1.35;
  }

  // 4. Compact folded plaid/checkered top correction (including false Shorts predictions)
  const rawBottom = prob("Jeans") + prob("Trousers");
  const rawSkirt = prob("Skirt");
  if (stats.isCheckedPattern && !stats.hasSplitLegs && !stats.twoSideBySideBlobs &&
      stats.elongation < 1.38 && rawBottom < 0.35 && rawSkirt < 0.65) {
    p[idx("Cap")] *= 0.20;
    p[idx("Skirt")] *= 0.35;
    p[idx("Shorts")] *= 0.30;
    p[idx("CasualShirt")] += 0.35;
  }

  // 5. Elongated denim stabilization
  if (stats.elongation >= 1.24 && prob("Jeans") >= 0.36 && prob("CasualShirt") < 0.15) {
    p[idx("Jeans")] += 0.15;
  }

  const updatedTop = prob("TShirt") + prob("PoloShirt") + prob("CasualShirt") + prob("Sweater");
  const kurta = prob("KurtaEthnic");
  const suppressSkirt = stats.isCheckedPattern && !stats.hasSplitLegs && rawSkirt < 0.65 && updatedTop > 0.12;
  const scores = {
    TOP: updatedTop + (stats.elongation < 1.28 && kurta < 0.65 ? kurta * 0.5 : 0),
    BOTTOM: prob("Jeans") + prob("Trousers") + prob("Shorts") + (suppressSkirt ? 0 : prob("Skirt")),
    OUTERWEAR: prob("Jacket") + prob("Hoodie"),
    FOOTWEAR: prob("Sneakers") + prob("CasualShoes") + prob("Sandals"),
    ACCESSORY: prob("Watch") + prob("Belt") + prob("Sunglasses") + prob("Cap") + prob("Bag") + prob("Tie"),
    ETHNIC: (stats.elongation >= 1.28 || kurta >= 0.65) ? kurta : kurta * 0.45,
    FULL_BODY: prob("Dress")
  };

  let bestCat = "TOP", bestVal = -1, totalScore = 0;
  for (const [k, v] of Object.entries(scores)) {
    totalScore += v;
    if (v > bestVal) { bestVal = v; bestCat = k; }
  }
  const confidence = totalScore > 0 ? Math.min(0.99, Math.max(0.15, bestVal / totalScore)) : 0.4;

  let subCategory = "Casual Shirt", fabricWeight = "ALL_SEASON", formality = "CASUAL", fit = "Regular";
  if (bestCat === "TOP") {
    const s = ["TShirt", "PoloShirt", "CasualShirt", "Sweater"].reduce((a, b) => prob(b) > prob(a) ? b : a);
    if (s === "PoloShirt") { subCategory = "Polo Shirt"; fabricWeight = "LIGHT_SUMMER"; formality = "SMART_CASUAL"; }
    else if (s === "CasualShirt") { subCategory = "Casual Shirt"; formality = "EVERYDAY"; }
    else if (s === "Sweater") { subCategory = "Sweater"; fabricWeight = "HEAVY_WINTER"; formality = "SMART_CASUAL"; }
    else { subCategory = "T-Shirt"; fabricWeight = "LIGHT_SUMMER"; }
  } else if (bestCat === "BOTTOM") {
    const list = suppressSkirt ? ["Jeans", "Trousers", "Shorts"] : ["Jeans", "Trousers", "Shorts", "Skirt"];
    const s = list.reduce((a, b) => prob(b) > prob(a) ? b : a);
    if (s === "Jeans") { subCategory = "Denim Jeans"; formality = "EVERYDAY"; }
    else if (s === "Shorts") { subCategory = "Shorts"; fabricWeight = "LIGHT_SUMMER"; }
    else if (s === "Skirt") { subCategory = "Skirt"; fabricWeight = "LIGHT_SUMMER"; formality = "SMART_CASUAL"; }
    else { subCategory = "Trousers"; formality = "SMART_CASUAL"; }
  } else if (bestCat === "OUTERWEAR") {
    if (prob("Hoodie") > prob("Jacket")) {
      subCategory = "Hoodie"; fabricWeight = "HEAVY_WINTER"; fit = "Relaxed";
    } else {
      subCategory = "Jacket"; fabricWeight = "HEAVY_WINTER";
    }
  } else if (bestCat === "FOOTWEAR") {
    const s = ["Sneakers", "CasualShoes", "Sandals"].reduce((a, b) => prob(b) > prob(a) ? b : a);
    if (s === "Sandals") { subCategory = "Sandals"; fabricWeight = "LIGHT_SUMMER"; }
    else if (s === "CasualShoes") {
      subCategory = stats.primary.isNeutral ? "Casual Shoes" : "Sneakers";
      formality = "SMART_CASUAL";
    } else {
      subCategory = "Sneakers";
    }
  } else if (bestCat === "ACCESSORY") {
    subCategory = ["Watch", "Belt", "Sunglasses", "Cap", "Bag", "Tie"].reduce((a, b) => prob(b) > prob(a) ? b : a);
    formality = subCategory === "Tie" ? "FORMAL" : subCategory === "Watch" ? "SMART_CASUAL" : "CASUAL";
  } else if (bestCat === "ETHNIC") {
    subCategory = "Traditional / Occasion"; formality = "SPECIAL_OCCASION";
  } else {
    subCategory = "Dress"; fabricWeight = "LIGHT_SUMMER"; formality = "SMART_CASUAL";
  }

  const hintClean = categoryHint ? String(categoryHint).trim().toUpperCase() : "";
  if (hintClean && hintClean !== "AUTO" && hintClean !== bestCat) {
    bestCat = hintClean;
    const overrides = {
      TOP: "Shirt / Top",
      BOTTOM: "Pants / Jeans",
      OUTERWEAR: "Jacket / Layer",
      FOOTWEAR: "Shoes / Sneakers",
      ACCESSORY: "Accessory",
      ETHNIC: "Ethnic Wear",
      FULL_BODY: "Full Outfit"
    };
    if (overrides[hintClean]) subCategory = overrides[hintClean];
  }

  const topPredictions = FASHION_CLASSES
    .map((label, i) => ({ label, score: Number((p[i] || 0).toFixed(3)) }))
    .sort((a, b) => b.score - a.score)
    .slice(0, 3);

  return { category: bestCat, subCategory, fabricWeight, formality, fit, confidence, topPredictions };
}

async function decodeImageSafe(file) {
  try {
    return await createImageBitmap(file, { imageOrientation: "from-image" });
  } catch (_) {
    return await createImageBitmap(file);
  }
}

export async function analyzeGarmentFile(file, options = {}) {
  const bmp = await decodeImageSafe(file);
  const scale = Math.min(1, 560 / Math.max(bmp.width, bmp.height));
  const src = document.createElement("canvas");
  src.width = Math.max(40, Math.round(bmp.width * scale));
  src.height = Math.max(40, Math.round(bmp.height * scale));
  const ctx = src.getContext("2d");
  ctx.fillStyle = "#FFFFFF";
  ctx.fillRect(0, 0, src.width, src.height);
  ctx.drawImage(bmp, 0, 0, src.width, src.height);
  bmp.close();

  let { cutoutCanvas, stats } = createCleanCutoutAndStats(src);
  const model = await ensureModel();

  if (model) {
    const oriPass = await runSingle(model, cutoutCanvas, stats.wbGain);
    let uprightOut = oriPass;

    if (oriPass.oriProbs && oriPass.classProbs) {
      const { idx: bestOri, conf: bestConf } = argmaxWithConf(oriPass.oriProbs);
      const { idx: topIdx } = argmaxWithConf(oriPass.classProbs);
      const topName = FASHION_CLASSES[topIdx];
      const skipFlip = SKIP_UPSIDE_DOWN_FLIP.has(topName);
      const minConf = TALL_GARMENTS.has(topName) ? 0.46 : 0.54;
      if (!(skipFlip && bestOri === 2) && bestOri !== 0 && bestConf >= minConf) {
        cutoutCanvas = rotateCanvas(cutoutCanvas, (360 - bestOri * 90) % 360);
        stats = createCleanCutoutAndStats(cutoutCanvas, { skipBgRemoval: true }).stats;
        uprightOut = await runSingle(model, cutoutCanvas, stats.wbGain);
      }
    }

    const tta = await runAdaptiveTta(model, cutoutCanvas, uprightOut, stats.wbGain);
    if (tta && tta.garmentProbs) {
      const cls = fuseClassification(tta.garmentProbs, stats, options.categoryHint);

      // Fuse neural pattern head (v5) cleanly — require strong evidence for Checked on bottoms
      let cleanPattern = stats.strongCheckered ? "Checked" : "Solid";
      let patternConfidence = 0.5;
      if (tta.patternProbs) {
        const { idx: pIdx, conf: pConf } = argmaxWithConf(tta.patternProbs);
        patternConfidence = pConf;
        const neuralPattern = PATTERN_CLASSES[pIdx];
        if (neuralPattern === "Solid" && pConf >= 0.34 && !stats.strongCheckered) {
          cleanPattern = "Solid";
        } else if (neuralPattern !== "Solid" && pConf >= 0.58) {
          cleanPattern = neuralPattern;
        }
      }
      if (cleanPattern === "Checked" &&
          ["Denim Jeans", "Trousers", "Shorts", "Dress", "Skirt"].includes(cls.subCategory) &&
          !(patternConfidence >= 0.72 && stats.strongCheckered)) {
        cleanPattern = "Solid";
      }

      // Auto-straighten sideways bottoms even when orientation head confidence was low
      if (cls.category === "BOTTOM" && cutoutCanvas.width > cutoutCanvas.height * 1.18) {
        cutoutCanvas = rotateCanvas(cutoutCanvas, 90);
      }

      // Fuse neural formality head (v5) when confident
      let finalFormality = cls.formality;
      let formalityConfidence = 0.5;
      if (tta.formalityProbs) {
        const { idx: fIdx, conf: fConf } = argmaxWithConf(tta.formalityProbs);
        formalityConfidence = fConf;
        if (fConf >= 0.48) {
          finalFormality = FORMALITY_CLASSES[fIdx];
        }
      }

      const patPrefix = cleanPattern === "Solid" ? "" : `${cleanPattern} `;
      const displayName = `${stats.primary.name} ${patPrefix}${cls.subCategory}`.replace(/\s+/g, " ").trim();
      const styleTags = Array.from(new Set([
        stats.primary.name.toLowerCase(),
        cls.subCategory.toLowerCase(),
        finalFormality.toLowerCase().replace(/_/g, " "),
        ...(cleanPattern !== "Solid" ? [cleanPattern.toLowerCase()] : []),
        ...(stats.primary.isNeutral ? ["versatile neutral"] : [])
      ])).slice(0, 5);

      return {
        name: displayName,
        category: cls.category,
        subCategory: cls.subCategory,
        primaryColor: stats.primary.name,
        primaryColorHex: stats.primary.hex,
        secondaryColors: stats.secondaryColors,
        pattern: cleanPattern,
        patternConfidence: Number(patternConfidence.toFixed(2)),
        fabricWeight: cls.fabricWeight,
        formality: finalFormality,
        formalityConfidence: Number(formalityConfidence.toFixed(2)),
        fit: cls.fit,
        styleTags,
        confidence: Number(cls.confidence.toFixed(2)),
        needsReview: cls.confidence < 0.55,
        topPredictions: cls.topPredictions,
        modelVersion: 5,
        neuralUsed: true,
        dataUrl: cutoutCanvas.toDataURL("image/jpeg", 0.88)
      };
    }
  }

  // Geometric fallback when TFLite WASM is unavailable
  const cat = stats.twoSideBySideBlobs
    ? "FOOTWEAR"
    : (stats.hasSplitLegs || stats.elongation > 1.35 ? "BOTTOM" : "TOP");
  const sub = cat === "FOOTWEAR" ? "Sneakers" : (cat === "BOTTOM" ? "Trousers" : "Casual Shirt");
  const patPrefix = stats.pattern === "Solid" ? "" : `${stats.pattern} `;
  return {
    name: `${stats.primary.name} ${patPrefix}${sub}`.replace(/\s+/g, " ").trim(),
    category: cat,
    subCategory: sub,
    primaryColor: stats.primary.name,
    primaryColorHex: stats.primary.hex,
    secondaryColors: stats.secondaryColors,
    pattern: stats.pattern,
    fabricWeight: "ALL_SEASON",
    formality: "CASUAL",
    fit: "Regular",
    styleTags: [stats.primary.name.toLowerCase(), sub.toLowerCase(), "offline fallback"],
    confidence: 0.35,
    needsReview: true,
    topPredictions: [],
    neuralUsed: false,
    dataUrl: cutoutCanvas.toDataURL("image/jpeg", 0.88)
  };
}
