/* Upgraded Offline Stylist Engine — Cooldown + Occasion + Weather + Color Harmony + Undertone */
import { colorPairScore, undertoneBonus } from "../ml/color.js";

const OCCASION_FORMALITY = {
  "Everyday Casual": ["CASUAL", "EVERYDAY", "SMART_CASUAL"],
  "Smart Casual": ["SMART_CASUAL", "EVERYDAY", "FORMAL"],
  "Work / Office": ["FORMAL", "SMART_CASUAL", "EVERYDAY"],
  "Date / Evening": ["SMART_CASUAL", "FORMAL", "SPECIAL_OCCASION"],
  "Travel / Active": ["CASUAL", "EVERYDAY"],
  "Special Occasion": ["SPECIAL_OCCASION", "FORMAL", "SMART_CASUAL"]
};

export function isItemEligible(item, cooldowns, includeCooldown) {
  if (item.availabilityStatus !== "CLEAN") return false;
  if (includeCooldown) return true;
  const days = cooldowns[item.category] ?? 2;
  if (!item.lastWornAt || days <= 0) return true;
  const elapsedDays = (Date.now() - item.lastWornAt) / (1000 * 60 * 60 * 24);
  return elapsedDays >= days;
}

function weatherBonus(item, tempC) {
  if (tempC == null || Number.isNaN(Number(tempC))) return 0;
  const t = Number(tempC);
  const w = (item.fabricWeight || "ALL_SEASON").toUpperCase();
  if (t >= 29) {
    if (w === "LIGHT_SUMMER") return 3;
    if (w === "HEAVY_WINTER") return -5;
  } else if (t <= 18) {
    if (w === "HEAVY_WINTER") return 3.5;
    if (item.category === "OUTERWEAR") return 2.5;
    if (w === "LIGHT_SUMMER") return -2.5;
  }
  return 0;
}

function scoreForOccasion(item, occasion, options = {}) {
  let score = 0;
  if (occasion) {
    const preferred = OCCASION_FORMALITY[occasion] || [];
    const f = (item.formality || "EVERYDAY").toUpperCase();
    const idx = preferred.indexOf(f);
    score += idx >= 0 ? (10 - idx * 3) : -1;
    if (occasion === "Special Occasion" && item.category === "ETHNIC") score += 6;
    if (occasion === "Work / Office" && item.category === "OUTERWEAR") score += 2;
  }
  score += weatherBonus(item, options.tempC);
  score += undertoneBonus(item.primaryColor, options.undertone);
  // Slightly prefer less-worn pieces to reduce outfit fatigue
  score -= Math.min(3.5, (item.wearCount || 0) * 0.25);
  return score;
}

function sortPool(list, occasion, options = {}) {
  if (!occasion && options.tempC == null && !options.undertone) return list;
  return [...list].sort(
    (a, b) => scoreForOccasion(b, occasion, options) - scoreForOccasion(a, occasion, options)
  );
}

/**
 * Scores a complete outfit tuple (top, bottom, footwear) on color harmony,
 * pattern balance, occasion fit, and weather appropriateness.
 */
export function scoreOutfitHarmony(top, bottom, footwear, options = {}) {
  let score = 0;
  if (top && bottom) score += colorPairScore(top.primaryColor, bottom.primaryColor) * 2.2;
  if (bottom && footwear) score += colorPairScore(bottom.primaryColor, footwear.primaryColor) * 1.1;
  if (top && footwear) score += colorPairScore(top.primaryColor, footwear.primaryColor) * 0.8;

  // Penalize loud pattern-on-pattern clashes
  const busy = (it) => it && it.pattern && !["Solid", "solid"].includes(it.pattern);
  if (busy(top) && busy(bottom)) score -= 6;

  if (top) score += scoreForOccasion(top, options.occasion, options);
  if (bottom) score += scoreForOccasion(bottom, options.occasion, options) * 0.8;
  if (footwear) score += scoreForOccasion(footwear, options.occasion, options) * 0.6;

  return Math.round(score * 10) / 10;
}

export function railPools(items, cooldowns, includeCooldown, occasion, options = {}) {
  const eligible = items.filter((it) => isItemEligible(it, cooldowns, includeCooldown));
  const tops = sortPool(
    eligible.filter((it) => ["TOP", "ETHNIC", "FULL_BODY", "OUTERWEAR"].includes(it.category)),
    occasion,
    options
  );
  const bottoms = sortPool(eligible.filter((it) => it.category === "BOTTOM"), occasion, options);
  const footwear = sortPool(eligible.filter((it) => it.category === "FOOTWEAR"), occasion, options);

  // Nudge the highest-harmony bottom & footwear to the front for the top-ranked shirt
  if (tops.length && bottoms.length > 1) {
    const heroTop = tops[0];
    bottoms.sort((a, b) => scoreOutfitHarmony(heroTop, b, null, options) - scoreOutfitHarmony(heroTop, a, null, options));
  }
  if (tops.length && bottoms.length && footwear.length > 1) {
    const heroTop = tops[0], heroBot = bottoms[0];
    footwear.sort(
      (a, b) => scoreOutfitHarmony(heroTop, heroBot, b, options) - scoreOutfitHarmony(heroTop, heroBot, a, options)
    );
  }

  return { TOP: tops, BOTTOM: bottoms, FOOTWEAR: footwear };
}
