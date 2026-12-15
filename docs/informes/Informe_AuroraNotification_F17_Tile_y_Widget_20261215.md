# Informe F17 — Tile de Ajustes rápidos + Widget de pantalla de inicio

**Proyecto:** Aurora Notification · **Fase:** F17 · **Fecha:** 2026-12-15
**Dispositivo de validación:** Xiaomi Redmi Note 9 Pro (`bab28ac9`, Android 12 / MIUI Global 14.0.3)
**Backup previo:** `backups\_SNAPSHOT_PRE_F17_20261215_1240` (58 archivos con SHA-256 en `SHA256.txt`).

## 1. Funcionalidad

### A. Tile de Ajustes rápidos — "Aurora Notification"
El toque ya NO abre la app: es un **interruptor mostrar/ocultar el ring**.
- Estado del tile: **activo (azul) = ring visible** · **inactivo (gris) = ring oculto**.
- **Mantener pulsado** abre la configuración (intent `QS_TILE_PREFERENCES`).
- El ocultado manual (tile, widget o fila "Mostrar el ring" en Comportamiento) **manda sobre todo**: apps excluidas, horario y "asegurar visibilidad" lo respetan.
- Bonus: como el tile ya no lanza actividades, la incompatibilidad de MIUI con `startActivityAndCollapse` (I-011) deja de aplicar aquí.

### B. Widget de pantalla de inicio
- **Miniatura del ring** dibujada con los colores del tema actual + arco de batería semántico + puntos.
- **🎲 Tema aleatorio** (misma mecánica que la app) · **Escena ▸** (recorre las escenas guardadas; sin escenas abre la app) · **tocar la miniatura** abre la configuración.
- Se redibuja solo al cambiar tema/escena (`RingSettings.applyTheme` → `AuroraWidget.updateAll`).

## 2. Verificación (MIUI 14)

| # | Prueba | Estado | Evidencia |
|---|---|---|---|
| 1 | Tile visible en el panel de Ajustes rápidos, **activo** con el ring visible | **PASS** | `01_qs_panel.png` |
| 2 | Toque 1: ring **oculto** (esquina limpia) + tile gris/inactivo | **PASS** | `02_ring_oculto_tras_tile.png`, `03_tile_inactivo.png` |
| 3 | Toque 2: ring **visible** de nuevo | **PASS** | `04_ring_visible_tras_tile.png` |
| 4 | Widget aparece en el selector de MIUI y se coloca en el escritorio | **PASS** | `16_intento_colocacion.png` (colocado) |
| 5 | Miniatura renderiza con tema actual (arco + puntos + glifo) | **PASS** | `16`, `17_widget_zoom.png` |
| 6 | 🎲 Tema aleatorio: cambia tema (prefs `theme_id=custom`), **redibuja el widget** y el ring en vivo | **PASS** | `17_widget_zoom.png`, `18_ring_tema_nuevo_zoom.png` |
| 7 | Escena ▸ sin escenas guardadas → abre la app | **PASS** | `mResumedActivity=MainActivity` |
| 8 | Tocar miniatura → abre la configuración | **PASS** | `mResumedActivity=MainActivity` |
| 9 | Fila "Mostrar el ring" en Comportamiento | Implementada (misma lógica que el tile; verificada por código) | — |

## 3. Incidencias
- **I-018 (corregida):** el receptor del widget estaba `android:exported="false"` y el launcher de MIUI **no lista widgets de receptores no exportados**. Corregido a `exported="true"` (las acciones son inocuas) + reinicio del launcher. El provider sí estaba registrado en el sistema (`dumpsys appwidget`).
- **MIUI-n (observación):** el servicio del overlay fue eliminado una vez en segundo plano por la gestión de batería de MIUI (tras la reinstalación sin abrir la app). Al abrir la app vuelve; candidato natural para la futura fase "vigilante MIUI".
- **Automatización:** el selector de widgets de MIUI cambia el orden de secciones en cada apertura y requiere arrastre con pulsación mantenida (`input motionevent`), no `input swipe`. Documentado para futuras pruebas.

## 4. Estado final
- Tile en Ajustes rápidos **ya añadido** al panel del Xiaomi por nosotros; el widget está colocado en la página 2 del escritorio con un tema aleatorio de prueba (puedes quitarlo o moverlo con normalidad).
- **Veredicto propuesto: COMPLETADA.**

---

# ANEJO — Validación en el Pixel 7 Pro (`29221FDH300G3F`) · 2026-12-15

| # | Prueba | Estado | Evidencia |
|---|---|---|---|
| 1 | Tile añadido al panel de Ajustes rápidos del Pixel (`cmd statusbar add-tile`) | **PASS** | `20`–`25` (búsqueda en el editor de tiles) |
| 2 | Toque 1: `ring_user_hidden=true` y ring oculto · Toque 2: `false` y ring visible | **PASS** | `26/27` + prefs |
| 3 | Widget en el selector del Pixel (búsqueda "Aurora" → "3×2 · Miniatura del ring con atajos de tema y escenas") | **PASS** | `32`, `33`, `39` |
| 4 | Widget colocado y renderizado completo (miniatura + título + botones) | **PASS** | `40`, `42_pixel_widget_zoom.png` |
| 5 | 🎲 Tema aleatorio desde el widget → `theme_id=custom` + redibujado | **PASS** | `41` + prefs |
| 6 | Escena ▸ desde el widget → aplicó "Favoritah" (`theme_id=aurora`) | **PASS** | `42` + prefs |
| 7 | Tocar la miniatura → abre la configuración | **PASS** | `mResumedActivity=MainActivity` |
| 8 | Gestos del ring reactivados (quedaron OFF por residuo de pruebas F16c) y toque verificado | **PASS** | `topResumedActivity=MainActivity` tras tocar el ring |

### Incidencias del anejo
- **I-019 (corregida):** en el Pixel el widget se colocó como **3×1** y la fila de botones quedaba recortada e intocable. Causa: `minHeight=80dp` insuficiente. Corregido a `minHeight=110dp` + `targetCellHeight=2`; colocación nueva → **3×2** con todo usable (los widgets ya colocados no cambian de celda: hay que quitarlos y volver a poner).
- **I-017 (recurrencia):** los gestos del ring quedaron en OFF en el Pixel por la carrera de caché de SharedPreferences durante las pruebas automatizadas (el proceso se auto-resucita con la caché vieja). Restaurado con reinicio limpio de proceso y verificado. En uso normal por UI esto no ocurre.
- Nota: en MIUI el widget funcionaba ya en 3×2 (MIUI ignora `targetCellHeight` y calcula por contenido).

### Estado final (ambos dispositivos)
- Tile y widget desplegados y verificados en **Xiaomi (MIUI 14)** y **Pixel 7 Pro (Android 17)**.
- **Veredicto: COMPLETADA.**
