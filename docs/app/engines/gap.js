/* Port of OfflineGapEngine.kt — Missing Wardrobe Staples & Shopping Suggestions */
const TARGETS = [
  { category: "TOP", label: "Versatile Tops / Shirts", target: 5, suggestions: ["Crisp White Oxford Shirt", "Navy / Charcoal Crewneck Tee", "Olive Overshirt"] },
  { category: "BOTTOM", label: "Tailored & Casual Bottoms", target: 3, suggestions: ["Charcoal Pleated Trousers", "Straight-Fit Indigo Denim", "Sand Chinos"] },
  { category: "FOOTWEAR", label: "Everyday & Smart Footwear", target: 2, suggestions: ["Minimal White Leather Sneakers", "Espresso Suede Loafers"] },
  { category: "OUTERWEAR", label: "Layering Pieces", target: 2, suggestions: ["Relaxed Chore Jacket", "Neutral Knit Zip Hoodie"] }
];

export function computeClosetGaps(items) {
  return TARGETS.map((t) => {
    const have = items.filter((i) => i.category === t.category).length;
    const missing = Math.max(0, t.target - have);
    return { ...t, have, missing };
  });
}
