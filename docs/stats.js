/* Aurora Notification — contadores del footer.
 *
 * DESCARGAS: suma `download_count` de los assets de todos los releases
 * públicos del repo vía la API de GitHub (CORS abierto, sin API key) y lo
 * escribe en #dlCount. Si falla (sin red, rate limit), se queda en "…".
 *
 * VISITAS A GITHUB (F128): el badge de visitor-badge incrementa TAMBIÉN
 * cuando se lee, así que el GET solo se dispara desde el propio clic hacia
 * github.com → cero contaminación por visitas a la página. El SVG devuelto
 * (que ya lleva el +1 del clic) se pinta en #ghBadge. Antes del primer
 * clic se muestra "…" en #ghCount.
 */
(function () {
  "use strict";

  /* ---------- Descargas (GitHub Releases API) ---------- */
  var dl = document.getElementById("dlCount");
  if (dl && window.fetch) {
    fetch("https://api.github.com/repos/erickemj-ctrl/aurora-notification/releases", {
      headers: { Accept: "application/vnd.github+json" }
    })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (rels) {
        if (!Array.isArray(rels)) return;
        var total = 0;
        rels.forEach(function (rel) {
          (rel.assets || []).forEach(function (a) {
            total += a.download_count || 0;
          });
        });
        dl.textContent = total.toLocaleString("es-ES");
      })
      .catch(function () { /* sin red: "…" se queda como está */ });
  }

  /* ---------- Visitas a GitHub (solo con clic real) ---------- */
  var GH_HOST = "github.com/erickemj-ctrl/aurora-notification";
  var GH_BADGE = "https://visitor-badge.laobi.icu/badge?page_id=aurora-ring-gh-visits";
  var img = document.getElementById("ghBadge");
  var txt = document.getElementById("ghCount");
  if (!img) return;

  document.addEventListener("click", function (e) {
    var node = e.target;
    if (node && node.nodeType !== 1) node = node.parentElement;
    var a = node && node.closest ? node.closest("a") : null;
    if (!a) return;
    if ((a.getAttribute("href") || "").indexOf(GH_HOST) === -1) return;

    // Un solo GET: es a la vez el beacon (+1) y el visor (pinta el número).
    // Caché-buster para que nunca lo sirva la caché del navegador.
    img.onload = function () {
      img.hidden = false;
      if (txt) txt.hidden = true;
    };
    img.src = GH_BADGE + "&t=" + Date.now();

    // Si navega en esta misma pestaña, ceder unos ms para que la petición
    // salga antes de que el navegador descargue la página actual.
    var sameTab = !a.target || a.target === "_self";
    if (sameTab && /^https?:$/.test(a.protocol || "")) {
      e.preventDefault();
      setTimeout(function () { window.location.href = a.href; }, 200);
    }
  }, false);
})();
