# Informe F18 — Widgets rediseñados: compactos, ring fiel y nuevas funciones

**Proyecto:** Aurora Notification · **Fase:** F18 (feedback del usuario) · **Fecha:** 2026-12-15
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)
**Backup previo:** `backups\_SNAPSHOT_PRE_F18_20261215_1349` (63 archivos + `SHA256.txt`).
**Solicitud del usuario:** widget más pequeño, ring que se parezca al real, quitar el título y crear más widgets con diferentes funciones.

## 1. Cambios

### A. Widget "Aurora ring" — rediseñado
- **Sin título** y en formato **horizontal compacto** (ring a la izquierda, dos atajos apilados a la derecha): ocupa media altura del anterior.
- **Miniatura fiel del ring** (`WidgetCommon.drawRing`): arco de batería con color semántico + pista + **glifo Wi‑Fi central (2 arcos + punto)** + **4 puntos de señal en el arco inferior interior** (3 encendidos + 1 apagado, como el ring en vivo). Se redibuja con el tema y la batería reales.
- Redimensionable en ambos ejes (`resizeMode="horizontal|vertical"`).

### B. Widget nuevo "Aurora Interruptor" (3×1)
- **Muestra/oculta el ring de un toque** desde el escritorio (misma lógica que el tile). El texto refleja el estado: "Ocultar ring" / "Mostrar ring".

### C. Widget nuevo "Aurora Acciones" (3×1)
- **▶ / ⏸** (reproducir/pausar la media activa) y **Linterna** — sin abrir la app. Usa el estado del servicio del ring (`RingEvents.onQuickMedia/onQuickTorch`, nuevos).

## 2. Verificación (Pixel)

| # | Prueba | Estado | Evidencia |
|---|---|---|---|
| 1 | Widget ring re-renderizado compacto y sin título, con ring fiel (Wi‑Fi + puntos + arco) | **PASS** | `01`, `03`, `15` |
| 2 | Interruptor: toque 1 → `user_hidden=true` · toque 2 → `false` (texto cambia) | **PASS** | `16` + prefs |
| 3 | 🎲 Tema en el widget ring → `theme_id=custom` | **PASS** | prefs |
| 4 | Acciones: ▶/⏸ y Linterna responden sin crashes (doble toque de prueba = sin efecto neto) | **PASS** | proceso vivo + `17` |
| 5 | Los tres widgets aparecen en el selector ("Ring en miniatura…", "Muestra u oculta el ring de un toque", acciones) y se colocan | **PASS** | `06`, `14`, `15` |

## 3. Cambios técnicos
`WidgetCommon.kt` (nuevo: dibujo del ring, tema, batería, PendingIntents, `updateAll` de los 3 widgets) · `AuroraWidget.kt` (compacto) · `AuroraToggleWidget.kt` y `AuroraActionsWidget.kt` (nuevos) · layouts `widget_aurora/toggle/actions.xml` · 3 `appwidget-provider` · `RingEvents` (+`onQuickMedia/onQuickTorch`) · `RingOverlayService` (cableado de acciones) · `RingSettings.applyTheme` → `WidgetCommon.updateAll` · manifiesto (2 receptores nuevos).

## 4. Incidencias
- El **redimensionado automático** de un widget ya colocado no cuadriculó a 1 fila en el Pixel (limitación del launcher); solucionado quitando y volviendo a colocar. Los widgets nuevos entran ya con su tamaño correcto (3×1 / 4×1).
- Automatización de colocación de widgets en el Pixel Launcher: el menú contextual se desplaza según dónde se mantenga pulsado y las vistas previas abren la app al tocarlas; se documenta para futuras pruebas (verificar coordenadas por captura antes de arrastrar).

## 5. Estado final
- Tres widgets desplegados y probados en el Pixel. Ring actual en tema personalizado (prueba 🎲).
- **Veredicto propuesto: COMPLETADA.** Pendiente: replicar la prueba en el Xiaomi cuando se conecte (MIUI ya validó la base del widget en F17).

---

# ANEJO — Validación en el Xiaomi Redmi Note 9 Pro (MIUI 14) · 2026-12-15

| # | Prueba | Estado | Evidencia |
|---|---|---|---|
| 1 | Los tres widgets aparecen en el selector de MIUI y se colocan (drag con pulsación mantenida) | **PASS** | `20`, `21`, `22` |
| 2 | Widget Ring: compacto, sin título, miniatura fiel (Wi‑Fi + puntos + arco) | **PASS** | `20_xiaomi_w1_ring.png` |
| 3 | Interruptor: toque 1 → `user_hidden=true` · toque 2 → `false` | **PASS** | `21` + prefs |
| 4 | 🎲 Tema → `theme_id=custom` | **PASS** | `23` + prefs |
| 5 | Widget Acciones renderizado (▶/⏸ + Linterna) | **PASS** | `22_xiaomi_w3_acciones.png` |

Notas: MIUI ordena el selector de widgets de forma distinta en cada apertura (barrido por texto con `uiautomator`); el arrastre exige `input motionevent` con pulsación mantenida (igual que F17). Los tres widgets quedan colocados en la página 1 del escritorio del Xiaomi — se pueden mover/quitar con normalidad.

### Estado final (ambos dispositivos)
- **Veredicto: COMPLETADA** — F18 validada en Pixel y Xiaomi.
