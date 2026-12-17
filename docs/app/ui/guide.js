/* AppGuideScreen.kt 1:1 */
export function renderGuideScreen() {
  const steps = [
    ["1. Photograph on Light Surface", "Lay each shirt, trouser, or shoe flat in daylight. Crinkle cuts out the background, straightens sideways photos, and tags color & type offline."],
    ["2. Mix & Match Rails", "Swipe TOPS, BOTTOMS, and FOOTWEAR rails independently or tap Shuffle All. Tap Wear Today to log the look and start its Anti-Repeat cooldown."],
    ["3. Laundry & Cooldowns", "Worn items move into cooldown automatically so you don't repeat outfits too soon. Mark dirty items as Laundry in Closet."],
    ["4. 100% Private Storage", "Your photos and lookbook live inside IndexedDB on your phone. Export a JSON Backup in Settings before clearing browser data."]
  ];
  return steps.map(([t, b]) => `
    <div class="brutal-card">
      <strong class="serif" style="font-size:1.15rem">${t}</strong>
      <p style="font-size:0.84rem;color:var(--muted);margin-top:4px">${b}</p>
    </div>
  `).join("");
}
