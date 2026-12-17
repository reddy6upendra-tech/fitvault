/* Port of OfflineTripPackingEngine.kt — 2 to 14 Day Packing Capsule */
export function buildTripCapsule(items, days, climate) {
  const clean = items.filter((i) => i.availabilityStatus === "CLEAN");
  const topNeed = Math.min(clean.filter((i) => i.category === "TOP").length, Math.max(2, Math.min(days, 6)));
  const botNeed = Math.min(clean.filter((i) => i.category === "BOTTOM").length, Math.max(1, Math.ceil(days / 3)));
  const shoeNeed = Math.min(clean.filter((i) => i.category === "FOOTWEAR").length, 2);
  const outerNeed = climate === "Cool" ? 2 : 1;

  const pick = (cat, n) => clean.filter((i) => i.category === cat).slice(0, n);
  return {
    tops: pick("TOP", topNeed),
    bottoms: pick("BOTTOM", botNeed),
    footwear: pick("FOOTWEAR", shoeNeed),
    outerwear: pick("OUTERWEAR", outerNeed)
  };
}
