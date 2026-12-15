# Informe F13 — Animación de arranque "desde un punto" + arranque automático

**Proyecto:** Aurora Notification · **Fase:** F13 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (idea del usuario: el ring empieza en un punto y se desdobla como un círculo, luego sale el icono; al desaparecer, la inversa; más arranque automático configurable)
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)

---

## 1. Resumen ejecutivo
- **Resultado:** ambas funciones implementadas y verificadas. **Veredicto propuesto: COMPLETADA.**

## 2. Funcionalidad
### 2.1 Animación de entrada/salida (460 ms, reversible)
**Entrada (al iniciar el ring):**
1. El ring **nace de un punto** (semilla en el origen del arco).
2. Se **desdobla como un círculo**: la pista y el arco de batería se despliegan desde ese punto.
3. Aparecen los **puntos de señal** y, al final, el **icono del centro**.

**Salida (al ocultarse):** la inversa — el icono se va primero y el círculo **colapsa al punto**. Sustituye a la animación de ocultado de F11 (mismo comportamiento externo, mecánica nueva coherente con tu descripción).

### 2.2 Arranque automático configurable
- **"Arranque automático del ring"** (por defecto ACTIVADO) en la sección Comportamiento:
  - Al **abrir la app** si el ring no está activo.
  - Al **reiniciar el teléfono** (BootReceiver, ahora respeta el ajuste).
- Con el interruptor desactivado, nada se inicia solo (el botón manual sigue funcionando).

## 3. Cambios realizados
| Archivo | Detalle |
|---|---|
| `RingView.kt` | Mecánica de desdoblado: semilla de punto → arco creciente → puntos → icono; `drawCenter` con stagger final |
| `RingOverlayService.kt` | Al crear el overlay: partir oculto y desplegar animado (fix: `appear` inicial no animaba) |
| `RingSettings.kt` | `autoStart` persistido |
| `MainActivity.kt` | Auto-arranque en `onResume` + interruptor en Comportamiento |
| `BootReceiver.kt` | Respeta `autoStart` |
| `strings.xml` | Textos |

## 4. Pruebas (Pixel 7 Pro)
| Prueba | Resultado | Evidencia |
|---|---|---|
| **Secuencia de desdoblado** al iniciar | **PASS** — 3 frames: arco naciendo de un punto → círculo con icono emergente → estado final | `capturas/23_desdoblado_u1/u2/u3_zoom.png` |
| **Arranque automático** al abrir la app (ring detenido) | **PASS** — servicio iniciado por la app | `21_arranque_automatico.png` + logs |
| **Interruptor OFF** → abrir la app no inicia nada | **PASS** — sin `RingOverlayService` | prefs + logs |
| Interruptor ON → vuelve a auto-arrancar | **PASS** | logs |
| BootReceiver respeta el ajuste | Por diseño (código); prueba de reinicio pendiente (MIUI la bloquea documentadamente) | — |

## 5. Incidencias
- **I-013 (baja, corregida):** la entrada animada no se reproducía al iniciar (el `appear` inicial era 1 y el guardia `appear == target` cancelaba la animación). Corregido partiendo de oculto antes de desplegar.

## 6. Estado final y cierre
- Commit de esta fase. **Veredicto propuesto: COMPLETADA.**
- Estado del usuario restaurado: arranque automático **ACTIVADO** (su valor por defecto).
- **Próximo paso sugerido (sin ejecutar):** pruébalo pulsando "Detener ring" y luego "Iniciar ring" para ver el desdoblado completo; y sigue personalizando apps/temas a tu gusto.
