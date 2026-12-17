/* Exact OnDeviceColorUtils.kt — 34-color CIE Lab Palette + Undertone Harmony */
export const FASHION_PALETTE = [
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

export function rgbToLab(r, g, b) {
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

export function matchClosestColor(r, g, b) {
  const lab = rgbToLab(r, g, b);
  let best = FASHION_PALETTE[0], bestDist = Infinity;
  for (const c of FASHION_PALETTE) {
    const dl = lab.l - c.lab.l, da = lab.a - c.lab.a, db = lab.b - c.lab.b;
    const dist = dl * dl + da * da + db * db;
    if (dist < bestDist) { bestDist = dist; best = c; }
  }
  return best;
}

export function calculateColorBalance(items) {
  const counts = {};
  items.forEach((it) => {
    const key = it.primaryColorHex || "#CFC7B8";
    counts[key] = (counts[key] || 0) + 1;
  });
  const swatches = Object.entries(counts)
    .sort((a, b) => b[1] - a[1])
    .slice(0, 6)
    .map(([hex]) => hex);
  const neutralCount = items.filter((it) => {
    const f = FASHION_PALETTE.find((c) => c.name === it.primaryColor);
    return f ? f.isNeutral : true;
  }).length;
  const ratio = items.length ? Math.round((neutralCount / items.length) * 100) : 0;
  const matchScore = items.length ? Math.min(98, Math.max(68, 72 + Math.round(ratio * 0.25))) : 0;
  return { swatches, uniqueCount: Object.keys(counts).length, matchScore };
}
