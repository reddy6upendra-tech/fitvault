/* Upgraded Offline Trip Packing Engine — Versatility + Climate + Neutral Priority */
import { isNeutralColor } from "../ml/color.js";

function rankForTravel(items, climate) {
  const isCool = climate === "Cool" || climate === "Cold";
  const isWarm = climate === "Warm" || climate === "Hot";
  return [...items].sort((a, b) => {
    const score = (it) => {
      let s = 0;
      if (isNeutralColor(it.primaryColor)) s += 4;
      if ((it.pattern || "Solid") === "Solid") s += 2;
      const w = (it.fabricWeight || "ALL_SEASON").toUpperCase();
      if (w === "ALL_SEASON") s += 2;
      if (isCool && w === "HEAVY_WINTER") s += 3.5;
      if (isWarm && w === "LIGHT_SUMMER") s += 3.5;
      if (isWarm && w === "HEAVY_WINTER") s -= 4;
      return s;
    };
    return score(b) - score(a);
  });
}

export function buildTripCapsule(items, days, climate) {
  const safeDays = Math.max(1, Math.min(14, Number(days) || 3));
  const clean = items.filter((i) => i.availabilityStatus === "CLEAN");

  const pick = (cat, n) => rankForTravel(clean.filter((i) => i.category === cat), climate).slice(0, n);

  const topNeed = Math.min(clean.filter((i) => i.category === "TOP").length, Math.max(2, Math.min(safeDays, 6)));
  const botNeed = Math.min(clean.filter((i) => i.category === "BOTTOM").length, Math.max(1, Math.ceil(safeDays / 3)));
  const shoeNeed = Math.min(clean.filter((i) => i.category === "FOOTWEAR").length, 2);
  const outerNeed = (climate === "Cool" || climate === "Cold") ? 2 : 1;

  const tops = pick("TOP", topNeed);
  const bottoms = pick("BOTTOM", botNeed);
  const footwear = pick("FOOTWEAR", shoeNeed);
  const outerwear = pick("OUTERWEAR", outerNeed);

  // Additive day-by-day schedule (safe for callers ignoring it)
  const daySchedule = [];
  for (let d = 1; d <= safeDays; d++) {
    const dayItems = [];
    if (tops.length) dayItems.push(tops[(d - 1) % tops.length]);
    if (bottoms.length) dayItems.push(bottoms[(d - 1) % bottoms.length]);
    if (footwear.length) dayItems.push(footwear[(d - 1) % footwear.length]);
    if (outerwear.length && (climate === "Cool" || climate === "Cold" || d % 2 === 0)) {
      dayItems.push(outerwear[(d - 1) % outerwear.length]);
    }
    daySchedule.push({ day: d, items: dayItems });
  }

  return { tops, bottoms, footwear, outerwear, daySchedule };
}
