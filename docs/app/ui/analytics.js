/* Full-Funnel Analytics Client — Sends events directly to Google Apps Script / Admin Panel ($0, zero ad-blocker loss) */
import { APPS_SCRIPT_URL } from "./components.js";

const APP_VERSION = "2.3.0-pwa";

function shortDevice() {
  const ua = navigator.userAgent || "";
  if (/iPhone|iPad|iPod/i.test(ua)) return "iOS Safari";
  if (/Android/i.test(ua)) return "Android Chrome";
  if (/Windows/i.test(ua)) return "Windows Web";
  if (/Mac/i.test(ua)) return "macOS Web";
  return "Web";
}

function getDateKey() {
  return new Date().toISOString().slice(0, 10);
}

export function trackEvent(eventName, uid, extra = {}) {
  try {
    const payload = {
      type: "event",
      event: eventName,
      installId: uid || localStorage.getItem("crinkle_uid") || "anon",
      appVersion: APP_VERSION,
      dateKey: getDateKey(),
      deviceModel: shortDevice(),
      extraJson: JSON.stringify(extra || {})
    };
    fetch(APPS_SCRIPT_URL, {
      method: "POST",
      mode: "no-cors",
      headers: { "Content-Type": "text/plain" },
      body: JSON.stringify(payload),
      keepalive: true
    }).catch(() => {});
  } catch (_) {}
}

export function trackFeedback({ uid, rating, message }) {
  return fetch(APPS_SCRIPT_URL, {
    method: "POST",
    mode: "no-cors",
    headers: { "Content-Type": "text/plain" },
    body: JSON.stringify({
      type: "feedback",
      source: "pwa",
      rating: Number(rating) || 5,
      category: "General",
      message: String(message || "").trim(),
      contact: "",
      appVersion: APP_VERSION,
      deviceModel: shortDevice(),
      installId: uid || localStorage.getItem("crinkle_uid") || "anon"
    })
  });
}
