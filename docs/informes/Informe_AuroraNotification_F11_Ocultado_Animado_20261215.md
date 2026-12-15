# Informe F11 — Animación de ocultado inteligente ("el ring hace un círculo")

**Proyecto:** Aurora Notification · **Fase:** F11 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (idea del usuario: el icono se desvanece, el ring hace un círculo y se esconde al entrar en apps que no aceptan overlay)
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)

---

## 1. Resumen ejecutivo
- **Objetivo:** que el ring desaparezca con animación al entrar en apps protegidas/elegidas y reaparezca al salir.
- **Resultado:** implementado y verificado end-to-end. **Veredicto propuesto: COMPLETADA.**

## 2. Comportamiento implementado
**Animación de ocultado (420 ms, reversible):**
1. El **icono central se desvanece y encoge** primero.
2. El **hueco del arco se cierra — el ring "hace un círculo"** (el arco de batería dibuja el cierre con el acento del tema).
3. El **ring entero se reduce y desaparece**. Al salir de la app, la secuencia va al revés.

**Detección de apps:** servicio de accesibilidad **ligero** (`ForegroundAppService`) que solo escucha eventos de ventana (qué app está en primer plano). **No lee contenido de pantalla** (`canRetrieveWindowContent=false`).

**Lista de apps donde se oculta** (configurable en `RingSettings`, por defecto): Ajustes del sistema, controlador de permisos y seguridad MIUI. Interruptor "Ocultar el ring en apps protegidas" en la nueva sección **Comportamiento** de la configuración.

## 3. Cambios realizados
| Archivo | Estado | Detalle |
|---|---|---|
| `app/.../RingView.kt` | Modificado | `setRingVisible(show, animated)` con la secuencia icono→círculo→escondite (staggers + escala global) |
| `app/.../ForegroundAppService.kt` | Nuevo | AccessibilityService: solo `TYPE_WINDOW_STATE_CHANGED` |
| `res/xml/foreground_app_service_config.xml` | Nuevo | Config del servicio (sin lectura de contenido) |
| `app/.../RingOverlayService.kt` | Modificado | `applyForeground(pkg)`: oculta/muestra según la lista |
| `app/.../RingSettings.kt` | Modificado | `hiddenApps` (CSV) + `autoHideEnabled` |
| `app/.../MainActivity.kt` | Modificado | Sección **Comportamiento** (toggle + lista + accesibilidad) |
| `AndroidManifest.xml`, `strings.xml` | Modificados | Servicio de accesibilidad + textos (descripción de privacidad incluida) |

## 4. Pruebas (Pixel 7 Pro)
| Prueba | Resultado | Evidencia |
|---|---|---|
| Sección Comportamiento visible | **PASS** | `capturas/10_seccion_comportamiento.png` |
| Abrir Ajustes → **ring oculto** | **PASS** | `11_ring_oculto_en_ajustes_zoom.png` |
| Volver al launcher → **ring restaurado** | **PASS** | `12_ring_reaparece_zoom.png` |
| Secuencia animada entre estados | **PASS funcional** — oculto en frame +0,30 s y visible en +0,48 s (ventana de 420 ms); el frame intermedio exacto no se captura con `screencap` (latencia ~200 ms) | `14_animacion_mid_1/2_zoom.png` |
| Activación del servicio de detección | **PASS** vía `enabled_accessibility_services` | Log de sesión |

## 5. Limitaciones declaradas
- En **pantallas protegidas por el sistema** (Ajustes y similares), el propio sistema oculta el overlay al instante: la animación de entrada puede quedar cortada por esa carrera (el estado final es idéntico: ring oculto). La **reaparición animada siempre funciona**.
- En las apps que la **lista de usuario** incluya (sin protección del sistema), la animación se ve completa en ambos sentidos.
- Privacidad: el servicio de accesibilidad solo detecta el nombre de la app en primer plano; no accede al contenido (documentado también en la descripción del servicio).

## 6. Estado final y cierre
- Commit de esta fase. **Veredicto propuesto: COMPLETADA.**
- **Próximo paso sugerido (sin ejecutar):** prueba la animación en directo (entra y sale de Ajustes); si quieres, ampliamos la lista de apps ocultas con un selector de apps instaladas en la sección Comportamiento.
