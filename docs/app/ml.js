/* Crinkle On-Device ML Engine — Exact fitvault_fashion_v4_dyn.tflite + Cutout + 4-Angle TTA + CIE Lab */
window.CrinkleML = (() => {
  "use strict";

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

  const FASHION_PALETTE = [
    { name: "Black", hex: "#171717", r: 23, g: 23, b: 23, isNeutral: true },
    { name: "Charcoal", hex: "#374151", r: 55, g: 65, b: 81, isNeutral: true },
    { name: "Grey", hex: "#7C828D", r: 124, g: 130, b: 141, isNeutral: true },
    { name: "Light Grey", hex: "#C2C7D0", r: 194, g: 199, b: 208, isNeutral: true },
    { name: "White", hex: "#F4F4F5", r: 244, g: 244, b: 245, isNeutral: true },
    { name: "Off-White", hex: "#EFECE4", r: 239, g: 236, b: 228, isNeutral: true },
    { name: "Cream", hex: "#EDE2CA", r: 237, g: 226, b: 202, isNeutral: true },
    { name: "Beige", hex: "#D2B996", r: 210, g: 185, b: 150, isNeutral: true },
    { name: "Khaki", hex: "#B59D72", r: 181, g: 157, b: 114, isNeutral: true },
    { name: "Tan", hex: "#BA8759", r: 186, g: 135, b: 89, isNeutral: false },
    { name: "Brown", hex: "#6F4934", r: 111, g: 73, b: 52, isNeutral: false },
    { name: "Espresso", hex: "#3E2723", r: 62, g: 39, b: 35, isNeutral: true },
    { name: "Navy", hex: "#1D3256", r: 29, g: 50, b: 86, isNeutral: true },
    { name: "Denim Blue", hex: "#3B6091", r: 59, g: 96, b: 145, isNeutral: true },
    { name: "Cobalt Blue", hex: "#2563EB", r: 37, g: 99, b: 235, isNeutral: false },
    { name: "Sky Blue", hex: "#7AB4EA", r: 122, g: 180, b: 234, isNeutral: false },
    { name: "Teal", hex: "#0F766E", r: 15, g: 118, b: 110, isNeutral: false },
    { name: "Olive", hex: "#556B2F", r: 85, g: 107, b: 47, isNeutral: false },
    { name: "Sage", hex: "#8C9C79", r: 140, g: 156, b: 121, isNeutral: false },
    { name: "Forest Green", hex: "#1F4E2D", r: 31, g: 78, b: 45, isNeutral: false },
    { name: "Green", hex: "#2D7A43", r: 45, g: 122, b: 67, isNeutral: false },
    { name: "Mint", hex: "#89CAA4", r: 137, g: 202, b: 164, isNeutral: false },
    { name: "Burgundy", hex: "#6D1B2D", r: 109, g: 27, b: 45, isNeutral: false },
    { name: "Maroon", hex: "#7E2024", r: 126, g: 32, b: 36, isNeutral: false },
    { name: "Red", hex: "#C82829", r: 200, g: 40, b: 41, isNeutral: false },
    { name: "Terracotta", hex: "#B85335", r: 184, g: 83, b: 53, isNeutral: false },
    { name: "Rust", hex: "#A34224", r: 163, g: 66, b: 36, isNeutral: false },
    { name: "Coral", hex: "#EB6A77", r: 235, g: 106, b: 119, isNeutral: false },
    { name: "Mustard", hex: "#C78C1C", r: 199, g: 140, b: 28, isNeutral: false },
    { name: "Yellow", hex: "#EAC034", r: 234, g: 192, b: 52, isNeutral: false },
    { name: "Orange", hex: "#DF6B27", r: 223, g: 107, b: 39, isNeutral: false },
    { name: "Pink", hex: "#DC7CA4", r: 220, g: 124, b: 164, isNeutral: false },
    { name: "Lavender", hex: "#B39EE3", r: 179, g: 158, b: 227, isNeutral: false },
    { name: "Purple", hex: "#6B3FA0", r: 107, g: 63, b: 160, isNeutral: false }
  ];

  function rgbToLab(r, g, b) {
    let sr = r / 255, sg = g / 255, sb = b / 255;
    sr = sr > 0.04045 ? Math.pow((sr + 0.055) / 1.055, 2.4) : sr / 12.92;
    sg = sg > 0.04045 ? Math.pow((sg + 0.055) / 1.055, 2.4) : sg / 12.92;
    sb = sb > 0.04045 ? Math.pow((sb + 0.055) / 1.055, 2.4) : sb / 12.92;
    const x = (sr * 0.4124 + sg * 0.3576 + sb * 0.1805) / 0.95047;
    const y = (sr * 0.2126 + sg * 0.7152 + sb * 0.0722) / 1.0;
    const z = (sr * 0.0193 + sg * 0.1192 + sb * 0.9505) / 1.08883;
    const f = (t) => (t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116);
    const fx = f(x), fy = f(y), fz = f(z);
    return { l: 116 * fy - 16, a: 500 * (fx - fy), b: 200 * (fy - fz) };
  }

  FASHION_PALETTE.forEach((c) => { c.lab = rgbToLab(c.r, c.g, c.b); });

  function matchClosestColor(r, g, b) {
    const lab = rgbToLab(r, g, b);
    let best = FASHION_PALETTE[0], bestDist = Infinity;
    for (const c of FASHION_PALETTE) {
      const dl = lab.l - c.lab.l, da = lab.a - c.lab.a, db = lab.b - c.lab.b;
      const dist = dl * dl + da * da + db * db;
      if (dist < bestDist) { bestDist = dist; best = c; }
    }
    return best;
  }

  function softmax(arr) {
    let max = -Infinity;
    for (let i = 0; i < arr.length; i++) if (arr[i] > max) max = arr[i];
    const exps = new Float32Array(arr.length);
    let sum = 0;
    for (let i = 0; i < arr.length; i++) {
      const e = Math.exp(arr[i] - max);
      exps[i] = e;
      sum += e;
    }
    for (let i = 0; i < arr.length; i++) exps[i] /= (sum || 1);
    return exps;
  }

  let tfliteModelPromise = null;
  let modelStatus = "idle";

  async function ensureModel() {
    if (tfliteModelPromise) return tfliteModelPromise;
    tfliteModelPromise = (async () => {
      if (!window.tf || !window.tflite) {
        modelStatus = "fallback";
        return null;
      }
      modelStatus = "loading";
      try {
        if (window.tflite.setWasmPath) {
          window.tflite.setWasmPath("https://cdn.jsdelivr.net/npm/@tensorflow/tfjs-tflite@0.0.1-alpha.10/wasm/");
        }
        const m = await window.tflite.loadTFLiteModel(MODEL_URL);
        modelStatus = "ready";
        return m;
      } catch (err) {
        console.warn("CrinkleML TFLite load failed:", err);
        modelStatus = "fallback";
        return null;
      }
    })();
    return tfliteModelPromise;
  }

  function getStatus() { return modelStatus; }

  /* Flood-fill background removal from image borders onto pure #FFFFFF + tight crop */
  function createCleanCutoutAndStats(srcCanvas) {
    const w = srcCanvas.width, h = srcCanvas.height;
    const ctx = srcCanvas.getContext("2d", { willReadFrequently: true });
    const imgData = ctx.getImageData(0, 0, w, h);
    const d = imgData.data;

    // Sample 4 corners + border midpoints to determine background color
    const borderPts = [[2, 2], [w - 3, 2], [2, h - 3], [w - 3, h - 3], [w >> 1, 2], [w >> 1, h - 3], [2, h >> 1], [w - 3, h >> 1]];
    let bgR = 0, bgG = 0, bgB = 0;
    for (const [bx, by] of borderPts) {
      const idx = (by * w + bx) * 4;
      bgR += d[idx]; bgG += d[idx + 1]; bgB += d[idx + 2];
    }
    bgR /= borderPts.length; bgG /= borderPts.length; bgB /= borderPts.length;

    // BFS flood-fill from edges to mark connected background pixels
    const isBg = new Uint8Array(w * h);
    const queue = new Int32Array(w * h);
    let qHead = 0, qTail = 0;
    const pushIfBg = (x, y) => {
      if (x < 0 || x >= w || y < 0 || y >= h) return;
      const p = y * w + x;
      if (isBg[p]) return;
      const i = p * 4;
      const dist = Math.hypot(d[i] - bgR, d[i + 1] - bgG, d[i + 2] - bgB);
      if (dist < 44) {
        isBg[p] = 1;
        queue[qTail++] = p;
      }
    };

    for (let x = 0; x < w; x++) { pushIfBg(x, 0); pushIfBg(x, h - 1); }
    for (let y = 0; y < h; y++) { pushIfBg(0, y); pushIfBg(w - 1, y); }
    while (qHead < qTail) {
      const p = queue[qHead++];
      const x = p % w, y = (p / w) | 0;
      pushIfBg(x + 1, y); pushIfBg(x - 1, y);
      pushIfBg(x, y + 1); pushIfBg(x, y - 1);
    }

    // Paint background pure white & compute tight foreground bounding box + Lab color stats
    let minX = w, minY = h, maxX = 0, maxY = 0, fgCount = 0;
    let rSum = 0, gSum = 0, bSum = 0, colorSamples = 0;
    let leftHalfFg = 0, rightHalfFg = 0, centerColFg = 0;
    let lowerLeft = 0, lowerRight = 0, lowerGap = 0;
    let edgeDiffSum = 0;

    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const p = y * w + x;
        const i = p * 4;
        if (isBg[p]) {
          d[i] = 255; d[i + 1] = 255; d[i + 2] = 255; d[i + 3] = 255;
        } else {
          fgCount++;
          if (x < minX) minX = x;
          if (x > maxX) maxX = x;
          if (y < minY) minY = y;
          if (y > maxY) maxY = y;

          const r = d[i], g = d[i + 1], b = d[i + 2];
          if (x > w * 0.22 && x < w * 0.78 && y > h * 0.22 && y < h * 0.78) {
            rSum += r; gSum += g; bSum += b; colorSamples++;
            if (x + 2 < w && !isBg[p + 2]) {
              const j = i + 8;
              edgeDiffSum += Math.abs(r - d[j]) + Math.abs(g - d[j + 1]) + Math.abs(b - d[j + 2]);
            }
          }
          if (x < w * 0.45) leftHalfFg++;
          else if (x > w * 0.55) rightHalfFg++;
          else centerColFg++;

          if (y > h * 0.55) {
            if (x < w * 0.45) lowerLeft++;
            else if (x > w * 0.55) lowerRight++;
            else lowerGap++;
          }
        }
      }
    }
    ctx.putImageData(imgData, 0, 0);

    // Tight crop onto clean white canvas with 12px padding (matching ImageStorageManager)
    let outCanvas = srcCanvas;
    if (fgCount > (w * h) * 0.03 && maxX > minX && maxY > minY) {
      const pad = 12;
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

    const boxW = Math.max(1, maxX - minX + 1);
    const boxH = Math.max(1, maxY - minY + 1);
    const elongation = boxH / boxW;
    const fillRatio = fgCount / Math.max(1, boxW * boxH);
    const twoSideBySideBlobs = leftHalfFg > fgCount * 0.25 && rightHalfFg > fgCount * 0.25 && centerColFg < fgCount * 0.08;
    const hasSplitLegs = !twoSideBySideBlobs && lowerLeft > fgCount * 0.14 && lowerRight > fgCount * 0.14 && lowerGap < (lowerLeft + lowerRight) * 0.25 && elongation > 1.15;
    const isCheckedPattern = colorSamples > 20 && (edgeDiffSum / colorSamples) > 42;
    const primary = colorSamples > 0 ? matchClosestColor(rSum / colorSamples, gSum / colorSamples, bSum / colorSamples) : FASHION_PALETTE[5];

    return {
      cutoutCanvas: outCanvas,
      stats: { elongation, fillRatio, hasSplitLegs, twoSideBySideBlobs, isCheckedPattern, primary, pattern: isCheckedPattern ? "Checked" : "Solid" }
    };
  }

  function rotateCanvas(src, deg) {
    if (!deg || deg % 360 === 0) return src;
    const rad = (deg * Math.PI) / 180;
    const swap = deg % 180 !== 0;
    const c = document.createElement("canvas");
    c.width = swap ? src.height : src.width;
    c.height = swap ? src.width : src.height;
    const ctx = c.getContext("2d");
    ctx.fillStyle = "#FFFFFF";
    ctx.fillRect(0, 0, c.width, c.height);
    ctx.translate(c.width / 2, c.height / 2);
    ctx.rotate(rad);
    ctx.drawImage(src, -src.width / 2, -src.height / 2);
    return c;
  }

  function runTFLiteSingle(model, canvas) {
    return window.tf.tidy(() => {
      const letterbox = document.createElement("canvas");
      letterbox.width = 224;
      letterbox.height = 224;
      const lctx = letterbox.getContext("2d");
      lctx.fillStyle = "#FFFFFF";
      lctx.fillRect(0, 0, 224, 224);
      const scale = Math.min((224 * 0.92) / canvas.width, (224 * 0.92) / canvas.height);
      const dw = Math.max(8, Math.round(canvas.width * scale));
      const dh = Math.max(8, Math.round(canvas.height * scale));
      lctx.drawImage(canvas, Math.round((224 - dw) / 2), Math.round((224 - dh) / 2), dw, dh);

      const input = window.tf.browser.fromPixels(letterbox).toFloat().expandDims(0);
      const rawOut = model.predict(input);
      const tensors = Array.isArray(rawOut) ? rawOut : (rawOut.dataSync ? [rawOut] : Object.values(rawOut));

      let classProbs = null, oriProbs = null;
      for (const t of tensors) {
        const len = t.size;
        const data = t.dataSync();
        if (len === FASHION_CLASSES.length) classProbs = softmax(data);
        else if (len === 4) oriProbs = softmax(data);
      }
      return { classProbs, oriProbs };
    });
  }

  // Exact 4-angle TTA matching runFashionNeuralTta in OnDeviceVisionAnalyzer.kt
  function runFashionNeuralTta(model, canvas) {
    const nClasses = FASHION_CLASSES.length;
    const sumProbs = new Float32Array(nClasses);
    const maxProbs = new Float32Array(nClasses);
    const angles = [0, 90, 180, 270];
    let weightSum = 0;

    for (const angle of angles) {
      const rot = rotateCanvas(canvas, angle);
      const { classProbs } = runTFLiteSingle(model, rot);
      if (!classProbs) continue;
      const w = angle === 0 ? 1.35 : 0.88;
      weightSum += w;
      for (let j = 0; j < nClasses; j++) {
        sumProbs[j] += classProbs[j] * w;
        if (classProbs[j] > maxProbs[j]) maxProbs[j] = classProbs[j];
      }
    }
    if (weightSum === 0) return null;
    const out = new Float32Array(nClasses);
    for (let j = 0; j < nClasses; j++) {
      out[j] = 0.72 * (sumProbs[j] / weightSum) + 0.28 * maxProbs[j];
    }
    return out;
  }

  function classifyGarmentWithNeuralFusion(probs, stats) {
    const p = Float32Array.from(probs);
    const idx = (n) => CLASS_INDEX[n] ?? 0;
    const prob = (n) => p[idx(n)] || 0;

    if (stats.elongation < 1.95 && stats.fillRatio > 0.30) {
      p[idx("Tie")] = 0; p[idx("Belt")] = 0;
    }
    const rawFootwear = prob("Sandals") + prob("CasualShoes") + prob("Sneakers");
    if (stats.hasSplitLegs && rawFootwear < 0.35) {
      if (stats.elongation < 1.24 && prob("Shorts") >= 0.08 && prob("Shorts") >= prob("Jeans") * 0.4) {
        p[idx("Shorts")] += 0.50;
      } else if (prob("Jeans") + prob("Trousers") + prob("Shorts") >= 0.14) {
        const jP = prob("Jeans"), tP = prob("Trousers"), denom = Math.max(0.01, jP + tP);
        p[idx("Jeans")] += 0.65 * ((jP + 0.01) / (denom + 0.02));
        p[idx("Trousers")] += 0.65 * ((tP + 0.01) / (denom + 0.02));
      }
    }
    if (stats.twoSideBySideBlobs && !stats.hasSplitLegs) {
      p[idx("Sandals")] *= 1.35; p[idx("CasualShoes")] *= 1.35; p[idx("Sneakers")] *= 1.35;
    }
    const rawBottom = prob("Jeans") + prob("Trousers"), rawSkirt = prob("Skirt");
    if (stats.isCheckedPattern && !stats.hasSplitLegs && !stats.twoSideBySideBlobs && stats.elongation < 1.38 && rawBottom < 0.35 && rawSkirt < 0.65) {
      p[idx("Cap")] *= 0.20; p[idx("Skirt")] *= 0.35; p[idx("CasualShirt")] += 0.30;
    }
    if (stats.elongation >= 1.24 && prob("Jeans") >= 0.36 && prob("CasualShirt") < 0.15) p[idx("Jeans")] += 0.15;

    const updatedTop = prob("TShirt") + prob("PoloShirt") + prob("CasualShirt") + prob("Sweater");
    const kurtaScore = prob("KurtaEthnic");
    const topScore = updatedTop + (stats.elongation < 1.28 && kurtaScore < 0.65 ? kurtaScore * 0.50 : 0);
    const suppressPlaidSkirt = stats.isCheckedPattern && !stats.hasSplitLegs && rawSkirt < 0.65 && updatedTop > 0.12;
    const bottomScore = prob("Jeans") + prob("Trousers") + prob("Shorts") + (suppressPlaidSkirt ? 0 : prob("Skirt"));
    const outerScore = prob("Jacket") + prob("Hoodie");
    const footScore = prob("Sneakers") + prob("CasualShoes") + prob("Sandals");
    const accScore = prob("Watch") + prob("Belt") + prob("Sunglasses") + prob("Cap") + prob("Bag") + prob("Tie");
    const ethnicScore = (stats.elongation >= 1.28 || kurtaScore >= 0.65) ? kurtaScore : kurtaScore * 0.45;
    const fullScore = prob("Dress");

    const scores = { TOP: topScore, BOTTOM: bottomScore, OUTERWEAR: outerScore, FOOTWEAR: footScore, ACCESSORY: accScore, ETHNIC: ethnicScore, FULL_BODY: fullScore };
    let bestCat = "TOP", bestVal = -1;
    for (const [k, v] of Object.entries(scores)) { if (v > bestVal) { bestVal = v; bestCat = k; } }

    let subCat = "Casual Shirt", weight = "ALL_SEASON", formality = "CASUAL", fit = "Regular";
    if (bestCat === "TOP") {
      const topSub = ["TShirt", "PoloShirt", "CasualShirt", "Sweater"].reduce((a, b) => prob(b) > prob(a) ? b : a);
      if (topSub === "PoloShirt") { subCat = "Polo Shirt"; weight = "LIGHT_SUMMER"; formality = "SMART_CASUAL"; }
      else if (topSub === "CasualShirt") { subCat = "Casual Shirt"; formality = "COLLEGE_DAILY"; }
      else if (topSub === "Sweater") { subCat = "Sweater"; weight = "HEAVY_WINTER"; formality = "SMART_CASUAL"; }
      else { subCat = "T-Shirt"; weight = "LIGHT_SUMMER"; formality = "CASUAL"; }
    } else if (bestCat === "BOTTOM") {
      const cands = suppressPlaidSkirt ? ["Jeans", "Trousers", "Shorts"] : ["Jeans", "Trousers", "Shorts", "Skirt"];
      const botSub = cands.reduce((a, b) => prob(b) > prob(a) ? b : a);
      if (botSub === "Jeans") { subCat = "Denim Jeans"; formality = "COLLEGE_DAILY"; }
      else if (botSub === "Shorts") { subCat = "Shorts"; weight = "LIGHT_SUMMER"; formality = "CASUAL"; }
      else if (botSub === "Skirt") { subCat = "Skirt"; weight = "LIGHT_SUMMER"; formality = "SMART_CASUAL"; }
      else { subCat = "Trousers"; formality = "SMART_CASUAL"; }
    } else if (bestCat === "OUTERWEAR") {
      if (prob("Hoodie") > prob("Jacket")) { subCat = "Hoodie"; weight = "HEAVY_WINTER"; formality = "CASUAL"; fit = "Relaxed"; }
      else { subCat = "Jacket"; weight = "HEAVY_WINTER"; formality = "CASUAL"; }
    } else if (bestCat === "FOOTWEAR") {
      const footSub = ["Sneakers", "CasualShoes", "Sandals"].reduce((a, b) => prob(b) > prob(a) ? b : a);
      if (footSub === "Sandals") { subCat = "Sandals"; weight = "LIGHT_SUMMER"; formality = "CASUAL"; }
      else if (footSub === "CasualShoes") { subCat = stats.primary.isNeutral ? "Casual Shoes" : "Sneakers"; formality = "SMART_CASUAL"; }
      else { subCat = "Sneakers"; formality = "CASUAL"; }
    } else if (bestCat === "ACCESSORY") {
      subCat = ["Watch", "Belt", "Sunglasses", "Cap", "Bag", "Tie"].reduce((a, b) => prob(b) > prob(a) ? b : a);
      formality = subCat === "Tie" ? "FORMAL" : subCat === "Watch" ? "SMART_CASUAL" : "CASUAL";
    } else if (bestCat === "ETHNIC") {
      subCat = "Kurta / Ethnic"; formality = "FESTIVE_ETHNIC";
    } else {
      subCat = "Dress"; weight = "LIGHT_SUMMER"; formality = "SMART_CASUAL";
    }
    return { category: bestCat, subCategory: subCat, fabricWeight: weight, formality, fit };
  }

  async function analyzeGarmentFile(file) {
    const bmp = await createImageBitmap(file, { imageOrientation: "from-image" });
    const maxDim = 560;
    const scale = Math.min(1, maxDim / Math.max(bmp.width, bmp.height));
    const w = Math.max(40, Math.round(bmp.width * scale));
    const h = Math.max(40, Math.round(bmp.height * scale));
    const srcCanvas = document.createElement("canvas");
    srcCanvas.width = w; srcCanvas.height = h;
    const ctx = srcCanvas.getContext("2d");
    ctx.fillStyle = "#FFFFFF";
    ctx.fillRect(0, 0, w, h);
    ctx.drawImage(bmp, 0, 0, w, h);
    bmp.close();

    // Step 1: Cut out border background onto pure white & tight-crop
    let { cutoutCanvas, stats } = createCleanCutoutAndStats(srcCanvas);
    const model = await ensureModel();

    if (model) {
      // Step 2: Orientation prediction on clean cutout
      const oriPass = runTFLiteSingle(model, cutoutCanvas);
      if (oriPass.oriProbs && oriPass.classProbs) {
        let bestOri = 0, bestConf = 0;
        for (let i = 0; i < 4; i++) if (oriPass.oriProbs[i] > bestConf) { bestConf = oriPass.oriProbs[i]; bestOri = i; }
        let topIdx = 0;
        for (let i = 1; i < oriPass.classProbs.length; i++) if (oriPass.classProbs[i] > oriPass.classProbs[topIdx]) topIdx = i;
        const topName = FASHION_CLASSES[topIdx];
        const skipFlip = ["Sandals", "CasualShoes", "Sneakers", "Watch", "Belt", "Sunglasses", "Cap"].includes(topName);
        if (!(skipFlip && bestOri === 2) && bestOri !== 0 && bestConf >= 0.50) {
          cutoutCanvas = rotateCanvas(cutoutCanvas, (360 - bestOri * 90) % 360);
          stats = createCleanCutoutAndStats(cutoutCanvas).stats;
        }
      }

      // Step 3: 4-angle TTA neural classification
      const ttaProbs = runFashionNeuralTta(model, cutoutCanvas);
      if (ttaProbs) {
        const cls = classifyGarmentWithNeuralFusion(ttaProbs, stats);
        return {
          name: `${stats.primary.name} ${cls.subCategory}`,
          category: cls.category,
          subCategory: cls.subCategory,
          primaryColor: stats.primary.name,
          primaryColorHex: stats.primary.hex,
          pattern: stats.pattern,
          fabricWeight: cls.fabricWeight,
          formality: cls.formality,
          fit: cls.fit,
          neuralUsed: true,
          dataUrl: cutoutCanvas.toDataURL("image/jpeg", 0.88)
        };
      }
    }

    // Fallback if TFLite WASM couldn't initialize
    let cat = "TOP", sub = "Casual Shirt";
    if (stats.twoSideBySideBlobs) { cat = "FOOTWEAR"; sub = "Sneakers"; }
    else if (stats.hasSplitLegs || stats.elongation > 1.35) { cat = "BOTTOM"; sub = "Trousers"; }
    return {
      name: `${stats.primary.name} ${sub}`,
      category: cat,
      subCategory: sub,
      primaryColor: stats.primary.name,
      primaryColorHex: stats.primary.hex,
      pattern: stats.pattern,
      fabricWeight: "ALL_SEASON",
      formality: "CASUAL",
      fit: "Regular",
      neuralUsed: false,
      dataUrl: cutoutCanvas.toDataURL("image/jpeg", 0.88)
    };
  }

  return { ensureModel, getStatus, analyzeGarmentFile, FASHION_PALETTE };
})();
