const CACHE_NAME = "crinkle-pwa-v2.2.1";
const SHELL_ASSETS = [
  "./",
  "./index.html",
  "./manifest.webmanifest",
  "./theme/tokens.css",
  "./app.js",
  "./db/store.js",
  "./ml/color.js",
  "./ml/vision.js",
  "./engines/stylist.js",
  "./engines/gap.js",
  "./engines/packing.js",
  "./engines/filter.js",
  "./ui/components.js",
  "./ui/onboarding.js",
  "./ui/fit.js",
  "./ui/closet.js",
  "./ui/item-detail.js",
  "./ui/log.js",
  "./ui/studio.js",
  "./ui/profile.js",
  "./ui/settings.js",
  "./ui/packing.js",
  "./ui/shop.js",
  "./ui/guide.js",
  "../assets/icon-192.png",
  "../assets/icon-512.png",
  "../assets/apple-touch-icon.png"
];

// Heavy ML & WASM assets are cached best-effort so one slow download never breaks SW install
const ML_ASSETS = [
  "./models/fitvault_fashion_v4_dyn.tflite",
  "./wasm/tf.min.js",
  "./wasm/tf-tflite.min.js",
  "./wasm/tflite_web_api_cc.js",
  "./wasm/tflite_web_api_cc.wasm",
  "./wasm/tflite_web_api_cc_simd.js",
  "./wasm/tflite_web_api_cc_simd.wasm",
  "./wasm/tflite_web_api_client.js"
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then(async (cache) => {
      await cache.addAll(SHELL_ASSETS);
      await Promise.allSettled(
        ML_ASSETS.map((url) =>
          fetch(url).then((resp) => (resp && resp.ok ? cache.put(url, resp) : null)).catch(() => null)
        )
      );
    }).then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

function shouldCacheResponse(resp) {
  return Boolean(resp && resp.ok && resp.type === "basic");
}

self.addEventListener("fetch", (event) => {
  if (event.request.method !== "GET") return;
  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin) return;

  // Cache-first for heavy versioned ML models and WASM binaries
  if (url.pathname.includes("/models/") || url.pathname.includes("/wasm/")) {
    event.respondWith(
      caches.match(event.request).then((cached) => {
        if (cached) return cached;
        return fetch(event.request).then((resp) => {
          if (shouldCacheResponse(resp)) {
            const clone = resp.clone();
            caches.open(CACHE_NAME).then((c) => c.put(event.request, clone));
          }
          return resp;
        });
      })
    );
    return;
  }

  // Network-first with safe cache fallback for app shell & JS modules
  event.respondWith(
    fetch(event.request)
      .then((resp) => {
        if (shouldCacheResponse(resp)) {
          const clone = resp.clone();
          caches.open(CACHE_NAME).then((c) => c.put(event.request, clone));
        }
        return resp;
      })
      .catch(() => caches.match(event.request).then((cached) => cached || caches.match("./index.html")))
  );
});
