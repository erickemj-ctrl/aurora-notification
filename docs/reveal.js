/* Aurora Ring — revelado suave al hacer scroll (mejora progresiva).
 *
 * Solo actúa si hay JS + IntersectionObserver + sin prefers-reduced-motion:
 * en ese caso añade .js-reveal al <html> (la CSS SOLO oculta bajo esa clase,
 * así que sin JS todo es visible desde el principio). Los elementos .reveal
 * ya vienen marcados en el HTML; al entrar en pantalla se les pone
 * .is-revealed y se deja de observar (one-shot).
 */
(function () {
  "use strict";
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  if (!("IntersectionObserver" in window)) return;

  var els = Array.prototype.slice.call(document.querySelectorAll(".reveal"));
  if (!els.length) return;

  document.documentElement.classList.add("js-reveal");

  var io = new IntersectionObserver(function (entries) {
    entries.forEach(function (en) {
      if (!en.isIntersecting) return;
      en.target.classList.add("is-revealed");
      io.unobserve(en.target);          // one-shot: hover al instante después
    });
  }, { rootMargin: "0px 0px -8% 0px", threshold: 0 });

  els.forEach(function (el) { io.observe(el); });
})();
