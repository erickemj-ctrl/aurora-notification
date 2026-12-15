# Informe F7 — Temas del ring y colores por nivel de batería

**Proyecto:** Aurora Notification · **Fase:** F7 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (autorización del usuario: "al ring vamos a añadirle temas… para la carga de 100 a 50 verde, de 50 a 25 amarillo y luego rojo… diferentes temas con colores para los puntos y eso")
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)

---

## 1. Resumen ejecutivo
- **Objetivo:** (a) color del arco de batería **semántico por nivel**; (b) **temas configurables** del ring con colores propios (puntos, glifos, glow, acentos).
- **Resultado:** implementado y verificado — niveles 70/35/15 % → **verde/amarillo/rojo** comprobados, y tema **Neón** aplicado con puntos cian y persistencia confirmada.
- **Veredicto propuesto:** **COMPLETADA.**

## 2. Comportamiento implementado
### 2.1 Colores de batería por nivel (semánticos, en todos los temas)
| Nivel | Color |
|---|---|
| 100–50 % | Verde `#50DC82` |
| 50–25 % | Amarillo `#FFC53D` |
| < 25 % | Rojo `#FF6B6B` |

Mientras carga se añade un **glow sutil del tema** (el color del arco sigue siendo el del nivel).

### 2.2 Temas del ring (selector en la app, persistente)
| Tema | Puntos | Glifos | Glow / acento |
|---|---|---|---|
| **Aurora** (defecto) | Blancos | Blancos | Verde Aurora `#57E6A6` |
| **Neón** | Cian `#35D9FF` | Blanco-cian | Cian → violeta |
| **Fiel Apple** | Blancos | Blancos | Blanco sutil (sin color) |
| **Violeta** | Violeta `#A78BFA` | Blanco-lila | Violeta `#EC85FF` |

- Añadir un tema nuevo = añadir un objeto `RingThemeData` a `RingTheme.ALL` (todo data-driven).
- El tema afecta también al **punto de reubicación** y a los títulos de las pantallas (acento).

## 3. Cambios realizados
| Archivo | Estado | Detalle |
|---|---|---|
| `app/.../RingTheme.kt` | Reescrito | `RingThemeData` + 4 temas + `batteryColorFor(pct)` + selección dinámica |
| `app/.../RingSettings.kt` | Modificado | Persistencia del tema (`ring_theme_id`) |
| `app/.../RingView.kt` | Reescrito | Colores leídos del tema en cada dibujo; arco por nivel; glow al cargar |
| `app/.../MainActivity.kt` | Modificado | Selector "Tema del ring" (4 botones + estado); acento dinámico |
| `app/.../ReubicarActivity.kt` | Modificado | Punto y título con acento del tema actual |
| `app/.../RingOverlayService.kt` | Modificado | Inicialización del tema persistido al arrancar |
| `strings.xml` | Modificado | `theme_title` |

## 4. Pruebas (Pixel 7 Pro)
| Prueba | Resultado | Evidencia |
|---|---|---|
| Batería 70 % → **verde** | **PASS** | `F7_20261215/capturas/070_bateria.png` + zoom |
| Batería 35 % → **amarillo** | **PASS** | `035_bateria_zoom.png` |
| Batería 15 % → **rojo** | **PASS** | `015_bateria_zoom.png` |
| Selector de temas visible (Aurora/Neón/Fiel Apple/Violeta) | **PASS** | `04_tema_neon_config.png` |
| Tema **Neón**: puntos en cian | **PASS** | `05_tema_neon_ring_zoom.png` |
| Persistencia del tema | **PASS** — `ring_theme_id = "neon"` en preferencias | `run-as` |
| Batería real restaurada tras la prueba | **PASS** — `dumpsys battery reset` | Log de sesión |

*Niveles de batería simulados con `dumpsys battery set level` (prueba controlada; restablecidos al terminar).*

## 5. Notas de diseño
- Los colores de nivel son SEMÁNTICA compartida por todos los temas (información, no decoración); los temas visten puntos, glifos, glow y acentos, tal como pediste.
- El degradado de carga de F6 se sustituyó por los colores de nivel (tu especificación manda); el glow conserva el toque neón al cargar.
- Estado al cerrar: tema **Neón** seleccionado en el Pixel (último probado); puedes cambiarlo en "Tema del ring".

## 6. Estado final y cierre
- Commit de esta fase.
- **Veredicto propuesto: COMPLETADA.**
- **Próximo paso sugerido (sin ejecutar):** prueba los 4 temas y dime si quieres ajustar tonos o añadir más temas (es añadir un objeto a la lista); pendientes menores: re-validación en Xiaomi y etiqueta `v0.1.0`.
