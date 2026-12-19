/* Upgraded Offline Gap Engine — Staple Targets + Neutral/Color Gaps + Unlock Counts */
import { isNeutralColor } from "../ml/color.js";

const TARGETS = [
  {
    category: "TOP",
    label: "Versatile Tops / Shirts",
    target: 5,
    suggestions: ["Crisp White Oxford Shirt", "Navy / Charcoal Crewneck Tee", "Olive Overshirt", "Textured Knit Polo"]
  },
  {
    category: "BOTTOM",
    label: "Tailored & Casual Bottoms",
    target: 3,
    suggestions: ["Charcoal Pleated Trousers", "Straight-Fit Indigo Denim", "Sand Chinos"]
  },
  {
    category: "FOOTWEAR",
    label: "Everyday & Smart Footwear",
    target: 2,
    suggestions: ["Minimal White Leather Sneakers", "Espresso Suede Loafers"]
  },
  {
    category: "OUTERWEAR",
    label: "Layering Pieces",
    target: 2,
    suggestions: ["Relaxed Chore Jacket", "Neutral Knit Zip Hoodie"]
  },
  {
    category: "ACCESSORY",
    label: "Finishing Accessories",
    target: 2,
    suggestions: ["Minimal Leather Watch", "Classic Belt & Sunglasses"]
  }
];

function estimateUnlocks(category, items) {
  const tops = Math.max(1, items.filter((i) => i.category === "TOP").length);
  const bottoms = Math.max(1, items.filter((i) => i.category === "BOTTOM").length);
  const shoes = Math.max(1, items.filter((i) => i.category === "FOOTWEAR").length);
  if (category === "TOP") return bottoms * shoes;
  if (category === "BOTTOM") return tops * shoes;
  if (category === "FOOTWEAR") return tops * bottoms;
  if (category === "OUTERWEAR") return Math.min(8, tops * bottoms);
  return Math.min(6, tops);
}

export function computeClosetGaps(items) {
  const neutralCount = items.filter((i) => isNeutralColor(i.primaryColor)).length;
  const hasLightNeutral = items.some((i) => ["White", "Off-White", "Cream", "Beige"].includes(i.primaryColor));
  const hasDarkNeutral = items.some((i) => ["Black", "Charcoal", "Navy", "Espresso"].includes(i.primaryColor));

  return TARGETS.map((t) => {
    const have = items.filter((i) => i.category === t.category).length;
    const missing = Math.max(0, t.target - have);
    const unlocksCount = missing > 0 ? estimateUnlocks(t.category, items) : 0;

    let priorityNote = "";
    if (missing > 0 && t.category === "TOP" && !hasLightNeutral) {
      priorityNote = "Add a light neutral (White / Off-White) to brighten pairings.";
    } else if (missing > 0 && t.category === "BOTTOM" && !hasDarkNeutral) {
      priorityNote = "Add a dark neutral (Navy / Charcoal) to anchor your tops.";
    } else if (missing > 0 && items.length >= 4 && neutralCount / items.length < 0.45) {
      priorityNote = "Prioritize a neutral shade to multiply existing combos.";
    }

    return {
      ...t,
      have,
      missing,
      unlocksCount,
      priorityNote
    };
  }).sort((a, b) => (b.missing > 0 ? b.unlocksCount : -1) - (a.missing > 0 ? a.unlocksCount : -1));
}
