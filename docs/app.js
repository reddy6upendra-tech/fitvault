/* Crinkle Marketing Website (PWA-Only Edition)
   Lightweight helper kept for future landing page interactions. */
(function () {
  // Smooth active state for anchor links when present
  const links = document.querySelectorAll('.nav-link[href^="#"]');
  links.forEach((link) => {
    link.addEventListener("click", () => {
      const target = document.querySelector(link.getAttribute("href"));
      if (target) target.scrollIntoView({ behavior: "smooth" });
    });
  });
})();
