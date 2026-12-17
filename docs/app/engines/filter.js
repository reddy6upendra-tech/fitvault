/* Port of WardrobeFilterEngine.kt */
export function filterClosetItems(items, search, statusFilter) {
  const q = (search || "").trim().toLowerCase();
  return items.filter((it) => {
    if (statusFilter !== "ALL" && it.availabilityStatus !== statusFilter) return false;
    if (q && !`${it.name} ${it.primaryColor} ${it.category} ${it.subCategory}`.toLowerCase().includes(q)) return false;
    return true;
  });
}
