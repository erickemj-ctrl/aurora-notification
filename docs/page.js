/* Aurora Ring — pestañas (router por hash), navbar glass y video del hero.
 *
 * Pestañas = paneles show/hide con enlaces reales <a href="#..."> (no el
 * patrón ARIA tablist: aquí cambia la URL y hay deep-links + botón atrás).
 * - #inicio | #caracteristicas | #acerca  (estado inicial en el HTML)
 * - aria-current="page" marca la pestaña activa (estilo, no solo JS)
 * - popstate/hashchange → back/forward funcionan
 *
 * Video del hero:
 * - autoplay muted playsinline + poster; play().catch() si el navegador
 *   bloquea (iOS Low Power) → se queda el poster y aparece el botón.
 * - prefers-reduced-motion o Save-Data → sin autoplay, solo poster.
 * - Botón ⏸/▶ (WCAG 2.2.2) con estado persistido en sessionStorage.
 * - Se pausa solo cuando el panel Inicio no está visible.
 */
(function () {
  "use strict";

  var reduced = window.matchMedia("(prefers-reduced-motion: reduce)");

  /* ==================== ROUTER DE PESTAÑAS ==================== */
  var panels = Array.prototype.slice.call(document.querySelectorAll("[data-panel]"));
  var links = Array.prototype.slice.call(document.querySelectorAll(".nav-links a[href^='#']"));
  var valid = {};
  panels.forEach(function (p) { valid[p.id] = true; });

  function show(id, opts) {
    var push = !opts || opts.push !== false;
    if (!valid[id]) id = "inicio";

    panels.forEach(function (p) { p.hidden = p.id !== id; });
    links.forEach(function (a) {
      var on = a.getAttribute("href") === "#" + id;
      if (on) a.setAttribute("aria-current", "page");
      else a.removeAttribute("aria-current");
    });

    if (push && location.hash !== "#" + id) history.pushState(null, "", "#" + id);

    document.dispatchEvent(new CustomEvent("panelchange", { detail: id }));

    var rm = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    window.scrollTo({ top: 0, behavior: rm ? "auto" : "smooth" });
  }

  document.addEventListener("click", function (e) {
    var a = e.target.closest ? e.target.closest("a[href^='#']") : null;
    if (!a) return;
    var id = a.getAttribute("href").slice(1);
    if (!valid[id]) return;               // #main u otros anclas: comportamiento nativo
    e.preventDefault();
    show(id);
  });
  window.addEventListener("popstate", function () {
    show((location.hash || "#inicio").slice(1), { push: false });
  });
  window.addEventListener("hashchange", function () {
    show((location.hash || "#inicio").slice(1), { push: false });
  });

  /* Estado inicial desde el hash (deep link) */
  show((location.hash || "#inicio").slice(1), { push: false });

  /* ==================== NAV GLASSEADA ==================== */
  var nav = document.getElementById("nav");
  var sentinel = document.getElementById("topSentinel");
  if (nav && sentinel && "IntersectionObserver" in window) {
    new IntersectionObserver(function (entries) {
      entries.forEach(function (en) {
        if (en.isIntersecting) nav.removeAttribute("data-scrolled");
        else nav.setAttribute("data-scrolled", "");
      });
    }, { threshold: 0 }).observe(sentinel);
  }

  /* ==================== VIDEO DEL HERO ==================== */
  var v = document.getElementById("heroVideo");
  var btn = document.getElementById("heroPause");

  function isEn() { return window.__auroraLang === "en"; }
  function label() {
    if (!btn) return;
    var paused = v && v.paused;
    btn.textContent = paused ? "▶" : "⏸";
    btn.setAttribute("aria-pressed", String(!!paused));
    btn.setAttribute("aria-label", paused
      ? (isEn() ? "Play background video" : "Reproducir video de fondo")
      : (isEn() ? "Pause background video" : "Pausar video de fondo"));
  }

  function userPaused() {
    try { return sessionStorage.getItem("hero-paused") === "true"; } catch (e) { return false; }
  }

  function applyMotionPref() {
    if (!v || !btn) return;
    var saveData = navigator.connection && navigator.connection.saveData;
    var panelOn = !document.getElementById("inicio").hidden;

    if (reduced.matches || saveData || userPaused() || !panelOn) {
      v.pause();
      btn.hidden = false;
      label();
      return;
    }
    var p = v.play();
    if (p && p.then) {
      p.then(function () { btn.hidden = false; label(); })
       .catch(function () { btn.hidden = false; label(); }); // bloqueado → poster + botón
    } else {
      btn.hidden = false;
      label();
    }
  }

  if (v && btn) {
    btn.addEventListener("click", function () {
      if (v.paused) {
        try { sessionStorage.removeItem("hero-paused"); } catch (e) {}
        v.play().catch(function () {});
      } else {
        v.pause();
        try { sessionStorage.setItem("hero-paused", "true"); } catch (e) {}
      }
      label();
    });
    if (reduced.addEventListener) reduced.addEventListener("change", applyMotionPref);
    document.addEventListener("panelchange", function (e) {
      if (e.detail !== "inicio") { if (v) v.pause(); }
      else applyMotionPref();
    });
    document.addEventListener("visibilitychange", function () {
      if (document.hidden) v.pause();
      else applyMotionPref();
    });
    window.addEventListener("aurora-lang-change", label);
    applyMotionPref();
  }
})();
