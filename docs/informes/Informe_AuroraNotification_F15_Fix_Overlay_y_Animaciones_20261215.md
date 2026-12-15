# Informe F15 — Fix apps bancarias (overlay real) + animaciones configurables

**Proyecto:** Aurora Notification · **Fase:** F15 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (feedback del usuario: la app bancaria sigue detectando overlay; añadir velocidad de animación seleccionable y sección de animaciones elegibles)
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)

---

## 1. Resumen ejecutivo
- **Problema:** la app elegida (banco) seguía detectando el overlay y no abría. **Causa raíz:** el ocultado anterior solo dejaba de *dibujar* el ring; la **ventana de superposición seguía existiendo**, y las apps bancarias detectan la ventana (no el dibujo).
- **Solución:** al ocultar el ring, se **retira la ventana del overlay** del WindowManager (sin ventana → nada que detectar); al salir, se re-adjunta y entra animada. **Verificado: dentro del banco `mAlertWindows={}` (cero ventanas de superposición).**
- Además: **sección "Animaciones"** con 4 estilos elegibles + velocidad (Rápida/Normal/Lenta) + botón "Probar animación".
- **Veredicto propuesto: COMPLETADA.**

## 2. Funcionalidad
### 2.1 Fix del overlay (apps bancarias)
- Ocultar = animación de salida → **`removeView` de la ventana**. Mostrar = **`addView`** → animación de entrada.
- Los estados se siguen actualizando mientras está desmontado (el ring reaparece al día).

### 2.2 Animaciones elegibles (sección "Animaciones")
| Estilo | Descripción |
|---|---|
| **Desdoblado** | Nace de un punto y se desdobla como un círculo (el default) |
| **Suave** | Fundido con escala suave |
| **Círculo** | El icono se desvanece y el hueco se cierra como un círculo (estilo F11) |
| **Rebote** | Entrada con rebote elástico |

- **Velocidad seleccionable:** Rápida (420 ms) · Normal (750 ms) · Lenta (1200 ms).
- **"Probar animación"** para ver el estilo al instante sin salir de la app.
- Todo persistente y aplicable en vivo.

## 3. Cambios realizados
| Archivo | Detalle |
|---|---|
| `RingOverlayService.kt` | `ensureWindowAttached()`/`detachWindow()` + `applyForeground` con retiro de ventana al ocultar |
| `RingView.kt` | 4 estilos de animación parametrizados + duración configurable + callback de fin |
| `RingSettings.kt` | `animStyle` + `animSpeed` persistidos |
| `RingEvents.kt` | `onPreviewAnimation`, `onEnsureVisible` |
| `MainActivity.kt` | Sección Animaciones (estilos + velocidad + probar); asegurar visibilidad al abrir la app |
| `strings.xml` | Textos |

## 4. Pruebas (Pixel 7 Pro)
| Prueba | Resultado | Evidencia |
|---|---|---|
| **Dentro del banco: cero ventanas de superposición** (`mAlertWindows={}`) | **PASS** | Log `dumpsys window` |
| En el launcher: ventana del overlay presente | **PASS** | Log |
| Ring oculto dentro del banco / restaurado fuera | **PASS** | `26_banco_sin_overlay.png` |
| Sección Animaciones (4 estilos + 3 velocidades + probar) | **PASS** | `27_seccion_animaciones.png` |
| Velocidad por defecto: Normal (750 ms) | **PASS** | — |

## 5. Nota para el usuario
La mayoría de apps bancarias detectan la **ventana** de superposición: ahora ya no existe mientras el ring está oculto en la app seleccionada. Si tu banco aun así se bloqueara, usará otro método (p. ej. comprobar el *permiso* de superposición, no la ventana) — en ese caso solo ayudaría desactivar el permiso "Dibujar sobre otras apps" manualmente mientras usas el banco, algo que haría desaparecer el ring por completo. Pruébalo y me dices.

## 6. Estado final y cierre
- Commit de esta fase. **Veredicto propuesto: COMPLETADA.**
- **Próximo paso sugerido (sin ejecutar):** abre la app del banco y confirma que ya deja entrar; y prueba los 4 estilos de animación con "Probar animación".
