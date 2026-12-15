# Informe F4 — Reubicación del ring y acceso rápido

**Proyecto:** Aurora Notification · **Fase:** F4 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (autorización "F4 autorizada" + comportamiento "como lo describiste": el ring desaparece mientras se arrastra y reaparece al soltar)
**Dispositivos:** Pixel 7 Pro (pruebas principales) y Xiaomi Redmi Note 9 Pro (tile)
**Backup previo:** `backups\F4_20261215_0006\` (15 archivos, hashes verificados)

---

## 1. Resumen ejecutivo
- **Objetivo:** (a) pantalla "Reubicar" con mini-pantalla del móvil, nombre del dispositivo y punto arrastrable; al soltar, el ring reaparece en esa posición. (b) Acceso directo en acciones rápidas (tile).
- **Resultado:** (a) **PASS completo** en Pixel (arrastre → guardado → reaparición → restablecer). (b) Tile **COMPLETADA CON RESERVAS**: implementado, registrado y renderizado en MIUI, con el click disparándose, pero con el lanzamiento de la pantalla bloqueado por MIUI; en el build del Pixel no se renderiza en el paginador.
- **Veredicto propuesto:** **COMPLETADA CON RESERVAS.**

## 2. Cambios realizados
| Archivo | Estado | Motivo |
|---|---|---|
| `app/.../ReubicarActivity.kt` | Nuevo | Mini-pantalla (proporción real + nombre del dispositivo) + punto arrastrable + restablecer |
| `app/.../ReubicarTileService.kt` | Nuevo | Tile de acciones rápidas (estado robusto en onTileAdded/onStartListening) |
| `app/.../RingSettings.kt` | Modificado | Posición relativa (fracción 0..1) persistente + restablecer |
| `app/.../RingEvents.kt` | Modificado | `onRingVisibility` (ocultar/mostrar durante la reubicación) |
| `app/.../RingOverlayService.kt` | Modificado | `applyRingPosition()` (esquina por defecto o posición relativa) |
| `app/.../MainActivity.kt`, `strings.xml`, `AndroidManifest.xml` | Modificados | Botón "Reubicar ring", textos, activity + servicio tile |

**Decisiones:** posición como fracción relativa (funciona con cualquier tamaño de pantalla); punto con radio de agarre de 48 dp; botón "Restablecer posición" (vuelve a la esquina superior derecha); sin permisos nuevos.

## 3. Pruebas

| Prueba | Dispositivo | Resultado | Evidencia |
|---|---|---|---|
| Pantalla Reubicar: mini-pantalla + **nombre del dispositivo** + punto | Pixel | **PASS** ("Dispositivo: Google Pixel 7 Pro") | `F4_20261215/capturas/02_reubicar_layout.png` |
| Ring oculto durante la reubicación | Pixel | **PASS** | `02_reubicar_layout.png` |
| **Arrastre del punto** → posición guardada | Pixel | **PASS** — prefs (0.350, 0.600) exacto | `run-as` + `05_punto_movido.png` |
| **Ring reaparece en la nueva posición** al soltar | Pixel | **PASS** (centro-izquierda del launcher + toast) | `06_ring_reubicado.png` |
| **Restablecer posición** | Pixel | **PASS** — prefs sin posición (vuelve a la esquina) | `run-as` |
| Tile registrado y enlazado por SystemUI | Ambos | **PASS** (`ServiceRecord c:com.android.systemui`) | Log de sesión |
| **Tile visible en el panel de acciones rápidas** | Xiaomi | **PASS** — "Reubicar ring" con icono | `16_tile_xiaomi.png` |
| **Click del tile** se dispara | Xiaomi | **PASS** (`tileView: click custom(...)` en log) | Log de sesión |
| Tile abre la pantalla Reubicar | Xiaomi | **NO VERIFICADO** — MIUI bloquea el arranque de actividades desde segundo plano (MIUI-5). Requiere permiso manual "Mostrar ventanas emergentes en segundo plano" | Log + README |
| Tile renderiza en el paginador QS | Pixel | **NO** — quirk del build Android 17 (CP4A.261205.008.B2): el tile queda registrado pero no se dibuja en el paginador | `10-15_*.png` |

## 4. Incidencias
- **I-008** (media, corregida): el `ScrollView` interceptaba el arrastre del punto (el gesto se cancelaba a los pocos píxeles). Corregido con `requestDisallowInterceptTouchEvent` y eliminando el ScrollView (el mapa se limita al 58% del alto).
- **I-009** (media, corregida): la barra de acción tapaba el título y el nombre del dispositivo. Corregido con tema `NoActionBar` en la actividad.
- **I-010** (media, abierta — limitación de plataforma): el tile no abre la pantalla en MIUI sin permiso especial de ventanas emergentes (guía documentada); y no se renderiza en el paginador del build Android 17 del Pixel (ambos, fuera del control de la app).

## 5. Estado final y cierre
- Commits de esta fase. Dispositivos restaurados (ring activo en ambos).
- **Veredicto propuesto: COMPLETADA CON RESERVAS** (tile: parcial por limitaciones de plataforma documentadas).
- **Próximo paso recomendado (sin ejecutar):** probar el tile tras conceder en MIUI "Mostrar ventanas emergentes en segundo plano"; considerar futura mejora de accesos (atajo de pantalla completa tipo burbuja) si el tile resulta limitado.
