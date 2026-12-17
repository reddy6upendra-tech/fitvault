(function () {
  const APK_URL = "downloads/Crinkle-v1.6.0.apk";
  const APK_FILENAME = "Crinkle-v1.6.0.apk";
  const TELEMETRY_ENDPOINT = "https://script.google.com/macros/s/AKfycbzydw6LyW8-oEAqZhmrf1qCNcgXQ2xfxz9bXQ8MY6Buveg9r2uXUBVaKTY-4X3e3yvT/exec";

  const downloadButtons = document.querySelectorAll("[data-download-apk]");
  const modal = document.getElementById("install-warning-modal");
  const closeModalBtns = document.querySelectorAll("[data-close-modal]");
  const copyChecksumBtn = document.getElementById("copy-sha-btn");
  const checksumValueEl = document.getElementById("sha256-value");
  const retryDownloadLink = document.getElementById("retry-download-link");

  function openModal() {
    if (!modal) return;
    modal.classList.add("open");
    modal.setAttribute("aria-hidden", "false");
    document.body.style.overflow = "hidden";
  }

  function closeModal() {
    if (!modal) return;
    modal.classList.remove("open");
    modal.setAttribute("aria-hidden", "true");
    document.body.style.overflow = "";
  }

  function trackWebsiteDownload() {
    if (!TELEMETRY_ENDPOINT) return;
    try {
      fetch(TELEMETRY_ENDPOINT, {
        method: "POST",
        mode: "no-cors",
        keepalive: true,
        headers: { "Content-Type": "text/plain;charset=utf-8" },
        body: JSON.stringify({ type: "download", source: "website" })
      }).catch(function () {});
    } catch (_) {}
  }

  function startRealApkDownload() {
    trackWebsiteDownload();
    const a = document.createElement("a");
    a.href = APK_URL;
    a.setAttribute("download", APK_FILENAME);
    a.style.display = "none";
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
  }

  function handleDownloadClick(e) {
    e.preventDefault();
    openModal();
  }

  downloadButtons.forEach((btn) => {
    btn.addEventListener("click", handleDownloadClick);
  });

  if (retryDownloadLink) {
    retryDownloadLink.addEventListener("click", async (e) => {
      e.preventDefault();
      if (window.location.protocol.startsWith("http")) {
        try {
          const res = await fetch(APK_URL, { method: "HEAD", cache: "no-store" });
          if (!res.ok) {
            alert("APK download could not be reached right now (HTTP " + res.status + "). Please try again.");
            return;
          }
        } catch (_) {}
      }
      startRealApkDownload();
      const origText = retryDownloadLink.textContent;
      retryDownloadLink.textContent = "Downloading APK... ✓";
      setTimeout(() => {
        retryDownloadLink.textContent = origText;
      }, 3000);
    });
  }

  closeModalBtns.forEach((btn) => {
    btn.addEventListener("click", closeModal);
  });

  if (modal) {
    modal.addEventListener("click", (e) => {
      if (e.target === modal) closeModal();
    });
    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape" && modal.classList.contains("open")) closeModal();
    });
  }

  if (copyChecksumBtn && checksumValueEl) {
    copyChecksumBtn.addEventListener("click", async () => {
      const hash = checksumValueEl.textContent.trim();
      try {
        await navigator.clipboard.writeText(hash);
        const orig = copyChecksumBtn.textContent;
        copyChecksumBtn.textContent = "Copied SHA-256 ✓";
        setTimeout(() => {
          copyChecksumBtn.textContent = orig;
        }, 1800);
      } catch (_) {
        // Ignore clipboard denial in restricted contexts
      }
    });
  }
})();
