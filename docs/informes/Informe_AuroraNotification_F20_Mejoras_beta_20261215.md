# Informe F20 — Las 6 mejoras (onboarding, reporte, social, favicon, reveal, auto-temas)

**Proyecto:** Aurora Notification · **Fase:** F20 · **Fecha:** 2026-12-15
**Backup previo:** `backups\_SNAPSHOT_PRE_F20_20261215_1536` (70 archivos + SHA-256).
**Validación en dispositivo:** Xiaomi Redmi Note 9 Pro (`bab28ac9`, MIUI 14) con la beta firmada instalada desde cero.

## 1. Las 6 mejoras

| # | Mejora | Estado | Evidencia |
|---|---|---|---|
| 1 | **Onboarding en la app** (3 pantallas: qué es + privacidad → permisos uno a uno con acciones reales a cada ajuste → listo) | **PASS** — se lanzó solo en el primer arranque de la beta; sin bucle al reabrir ("onboarding_done"); relanzable desde Información → "Ver guía inicial" | `01`–`03` + `mResumedActivity` |
| 2 | **"Reportar un problema"** (copia modelo/Android/app/idioma + enlace de Telegram al portapapeles, con toast; sin telemetría) | **PASS** | `05_boton_reporte.png` |
| 3 | **Vista previa social** (etiquetas `og:`/`twitter:` + imagen `og.jpg` 1200×630 con aurora, ring fiel y tagline en inglés) | **PASS** | `docs/img/og.jpg` |
| 4 | **Favicon ligero** (64×64, 12 KB) y logo del pie en JPG (20 KB); se retira `logo.png` (189 KB) | **PASS** | `docs/img/` |
| 5 | **Reveal al hacer scroll** (tarjetas, pasos, capturas, títulos: aparecen con fade+desplazamiento; respeta `prefers-reduced-motion`; al terminar se retiran las clases para no frenar los hover) | **PASS** | navegador |
| 6 | **Auto-play de temas** ("▶ Ver los temas" / "▶ Play all themes": recorre los 10 temas cada 2,4 s repitiendo la animación; se pausa al tocarlo o cualquier tema manual) | **PASS** | navegador (Aurora→Neón→Fiel detectado) |

## 2. Cambios técnicos
- **App:** `OnboardingActivity.kt` (nuevo; 3 páginas, indicadores, Saltar/Atrás/Siguiente, permisos con estado en vivo y acciones reales a Ajustes), `ReportInfo.kt` (nuevo: texto de reporte + portapapeles), `RingSettings.onboardingDone`, gancho en `MainActivity.onCreate` (primera vez) y botones en Información ("Reportar un problema", "Ver guía inicial"), manifiesto (+1 actividad). Release recompilada y APK de `beta/` actualizada.
- **Web:** metas OG/Twitter, `img/og.jpg` (compuesta por código: fondo aurora + ring con la geometría real + textos), `img/favicon.png` + `img/logo.jpg`, `docs/reveal.js` + CSS `.reveal`, botón auto-temas en `ring.js` (función `applyTheme` compartida) y claves `play_themes` en `i18n.js`.

## 3. Incidencias / notas
- **Firma distinta debug→beta:** instalar la beta sobre la debug exigió desinstalar — el Xiaomi quedó con **instalación limpia** (ajustes por defecto; los permisos se reaplicaron). Es el comportamiento correcto de Android ante cambio de clave; en adelante las betas firmadas actualizarán sin perder datos.
- **MIUI:** el primer intento de instalación por USB fue bloqueado (`INSTALL_FAILED_USER_RESTRICTED`, sin diálogo visible); el reintento funcionó. Sin impacto en la app.
- El onboarding se muestra también si el usuario lo relanza desde Información (no depende ni bloquea el flag: al terminar vuelve a marcarlo hecho).

## 4. Estado final
- Beta `v0.2.0-beta` recompilada con onboarding + reporte, web con OG/favicon/reveal/auto-temas. Todo validado (web en navegador; app en Xiaomi).
- **Veredicto propuesto: COMPLETADA.**
- Pendiente para publicar (sin cambios): usuario de GitHub en la web y visto bueno del usuario — nada subido todavía.

## Adenda F20b — Icono de la barra de notificaciones corregido (antes de subir la beta)

- El vector `ic_stat_ring.xml` original (arco de 270° + Wi‑Fi + 3 puntos) se renderizaba como un borrón ambiguo a tamaño de barra de estado. Sustituido por un diseño limpio y fiel: **arco del ring con su hueco inferior** (inicio −210,8°, barrido 241,6°, grosor 2,6) + **punto central grande**, misma lectura que el icono del tile.
- Respaldo del vector anterior en `backups/F20fix_ic_stat_ring_antes.xml`.
- **Verificado en el Xiaomi (MIUI):** aislado entre los demás iconos de la barra, el nuevo glifo se lee al instante como el ring (arco + punto) — capturas `08`/`10` en `evidencias/F20_20261215/`. La beta se recompiló y reinstaló sobre la misma clave (sin perder datos) ya con el arreglo, antes de cualquier publicación.
- **Pixel 7 Pro (aclaración):** en su barra de estado el icono visible junto al reloj es el del *sistema* (depuración USB, un remolino) — no es el nuestro; nuestra notificación (prioridad mínima, silenciada) no ocupa icono en la barra de Android puro y en el panel se muestra con el icono de la app, comportamiento del sistema. El arreglo v2 del icono se verificó donde sí ocupa la barra (MIUI).
- **Actualización del Pixel a la última versión (2026-12-15):** instalada la build actual con `install -r` **conservando sus preferencias** (respaldo previo en `backups/prefs_pixel_pre-F20-ultima.xml`; tema y apps ocultas intactos), accesibilidad reactivada y onboarding completado (flag persistido; al reabrir ya no aparece). El ring se mantiene visible con su tema en la pantalla de inicio.

## Adenda F20d — PUBLICACIÓN en GitHub (2026-12-15, con autorización del usuario vía CLI)

- **Repo público creado:** https://github.com/erickemj-ctrl/aurora-notification (con la autorización previa del usuario, `gh` ya autenticado).
- **Instantánea limpia:** por privacidad se publicó una foto del árbol actual **sin `evidencias/`** (220 MB de capturas de pantalla personal, añadida ahora al `.gitignore` local y retirada del índice en la rama temporal de publicación), sin claves (keystore ignorado) y sin el APK (ignorado; va como asset de release). El historial local completo sigue intacto en esta carpeta; el remoto contiene un único commit de publicación.
- **GitHub Pages activo** desde `/docs` en `main`: https://erickemj-ctrl.github.io/aurora-notification/ (build: `built` según la API; desde este entorno no se pudo abrir la URL — restricción de red —, verificado por API).
- **Release `v0.2.0-beta`** publicada como *Latest* con `aurora-notification-0.2.0-beta.apk` (firmada, con el icono de barra corregido) y notas desde `beta/`. La web ya apunta al usuario real en código/descargas.
- **Nota de flujo:** el `main` remoto (instantánea) y el `main` local (historial completo) divergen a propósito; futuras publicaciones repetirán el proceso de instantánea sin evidencias (o se fusionan con `--allow-unrelated-histories` si se prefiere conservar un solo historial público ya filtrado).
