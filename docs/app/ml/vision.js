/* Exact OnDeviceVisionAnalyzer.kt — Self-hosted TFLite + Cutout + 4-Angle TTA + Neural Fusion */
import { matchClosestColor, FASHION_PALETTE } from "./color.js";

const MODEL_URL = "./models/fitvault_fashion_v4_dyn.tflite";
const FASHION_CLASSES = [
  "TShirt", "PoloShirt", "CasualShirt", "Sweater",
  "Jeans", "Trousers", "Shorts", "Skirt",
  "Jacket", "Hoodie",
  "Sneakers", "CasualShoes", "Sandals",
  "Watch", "Belt", "Sunglasses", "Cap", "Bag", "Tie",
  "KurtaEthnic", "Dress"
];
const CLASS_INDEX = Object.fromEntries(FASHION_CLASSES.map((c, i) => [c, i]));

let modelPromise = null;
let modelStatus = "idle";

export function getMlStatus() { return modelStatus; }

export async function ensureModel() {
  if (modelPromise) return modelPromise;
  modelPromise = (async () => {
    if (!window.tf || !window.tflite) { modelStatus = "fallback"; return null; }
    modelStatus = "loading";
    try {
      if (window.tflite.setWasmPath) window.tflite.setWasmPath("./wasm/");
      const m = await window.tflite.loadTFLiteModel(MODEL_URL);
      modelStatus = "ready";
      return m;
    } catch (e) {
      console.warn("CrinkleML load failed:", e);
      modelStatus = "fallback";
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
  for (let i = 0; i < arr.length; i++) { const e = Math.exp(arr[i] - max); out[i] = e; sum += e; }
  for (let i = 0; i < arr.length; i++) out[i] /= (sum || 1);
  return out;
}

function createCleanCutoutAndStats(srcCanvas) {
  const w = srcCanvas.width, h = srcCanvas.height;
  const ctx = srcCanvas.getContext("2d", { willReadFrequently: true });
  const imgData = ctx.getImageData(0, 0, w, h);
  const d = imgData.data;

  const borderPts = [[2,2],[w-3,2],[2,h-3],[w-3,h-3],[w>>1,2],[w>>1,h-3],[2,h>>1],[w-3,h>>1]];
  let bgR = 0, bgG = 0, bgB = 0;
  for (const [bx, by] of borderPts) { const i = (by * w + bx) * 4; bgR += d[i]; bgG += d[i+1]; bgB += d[i+2]; }
  bgR /= borderPts.length; bgG /= borderPts.length; bgB /= borderPts.length;

  const isBg = new Uint8Array(w * h);
  const queue = new Int32Array(w * h);
  let qHead = 0, qTail = 0;
  const pushBg = (x, y) => {
    if (x < 0 || x >= w || y < 0 || y >= h) return;
    const p = y * w + x;
    if (isBg[p]) return;
    const i = p * 4;
    if (Math.hypot(d[i] - bgR, d[i+1] - bgG, d[i+2] - bgB) < 44) { isBg[p] = 1; queue[qTail++] = p; }
  };
  for (let x = 0; x < w; x++) { pushBg(x, 0); pushBg(x, h - 1); }
  for (let y = 0; y < h; y++) { pushBg(0, y); pushBg(w - 1, y); }
  while (qHead < qTail) {
    const p = queue[qHead++]; const x = p % w, y = (p / w) | 0;
    pushBg(x+1, y); pushBg(x-1, y); pushBg(x, y+1); pushBg(x, y-1);
  }

  let minX = w, minY = h, maxX = 0, maxY = 0, fgCount = 0;
  let rSum = 0, gSum = 0, bSum = 0, colorSamples = 0;
  let leftHalf = 0, rightHalf = 0, centerCol = 0, lowL = 0, lowR = 0, lowGap = 0, edgeDiff = 0;

  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const p = y * w + x, i = p * 4;
      if (isBg[p]) { d[i] = 255; d[i+1] = 255; d[i+2] = 255; d[i+3] = 255; continue; }
      fgCount++;
      if (x < minX) minX = x; if (x > maxX) maxX = x;
      if (y < minY) minY = y; if (y > maxY) maxY = y;
      const r = d[i], g = d[i+1], b = d[i+2];
      if (x > w*0.22 && x < w*0.78 && y > h*0.22 && y < h*0.78) {
        rSum += r; gSum += g; bSum += b; colorSamples++;
        if (x + 2 < w && !isBg[p + 2]) edgeDiff += Math.abs(r-d[i+8]) + Math.abs(g-d[i+9]) + Math.abs(b-d[i+10]);
      }
      if (x < w*0.45) leftHalf++; else if (x > w*0.55) rightHalf++; else centerCol++;
      if (y > h*0.55) { if (x < w*0.45) lowL++; else if (x > w*0.55) lowR++; else lowGap++; }
    }
  }
  ctx.putImageData(imgData, 0, 0);

  let outCanvas = srcCanvas;
  if (fgCount > w*h*0.03 && maxX > minX && maxY > minY) {
    const pad = 12, cx0 = Math.max(0, minX - pad), cy0 = Math.max(0, minY - pad);
    const cw = Math.min(w - cx0, maxX - minX + 1 + pad*2), ch = Math.min(h - cy0, maxY - minY + 1 + pad*2);
    outCanvas = document.createElement("canvas");
    outCanvas.width = cw; outCanvas.height = ch;
    const octx = outCanvas.getContext("2d");
    octx.fillStyle = "#FFFFFF"; octx.fillRect(0, 0, cw, ch);
    octx.drawImage(srcCanvas, cx0, cy0, cw, ch, 0, 0, cw, ch);
  }

  const boxW = Math.max(1, maxX - minX + 1), boxH = Math.max(1, maxY - minY + 1);
  const elongation = boxH / boxW, fillRatio = fgCount / Math.max(1, boxW * boxH);
  const twoSideBySideBlobs = leftHalf > fgCount*0.25 && rightHalf > fgCount*0.25 && centerCol < fgCount*0.08;
  const hasSplitLegs = !twoSideBySideBlobs && lowL > fgCount*0.14 && lowR > fgCount*0.14 && lowGap < (lowL+lowR)*0.25 && elongation > 1.15;
  const isCheckedPattern = colorSamples > 20 && (edgeDiff / colorSamples) > 42;
  const primary = colorSamples > 0 ? matchClosestColor(rSum/colorSamples, gSum/colorSamples, bSum/colorSamples) : FASHION_PALETTE[5];

  return { cutoutCanvas: outCanvas, stats: { elongation, fillRatio, hasSplitLegs, twoSideBySideBlobs, isCheckedPattern, primary, pattern: isCheckedPattern ? "Checked" : "Solid" } };
}

function rotateCanvas(src, deg) {
  if (!deg || deg % 360 === 0) return src;
  const swap = deg % 180 !== 0;
  const c = document.createElement("canvas");
  c.width = swap ? src.height : src.width; c.height = swap ? src.width : src.height;
  const ctx = c.getContext("2d");
  ctx.fillStyle = "#FFFFFF"; ctx.fillRect(0, 0, c.width, c.height);
  ctx.translate(c.width/2, c.height/2); ctx.rotate((deg * Math.PI) / 180);
  ctx.drawImage(src, -src.width/2, -src.height/2);
  return c;
}

function runSingle(model, canvas) {
  return window.tf.tidy(() => {
    const lb = document.createElement("canvas"); lb.width = 224; lb.height = 224;
    const lctx = lb.getContext("2d");
    lctx.fillStyle = "#FFFFFF"; lctx.fillRect(0, 0, 224, 224);
    const scale = Math.min((224*0.92)/canvas.width, (224*0.92)/canvas.height);
    const dw = Math.max(8, Math.round(canvas.width*scale)), dh = Math.max(8, Math.round(canvas.height*scale));
    lctx.drawImage(canvas, Math.round((224-dw)/2), Math.round((224-dh)/2), dw, dh);
    const input = window.tf.browser.fromPixels(lb).toFloat().expandDims(0);
    const rawOut = model.predict(input);
    const tensors = Array.isArray(rawOut) ? rawOut : (rawOut.dataSync ? [rawOut] : Object.values(rawOut));
    let classProbs = null, oriProbs = null;
    for (const t of tensors) {
      const data = t.dataSync();
      if (t.size === FASHION_CLASSES.length) classProbs = softmax(data);
      else if (t.size === 4) oriProbs = softmax(data);
    }
    return { classProbs, oriProbs };
  });
}

function runNeuralTta(model, canvas) {
  const n = FASHION_CLASSES.length, sum = new Float32Array(n), max = new Float32Array(n);
  let wSum = 0;
  for (const ang of [0, 90, 180, 270]) {
    const { classProbs } = runSingle(model, rotateCanvas(canvas, ang));
    if (!classProbs) continue;
    const w = ang === 0 ? 1.35 : 0.88; wSum += w;
    for (let j = 0; j < n; j++) { sum[j] += classProbs[j]*w; if (classProbs[j] > max[j]) max[j] = classProbs[j]; }
  }
  if (!wSum) return null;
  return Float32Array.from({ length: n }, (_, j) => 0.72*(sum[j]/wSum) + 0.28*max[j]);
}

function fuseClassification(probs, stats) {
  const p = Float32Array.from(probs), idx = (n) => CLASS_INDEX[n] ?? 0, prob = (n) => p[idx(n)] || 0;
  if (stats.elongation < 1.95 && stats.fillRatio > 0.30) { p[idx("Tie")] = 0; p[idx("Belt")] = 0; }
  if (stats.hasSplitLegs && (prob("Sandals") + prob("CasualShoes") + prob("Sneakers")) < 0.35) {
    if (stats.elongation < 1.24 && prob("Shorts") >= 0.08) p[idx("Shorts")] += 0.50;
    else if (prob("Jeans") + prob("Trousers") + prob("Shorts") >= 0.14) {
      const jP = prob("Jeans"), tP = prob("Trousers"), den = Math.max(0.01, jP + tP);
      p[idx("Jeans")] += 0.65 * ((jP+0.01)/(den+0.02));
      p[idx("Trousers")] += 0.65 * ((tP+0.01)/(den+0.02));
    }
  }
  if (stats.twoSideBySideBlobs && !stats.hasSplitLegs) {
    p[idx("Sandals")] *= 1.35; p[idx("CasualShoes")] *= 1.35; p[idx("Sneakers")] *= 1.35;
  }
  if (stats.isCheckedPattern && !stats.hasSplitLegs && !stats.twoSideBySideBlobs && stats.elongation < 1.38 && (prob("Jeans")+prob("Trousers")) < 0.35 && prob("Skirt") < 0.65) {
    p[idx("Cap")] *= 0.20; p[idx("Skirt")] *= 0.35; p[idx("CasualShirt")] += 0.30;
  }
  const updatedTop = prob("TShirt") + prob("PoloShirt") + prob("CasualShirt") + prob("Sweater");
  const kurta = prob("KurtaEthnic");
  const suppressSkirt = stats.isCheckedPattern && !stats.hasSplitLegs && prob("Skirt") < 0.65 && updatedTop > 0.12;
  const scores = {
    TOP: updatedTop + (stats.elongation < 1.28 && kurta < 0.65 ? kurta*0.5 : 0),
    BOTTOM: prob("Jeans") + prob("Trousers") + prob("Shorts") + (suppressSkirt ? 0 : prob("Skirt")),
    OUTERWEAR: prob("Jacket") + prob("Hoodie"),
    FOOTWEAR: prob("Sneakers") + prob("CasualShoes") + prob("Sandals"),
    ACCESSORY: prob("Watch") + prob("Belt") + prob("Sunglasses") + prob("Cap") + prob("Bag") + prob("Tie"),
    ETHNIC: (stats.elongation >= 1.28 || kurta >= 0.65) ? kurta : kurta*0.45,
    FULL_BODY: prob("Dress")
  };
  let bestCat = "TOP", bestVal = -1;
  for (const [k, v] of Object.entries(scores)) if (v > bestVal) { bestVal = v; bestCat = k; }

  let subCategory = "Casual Shirt", fabricWeight = "ALL_SEASON", formality = "CASUAL";
  if (bestCat === "TOP") {
    const s = ["TShirt", "PoloShirt", "CasualShirt", "Sweater"].reduce((a, b) => prob(b) > prob(a) ? b : a);
    if (s === "PoloShirt") { subCategory = "Polo Shirt"; fabricWeight = "LIGHT_SUMMER"; formality = "SMART_CASUAL"; }
    else if (s === "CasualShirt") { subCategory = "Casual Shirt"; formality = "COLLEGE_DAILY"; }
    else if (s === "Sweater") { subCategory = "Sweater"; fabricWeight = "HEAVY_WINTER"; formality = "SMART_CASUAL"; }
    else { subCategory = "T-Shirt"; fabricWeight = "LIGHT_SUMMER"; }
  } else if (bestCat === "BOTTOM") {
    const s = (suppressSkirt ? ["Jeans", "Trousers", "Shorts"] : ["Jeans", "Trousers", "Shorts", "Skirt"]).reduce((a, b) => prob(b) > prob(a) ? b : a);
    if (s === "Jeans") { subCategory = "Denim Jeans"; formality = "COLLEGE_DAILY"; }
    else if (s === "Shorts") { subCategory = "Shorts"; fabricWeight = "LIGHT_SUMMER"; }
    else if (s === "Skirt") { subCategory = "Skirt"; fabricWeight = "LIGHT_SUMMER"; formality = "SMART_CASUAL"; }
    else { subCategory = "Trousers"; formality = "SMART_CASUAL"; }
  } else if (bestCat === "OUTERWEAR") {
    subCategory = prob("Hoodie") > prob("Jacket") ? "Hoodie" : "Jacket"; fabricWeight = "HEAVY_WINTER";
  } else if (bestCat === "FOOTWEAR") {
    const s = ["Sneakers", "CasualShoes", "Sandals"].reduce((a, b) => prob(b) > prob(a) ? b : a);
    subCategory = s === "Sandals" ? "Sandals" : (s === "CasualShoes" && stats.primary.isNeutral ? "Casual Shoes" : "Sneakers");
    if (s === "Sandals") fabricWeight = "LIGHT_SUMMER";
    if (s === "CasualShoes") formality = "SMART_CASUAL";
  } else if (bestCat === "ACCESSORY") {
    subCategory = ["Watch", "Belt", "Sunglasses", "Cap", "Bag", "Tie"].reduce((a, b) => prob(b) > prob(a) ? b : a);
    formality = subCategory === "Tie" ? "FORMAL" : subCategory === "Watch" ? "SMART_CASUAL" : "CASUAL";
  } else if (bestCat === "ETHNIC") {
    subCategory = "Kurta / Ethnic"; formality = "FESTIVE_ETHNIC";
  } else {
    subCategory = "Dress"; fabricWeight = "LIGHT_SUMMER"; formality = "SMART_CASUAL";
  }
  return { category: bestCat, subCategory, fabricWeight, formality };
}

export async function analyzeGarmentFile(file) {
  const bmp = await createImageBitmap(file, { imageOrientation: "from-image" });
  const scale = Math.min(1, 560 / Math.max(bmp.width, bmp.height));
  const src = document.createElement("canvas");
  src.width = Math.max(40, Math.round(bmp.width * scale));
  src.height = Math.max(40, Math.round(bmp.height * scale));
  const ctx = src.getContext("2d");
  ctx.fillStyle = "#FFFFFF"; ctx.fillRect(0, 0, src.width, src.height);
  ctx.drawImage(bmp, 0, 0, src.width, src.height);
  bmp.close();

  let { cutoutCanvas, stats } = createCleanCutoutAndStats(src);
  const model = await ensureModel();
  if (model) {
    const oriPass = runSingle(model, cutoutCanvas);
    if (oriPass.oriProbs && oriPass.classProbs) {
      let bestOri = 0, bestConf = 0, topIdx = 0;
      for (let i = 0; i < 4; i++) if (oriPass.oriProbs[i] > bestConf) { bestConf = oriPass.oriProbs[i]; bestOri = i; }
      for (let i = 1; i < oriPass.classProbs.length; i++) if (oriPass.classProbs[i] > oriPass.classProbs[topIdx]) topIdx = i;
      const skipFlip = ["Sandals","CasualShoes","Sneakers","Watch","Belt","Sunglasses","Cap"].includes(FASHION_CLASSES[topIdx]);
      if (!(skipFlip && bestOri === 2) && bestOri !== 0 && bestConf >= 0.50) {
        cutoutCanvas = rotateCanvas(cutoutCanvas, (360 - bestOri * 90) % 360);
        stats = createCleanCutoutAndStats(cutoutCanvas).stats;
      }
    }
    const probs = runNeuralTta(model, cutoutCanvas);
    if (probs) {
      const cls = fuseClassification(probs, stats);
      return {
        name: `${stats.primary.name} ${cls.subCategory}`,
        ...cls,
        primaryColor: stats.primary.name,
        primaryColorHex: stats.primary.hex,
        pattern: stats.pattern,
        neuralUsed: true,
        dataUrl: cutoutCanvas.toDataURL("image/jpeg", 0.88)
      };
    }
  }
  const cat = stats.twoSideBySideBlobs ? "FOOTWEAR" : (stats.hasSplitLegs || stats.elongation > 1.35 ? "BOTTOM" : "TOP");
  const sub = cat === "FOOTWEAR" ? "Sneakers" : (cat === "BOTTOM" ? "Trousers" : "Casual Shirt");
  return {
    name: `${stats.primary.name} ${sub}`, category: cat, subCategory: sub,
    primaryColor: stats.primary.name, primaryColorHex: stats.primary.hex,
    pattern: stats.pattern, fabricWeight: "ALL_SEASON", formality: "CASUAL",
    neuralUsed: false, dataUrl: cutoutCanvas.toDataURL("image/jpeg", 0.88)
  };
}
