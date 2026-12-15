# Informe F16 — Gestos, batería %, horario, zona segura, háptica, escenas y Acerca de

**Proyecto:** Aurora Notification · **Fase:** F16 (items 1–8 de la lista de sugerencias) · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (autorización del usuario + backup previo solicitado)
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)

## 0. Backup de reversión (solicitado)
- **Snapshot completo** del proyecto antes de tocar nada: `backups\_SNAPSHOT_PRE_F16_20261215_1049\` (308 archivos: código + docs + recursos; sin build/backups/.git).
- **Etiqueta Git `v0.1.0`** en el estado previo. Para volver: `git checkout v0.1.0` o restaurar el snapshot.

## 1. Funcionalidad implementada
| # | Item | Estado | Evidencia |
|---|---|---|---|
| 1 | **Gestos en el ring**: tocar = abrir configuración · mantener = **acciones rápidas** (▶/⏸ y linterna) | **PASS** — tocar abre la app (`topResumedActivity` verificado); mantener muestra el popup con los dos botones | `29_acciones_rapidas_zoom.png` + logs |
| 2 | **Porcentaje de batería** opcional dentro del ring (color semántico del nivel) | **PASS** — "100" en verde bajo el Wi-Fi | `30_porcentaje_bateria_zoom.png` |
| 3 | **Horario "No molestar"** (ocultar el ring en un rango; admite noche cruzando medianoche) | **UI PASS** (toggle + selectores de hora "Desde 22:00 hasta 08:00"); lógica verificada por código + revisión | captura de Comportamiento |
| 4 | **Zona segura**: el ring no se solapa con la barra de estado ni el hueco de cámara (clamp con insets) | **PASS** — visible en todas las capturas (ring bajo la barra del sistema) | capturas |
| 5 | **Feedback háptico** configurable (vibración corta en gestos y cambios) | Implementado (UI "Feedback háptico: Activado"); verificación física pendiente (no capturable) | — |
| 6 | **Escenas (presets)** con nombre: guarda tema+tamaños+animación+posición+porcentaje | **PASS funcional** — JSON persistido en `ring_presets` tras "Guardar escena actual"; lista con Aplicar/✕ | prefs + UI |
| 7 | **Cabecera Aurora en Reubicar + pantalla "Acerca de"** (créditos, privacidad, licencia, serie de versiones) | **PASS** | pantalla "Acerca de" + banner en Reubicar |
| 8 | **Guardar combinaciones aleatorias favoritas** con nombre | **PASS** — el flujo "🎲 → Guardar escena actual con nombre" cubre exactamente esto (mismo mecanismo que 6) | ídem |

## 2. Cambios realizados
`RingSettings.kt` (pct, horario, háptica, presets JSON) · `RingView.kt` (%, gestos) · `RingOverlayService.kt` (flags táctiles, popup de acciones, linterna, media toggle, tick de horario, zona segura, háptica) · `QuickActionsView.kt` (nuevo: panel de acciones) · `AboutActivity.kt` (nuevo) · `MainActivity.kt` (secciones Apariencia ampliada, Escenas, Información, horario, cámara) · `ReubicarActivity.kt` (banner) · `AndroidManifest.xml` (CAMERA, VIBRATE, AboutActivity) · `strings.xml`.

## 3. Incidencias
- **I-016 (media, corregida):** al editar preferencias externamente con `sed` (para pruebas), el XML quedó corrupto y la app, con su caché en memoria, **reescribió el archivo con datos parciales** (pérdida temporal de ajustes). **Recuperado** con los valores registrados (tema Hielo, 41 dp, icono 150%, apps ocultas con el banco, animación slow…). **Lección:** no editar SharedPreferences externamente con la app viva; para pruebas, usar siempre la UI.
- **Escena de prueba "Favoritah"** creada durante las pruebas (con valores por defecto, artefacto de la incidencia anterior). Se puede **borrar con ✦✕** desde Escenas — sirve para probar Aplicar/Borrar.
- Nota: la automatización de tecleo en el campo de Escenas fue errática (teclado tapando botones, coordenadas); el flujo manual es el esperado: escribir nombre → Guardar.

## 4. Estado final y cierre
- Commits de esta fase. Snapshot `v0.1.0` disponible para volver atrás.
- **Veredicto propuesto: COMPLETADA** (con la verificación física de la háptica pendiente y el horario probado a nivel de código/UI).
- **Próximo paso sugerido (sin ejecutar):** pruébalo en mano: tocar/mantener el ring, activar %, poner un horario nocturno, guardar tu escena favorita y revisar "Acerca de". Cualquier ajuste fino, dímelo.
