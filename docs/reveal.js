/* F20 — Revelado suave al hacer scroll.
 * Añade .reveal a tarjetas/pasos/capturas/títulos y .in al entrar en pantalla;
 * al terminar la transición se retiran las clases (para que los hover de las
 * tarjetas vuelvan a responder al instante). Sin JS o con reduced-motion,
 * todo es visible desde el principio.
 */
(function () {
  "use strict";
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;

  var els = document.querySelectorAll(".card, .step, .shots figure, .privacy-list li, .section h2, .section-sub, .live-stage, .miui-note");
  els.forEach(function (el) { el.classList.add("reveal"); });

  if (!("IntersectionObserver" in window)) {
    els.forEach(function (el) { el.classList.add("in"); });
    return;
  }

  var io = new IntersectionObserver(function (entries) {
    entries.forEach(function (en) {
      if (!en.isIntersecting) return;
      var el = en.target;
      el.classList.add("in");
      io.unobserve(el);
      el.addEventListener("transitionend", function handler() {
        el.classList.remove("reveal", "in");
        el.removeEventListener("transitionend", handler);
      });
    });
  }, { threshold: 0.12 });

  els.forEach(function (el) { io.observe(el); });
})();
