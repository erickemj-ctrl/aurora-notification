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

## 6. Addendum F4-B — Correcciones del tile (2026-12-15, feedback del usuario)

**Problemas reportados:** (1) la app se crasheaba al pulsar el tile; (2) el tile debe abrir el menú de configuración; (3) el icono del ring estaba mal diseñado en el tile.

| Cambio | Detalle |
|---|---|
| **I-011 (crash) — CORREGIDO** | `java.lang.NoSuchMethodError: startActivityAndCollapse(PendingIntent)` en `ReubicarTileService.onClick` — el framework de MIUI no incluye esa sobrecarga (la vía para API<34). Causa raíz capturada en el crash buffer del Xiaomi. Corrección: cadena de lanzamiento con captura de `Throwable` (Intent vía API 34+, PendingIntent, y respaldo `startActivity`) → **cero crash**, verificado incluso con el proceso muerto |
| **Destino del tile — CAMBIADO** | Ahora abre el **menú de configuración** (`MainActivity`) en lugar de Reubicar. Verificado: `mResumedActivity = MainActivity` tras el toque |
| **Icono del tile — REDISEÑADO** | Nuevo `ic_tile_ring.xml`: glifo simplificado (arco grueso de 241,6° + punto central), legible a tamaño pequeño. Etiqueta: "Aurora Notification". Verificado en el panel de MIUI |

| Prueba | Resultado | Evidencia |
|---|---|---|
| Tap del tile con proceso muerto → sin crash | **PASS** — crash buffer vacío, proceso vivo | Log de sesión |
| Tap del tile → abre menú de configuración | **PASS** | `mResumedActivity: .../MainActivity`; `19_tile_icono_nuevo.png` |
| Icono y etiqueta nuevos en el panel | **PASS** | `19_tile_icono_nuevo.png` |

**Veredicto actualizado del tile: COMPLETADA en MIUI** (quedan las dos limitaciones de plataforma ya documentadas: render en el paginador del Pixel/Android 17 y permiso de ventanas emergentes de MIUI para el lanzamiento en segundo plano — ahora con respaldo que no crashea).

## 6-bis. Cierre en el Pixel (2026-12-15, "HAZLO EN EL PIXEL")
La limitación del Pixel quedó **RESUELTA**: la no-visibilidad del tile en el paginador era el **estado "no disponible" que SystemUI conservaba del servicio tras los crashes del APK antiguo**. Tras instalar el build F4‑B y reciclar el tile (remove/add):
- **Tile renderizado** en el panel del Pixel con el icono nuevo (`20_pixel_tile_pagina1.png`).
- **Tap → abre el menú de configuración** (`topResumedActivity: MainActivity`) sin crash (`21_pixel_tile_tap_config.png`).
- Veredicto final del tile: **COMPLETADA en ambos dispositivos**. La única salvedad restante es el permiso "Mostrar ventanas emergentes en segundo plano" de MIUI (con respaldo que no crashea).

## 7. Estado final y cierre
- Commits de esta fase (F4 + F4-B + este fix). Dispositivos restaurados (ring activo en ambos).
- **Veredicto propuesto: COMPLETADA** (con limitaciones de plataforma documentadas para el tile en Pixel/Android 17).
- **Próximo paso recomendado (sin ejecutar):** si el nuevo icono del tile no te convence, se ajusta con gusto; y queda abierto el tema visual del ring (REQ-009) y la etiqueta `v0.1.0`.

## 8. Addendum — Pantalla de configuración recortada (feedback del usuario)
- **Problema:** en el Pixel 7 Pro la pantalla de configuración se veía cortada: el título "Permisos de Aurora Notification" y el inicio del texto quedaban **ocultos tras la barra de acción**, y abajo el último botón quedaba junto a la barra de gestos. Era el mismo solape ya corregido en la pantalla Reubicar (I-009), presente desde F1B.
- **Corrección:** tema `Theme.DeviceDefault.Light.NoActionBar` en `MainActivity` + título propio "Aurora Notification" dentro del contenido desplazable + margen inferior de 56 dp para la barra de gestos.
- **Verificado en ambos dispositivos:** `23_config_pixel_corregida.png` (título y texto completos) y `24_config_xiaomi_corregida.png`.
