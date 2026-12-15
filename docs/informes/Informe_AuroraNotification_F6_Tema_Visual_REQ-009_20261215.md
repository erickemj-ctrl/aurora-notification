# Informe F6 — Tema visual (REQ-009)

**Proyecto:** Aurora Notification · **Fase:** F6 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (decisión del usuario: "las primeras dos opciones" = A Aurora neón + B réplica fiel Apple, combinadas)
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)

---

## 1. Resumen ejecutivo
- **Objetivo (REQ-009, último requisito pendiente):** definir y aplicar el tema visual.
- **Combinación aplicada:**
  - **B) Réplica fiel Apple** como estructura: arco + 4 puntos + glifos blancos (la anatomía de la referencia, intacta).
  - **A) Aurora neón** como piel: degradado **verde Aurora → cian** en el arco de carga, **glow sutil**, punto de Reubicar en verde Aurora y **pantallas de la app en oscuro** con títulos en acento neón.
- **Resultado:** implementado y verificado en el Pixel. **Veredicto propuesto: COMPLETADA** (REQ-009 queda CERRADO salvo ajustes de gusto).

## 2. Cambios realizados
| Archivo | Estado | Detalle |
|---|---|---|
| `app/.../RingTheme.kt` | Nuevo | **Todos los colores del producto centralizados** en tokens (glifos, batería, señal, acentos, glow, pantallas, mockup). Cambiar un tono = cambiar una línea |
| `app/.../RingView.kt` | Modificado | Colores desde `RingTheme`; carga con `LinearGradient` verde→cian; glow sutil (trazo ancho translúcido) tras el arco de carga |
| `app/.../ReubicarActivity.kt` | Modificado | Colores del mockup/punto desde `RingTheme`; título en acento; **fix I-012** (ver §4) |
| `app/.../MainActivity.kt` | Modificado | Título "Aurora Notification" en verde Aurora; títulos de sección en texto primario |
| `AndroidManifest.xml` | Modificado | Ambas actividades en `Theme.DeviceDefault.NoActionBar` (oscuro) |

## 3. Pruebas (Pixel 7 Pro)
| Prueba | Resultado | Evidencia |
|---|---|---|
| Pantalla de configuración en oscuro + título Aurora | **PASS** | `F6_20261215/capturas/01_config_tema_oscuro.png` |
| Reubicar en oscuro + mockup + punto Aurora | **PASS** | `02_reubicar_tema_oscuro.png` |
| **Degradado de carga** (verde Aurora→cian) + glow sutil en el ring | **PASS** (visible sobre el launcher, batería cargando) | `03_ring_degradado_carga.png` |
| Estructura fiel conservada (arco + 4 puntos + glifos blancos sin carga) | **PASS** | capturas 01/03 |
| Xiaomi (re-validación del tema) | **NO EJECUTADA** — dispositivo no conectado (cambios solo cosméticos) | — |

## 4. Incidencias
- **I-012 (media, CORREGIDA):** al salir de la pantalla Reubicar con HOME sin pulsar "Listo", el ring **quedaba oculto** (solo se restauraba al destruirse la actividad). Corregido con el ciclo de vida: ocultar en `onResume`, restaurar en `onPause`. Verificado: el ring reaparece al volver al launcher (`03_ring_degradado_carga.png`).

## 5. Notas de diseño
- El degradado y el glow se aplican **solo durante la carga** (acento Aurora); con batería normal el ring queda monocromo fiel a la referencia.
- Paleta: verde Aurora `#57E6A6`, cian `#35D9FF`, violeta `#A78BFA` (disponible como toque futuro), fondo `#101418`, pantalla del mockup `#121A22`.
- REQ-009 pasa de **Pendiente → CERRADO** en la matriz de requisitos.

## 6. Estado final y cierre
- Commit de esta fase. **Todos los requisitos del proyecto quedan cumplidos** (REQ-001…009).
- **Veredicto propuesto: COMPLETADA.**
- **Próximo paso sugerido (sin ejecutar):** tu visto bueno al tema (¿más/menos glow, otros tonos?); pendientes menores: re-validación en Xiaomi cuando se conecte, y la etiqueta `v0.1.0` para marcar el hito.
