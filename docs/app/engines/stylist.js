/* Port of OfflineStylistEngine.kt — Cooldown + Occasion + Formality Rail Scoring */
export function isItemEligible(item, cooldowns, includeCooldown) {
  if (item.availabilityStatus !== "CLEAN") return false;
  if (includeCooldown) return true;
  const days = cooldowns[item.category] ?? 2;
  if (!item.lastWornAt || days <= 0) return true;
  const elapsedDays = (Date.now() - item.lastWornAt) / (1000 * 60 * 60 * 24);
  return elapsedDays >= days;
}

export function railPools(items, cooldowns, includeCooldown) {
  const eligible = items.filter((it) => isItemEligible(it, cooldowns, includeCooldown));
  return {
    TOP: eligible.filter((it) => ["TOP", "ETHNIC", "FULL_BODY", "OUTERWEAR"].includes(it.category)),
    BOTTOM: eligible.filter((it) => it.category === "BOTTOM"),
    FOOTWEAR: eligible.filter((it) => it.category === "FOOTWEAR")
  };
}
