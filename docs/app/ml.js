/* Crinkle On-Device ML Engine — Exact fitvault_fashion_v4_dyn.tflite + CIE Lab Color + Orientation */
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

  // Exact 34-color fashionPalette from OnDeviceColorUtils.kt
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
  let modelStatus = "idle"; // idle | loading | ready | fallback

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
        console.warn("CrinkleML TFLite load failed, using geometric fallback:", err);
        modelStatus = "fallback";
        return null;
      }
    })();
    return tfliteModelPromise;
  }

  function getStatus() {
    return modelStatus;
  }

  function extractForegroundAndStats(canvas) {
    const w = canvas.width, h = canvas.height;
    const ctx = canvas.getContext("2d", { willReadFrequently: true });
    const imgData = ctx.getImageData(0, 0, w, h);
    const d = imgData.data;

    // Sample border pixels to estimate background color
    let bgR = 0, bgG = 0, bgB = 0, bgCnt = 0;
    const samplePx = (x, y) => {
      const idx = (y * w + x) * 4;
      bgR += d[idx]; bgG += d[idx + 1]; bgB += d[idx + 2]; bgCnt++;
    };
    for (let x = 0; x < w; x += Math.max(1, Math.floor(w / 16))) {
      samplePx(x, 2);
      samplePx(x, h - 3);
    }
    for (let y = 0; y < h; y += Math.max(1, Math.floor(h / 16))) {
      samplePx(2, y);
      samplePx(w - 3, y);
    }
    bgR /= Math.max(1, bgCnt);
    bgG /= Math.max(1, bgCnt);
    bgB /= Math.max(1, bgCnt);

    let minX = w, minY = h, maxX = 0, maxY = 0, fgCount = 0;
    let rSum = 0, gSum = 0, bSum = 0;
    let leftHalfFg = 0, rightHalfFg = 0, centerColFg = 0;
    let lowerSplitLeft = 0, lowerSplitRight = 0, lowerCenterGap = 0;
    let edgeDiffSum = 0, edgeSamples = 0;

    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const i = (y * w + x) * 4;
        const r = d[i], g = d[i + 1], b = d[i + 2];
        const distBg = Math.hypot(r - bgR, g - bgG, b - bgB);
        const isBrightWhite = r > 238 && g > 238 && b > 238;
        const isFg = distBg > 32 && !isBrightWhite;
        if (isFg) {
          fgCount++;
          if (x < minX) minX = x;
          if (x > maxX) maxX = x;
          if (y < minY) minY = y;
          if (y > maxY) maxY = y;
          if (x > w * 0.22 && x < w * 0.78 && y > h * 0.22 && y < h * 0.78) {
            rSum += r; gSum += g; bSum += b;
            edgeSamples++;
            if (x + 2 < w) {
              const j = (y * w + (x + 2)) * 4;
              edgeDiffSum += Math.abs(r - d[j]) + Math.abs(g - d[j + 1]) + Math.abs(b - d[j + 2]);
            }
          }
          if (x < w * 0.45) leftHalfFg++;
          else if (x > w * 0.55) rightHalfFg++;
          else centerColFg++;

          if (y > h * 0.55) {
            if (x < w * 0.45) lowerSplitLeft++;
            else if (x > w * 0.55) lowerSplitRight++;
            else lowerCenterGap++;
          }
        }
      }
    }

    const boxW = Math.max(1, maxX - minX + 1);
    const boxH = Math.max(1, maxY - minY + 1);
    const elongation = boxH / boxW;
    const fillRatio = fgCount / Math.max(1, boxW * boxH);
    const twoSideBySideBlobs = leftHalfFg > fgCount * 0.25 && rightHalfFg > fgCount * 0.25 && centerColFg < fgCount * 0.08;
    const hasSplitLegs = !twoSideBySideBlobs && lowerSplitLeft > fgCount * 0.14 && lowerSplitRight > fgCount * 0.14 && lowerCenterGap < (lowerSplitLeft + lowerSplitRight) * 0.25 && elongation > 1.15;
    const isCheckedPattern = edgeSamples > 20 && (edgeDiffSum / edgeSamples) > 42;

    const primary = edgeSamples > 0
      ? matchClosestColor(rSum / edgeSamples, gSum / edgeSamples, bSum / edgeSamples)
      : FASHION_PALETTE[5];

    return { elongation, fillRatio, hasSplitLegs, twoSideBySideBlobs, isCheckedPattern, primary, pattern: isCheckedPattern ? "Checked" : "Solid" };
  }

  function runTFLiteOnCanvas(model, canvas) {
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

      const input = window.tf.browser.fromPixels(letterbox).toFloat().expandDims(0); // [1,224,224,3] in [0..255]
      const rawOut = model.predict(input);
      const tensors = Array.isArray(rawOut) ? rawOut : Object.values(rawOut);

      let classProbs = null;
      let oriProbs = null;
      for (const t of tensors) {
        const len = t.size;
        const data = t.dataSync();
        if (len === FASHION_CLASSES.length) classProbs = softmax(data);
        else if (len === 4) oriProbs = softmax(data);
      }
      return { classProbs, oriProbs };
    });
  }

  function classifyGarmentWithNeuralFusion(probs, stats) {
    const p = Float32Array.from(probs);
    const idx = (n) => CLASS_INDEX[n] ?? 0;
    const prob = (n) => p[idx(n)] || 0;

    if (stats.elongation < 1.95 && stats.fillRatio > 0.30) {
      p[idx("Tie")] = 0;
      p[idx("Belt")] = 0;
    }

    const rawFootwear = prob("Sandals") + prob("CasualShoes") + prob("Sneakers");
    if (stats.hasSplitLegs && rawFootwear < 0.35) {
      if (stats.elongation < 1.24 && prob("Shorts") >= 0.08 && prob("Shorts") >= prob("Jeans") * 0.4) {
        p[idx("Shorts")] += 0.50;
      } else if (prob("Jeans") + prob("Trousers") + prob("Shorts") >= 0.14) {
        const jP = prob("Jeans"), tP = prob("Trousers");
        const denom = Math.max(0.01, jP + tP);
        p[idx("Jeans")] += 0.65 * ((jP + 0.01) / (denom + 0.02));
        p[idx("Trousers")] += 0.65 * ((tP + 0.01) / (denom + 0.02));
      }
    }

    if (stats.twoSideBySideBlobs && !stats.hasSplitLegs) {
      p[idx("Sandals")] *= 1.35;
      p[idx("CasualShoes")] *= 1.35;
      p[idx("Sneakers")] *= 1.35;
    }

    const rawBottom = prob("Jeans") + prob("Trousers");
    const rawSkirt = prob("Skirt");
    if (stats.isCheckedPattern && !stats.hasSplitLegs && !stats.twoSideBySideBlobs && stats.elongation < 1.38 && rawBottom < 0.35 && rawSkirt < 0.65) {
      p[idx("Cap")] *= 0.20;
      p[idx("Skirt")] *= 0.35;
      p[idx("CasualShirt")] += 0.30;
    }

    if (stats.elongation >= 1.24 && prob("Jeans") >= 0.36 && prob("CasualShirt") < 0.15) {
      p[idx("Jeans")] += 0.15;
    }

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
    for (const [k, v] of Object.entries(scores)) {
      if (v > bestVal) { bestVal = v; bestCat = k; }
    }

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

  async function analyzeGarmentFile(file) {
    const bmp = await createImageBitmap(file, { imageOrientation: "from-image" });
    const maxDim = 560;
    const scale = Math.min(1, maxDim / Math.max(bmp.width, bmp.height));
    const w = Math.max(40, Math.round(bmp.width * scale));
    const h = Math.max(40, Math.round(bmp.height * scale));
    let canvas = document.createElement("canvas");
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext("2d");
    ctx.fillStyle = "#FFFFFF";
    ctx.fillRect(0, 0, w, h);
    ctx.drawImage(bmp, 0, 0, w, h);
    bmp.close();

    const model = await ensureModel();
    let classification = null;
    let neuralUsed = false;

    if (model) {
      const out = runTFLiteOnCanvas(model, canvas);
      if (out.oriProbs && out.classProbs) {
        let bestOri = 0, bestConf = 0;
        for (let i = 0; i < 4; i++) if (out.oriProbs[i] > bestConf) { bestConf = out.oriProbs[i]; bestOri = i; }
        let topIdx = 0;
        for (let i = 1; i < out.classProbs.length; i++) if (out.classProbs[i] > out.classProbs[topIdx]) topIdx = i;
        const topName = FASHION_CLASSES[topIdx];
        const skipFlip = ["Sandals", "CasualShoes", "Sneakers", "Watch", "Belt", "Sunglasses", "Cap"].includes(topName);
        if (!(skipFlip && bestOri === 2) && bestOri !== 0 && bestConf >= 0.54) {
          canvas = rotateCanvas(canvas, (360 - bestOri * 90) % 360);
        }
      }
      const stats = extractForegroundAndStats(canvas);
      if (out.classProbs) {
        classification = classifyGarmentWithNeuralFusion(out.classProbs, stats);
        neuralUsed = true;
      }
      const name = `${stats.primary.name} ${classification.subCategory}`;
      return {
        name,
        category: classification.category,
        subCategory: classification.subCategory,
        primaryColor: stats.primary.name,
        primaryColorHex: stats.primary.hex,
        pattern: stats.pattern,
        fabricWeight: classification.fabricWeight,
        formality: classification.formality,
        fit: classification.fit,
        neuralUsed,
        dataUrl: canvas.toDataURL("image/jpeg", 0.86)
      };
    }

    // Geometric + Lab Color fallback if WASM CDN blocked
    const stats = extractForegroundAndStats(canvas);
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
      dataUrl: canvas.toDataURL("image/jpeg", 0.86)
    };
  }

  return { ensureModel, getStatus, analyzeGarmentFile, FASHION_PALETTE };
})();
