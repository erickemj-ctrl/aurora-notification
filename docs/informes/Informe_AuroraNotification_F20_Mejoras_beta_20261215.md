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
