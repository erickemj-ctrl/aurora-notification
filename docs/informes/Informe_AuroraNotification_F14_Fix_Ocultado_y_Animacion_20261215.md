# Informe F14 — Fix del ocultado + animación más lenta

**Proyecto:** Aurora Notification · **Fase:** F14 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (feedback del usuario: "hay una app elegida para que se oculta y no se oculta" + "que la animación sea un poco más lenta")
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)

---

## 1. Resumen ejecutivo
- **Problema 1 (ocultado):** la app elegida (`dom.com.bankingly.DO_CoopSanJose`) no ocultaba el ring. **Causa raíz: el servicio de detección de accesibilidad estaba desactivado** — la reinstalación de la app lo resetea (patrón ya documentado en MIUI‑1/F12). La lista de apps y el interruptor estaban correctos.
- **Solución:** reactivación + **aviso claro en la app** para que nunca vuelva a pasar desapercibido + nota en la descripción del permiso.
- **Problema 2 (animación):** demasiado rápida para apreciarse → **de 460 ms a 750 ms**.
- **Veredicto propuesto: COMPLETADA.**

## 2. Cambios realizados
| Archivo | Detalle |
|---|---|
| `RingView.kt` | Duración de la animación 460 → **750 ms** |
| `MainActivity.kt` | Estado de la detección de apps: **"⚠ Desactivado — el ocultado automático NO funcionará"** (visible de un vistazo) |
| `strings.xml` | La descripción del permiso avisa: "Tras instalar o actualizar la app, comprueba que siga activado" |

## 3. Pruebas (Pixel 7 Pro)
| Prueba | Resultado | Evidencia |
|---|---|---|
| Abrir **DO Coop San José** (app elegida por el usuario) → ring oculto | **PASS** | `capturas/24_oculto_en_banco_zoom.png` |
| Animación de desdoblado a 750 ms | **PASS** — frame intermedio capturado (arco naciendo del punto, ~25% de despliegue) | `25_desdoblado_lento_m1_zoom.png` |
| Estados finales (oculto/visible) | **PASS** | capturas 24/25 |

## 4. Lección del caso (para el usuario)
- El **ocultado automático depende del servicio de detección** (Ajustes → Accesibilidad → Aurora). **Cada vez que se actualiza o reinstala la app, Android lo desactiva**: hay que volver a encenderlo. Ahora la app lo muestra con ⚠ en *Comportamiento* para que se vea al instante.
- Estados al cerrar: detección **activada** (reactivada para la prueba), auto-hide ON, tu app del banco sigue en la lista.

## 5. Estado final y cierre
- Commit de esta fase. **Veredicto propuesto: COMPLETADA.**
- **Próximo paso sugerido (sin ejecutar):** abre la app del banco para verlo en acción (sin ring) y pulsa "Iniciar ring" tras "Detener ring" para disfrutar del desdoblado a 750 ms.
