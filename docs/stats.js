/* Aurora Notification — contador de descargas (GitHub Releases API).
 *
 * Suma `download_count` de los assets de todos los releases públicos del repo
 * y lo escribe en #dlCount. Sin API key y con CORS abierto: llamada anónima
 * (límite generoso de GitHub para una landing). Si falla (sin red, rate
 * limit), se queda en "—" sin romper nada.
 *
 * Las VISITAS las lleva el badge externo de visitor-badge (imagen en el HTML):
 * cada carga de la página lo incrementa.
 */
(function () {
  "use strict";

  var el = document.getElementById("dlCount");
  if (!el || !window.fetch) return;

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
      el.textContent = total.toLocaleString("es-ES");
    })
    .catch(function () { /* sin red: "…" se queda como está */ });
})();
