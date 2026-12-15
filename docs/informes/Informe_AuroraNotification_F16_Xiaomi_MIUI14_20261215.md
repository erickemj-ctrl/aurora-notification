# Informe F16-Xiaomi — Despliegue y validación en Redmi Note 9 Pro (MIUI 14)

**Proyecto:** Aurora Notification · **Fase:** despliegue de F16/F16b/F16c en segundo dispositivo · **Fecha:** 2026-12-15
**Dispositivo:** Xiaomi Redmi Note 9 Pro (`bab28ac9`, Android 12 / MIUI Global 14.0.3)
**Build:** APK debug con todo F16–F16c (gestos opcionales, % opcional, horario, escenas, Acerca de…).

## 1. Despliegue MIUI
- `install -r` correcto ✅.
- Post-instalación obligatorio en MIUI aplicado: **superposición** (`appops set … SYSTEM_ALERT_WINDOW allow`), **accesibilidad** reactivada (`enabled_accessibility_services` + `accessibility_enabled 1`) y **cámara** concedida (linterna).
- Nota: `VIBRATE` no admite `pm grant` (permiso normal: ya viene concedido al instalar) — sin incidencia.

## 2. Verificación funcional

| # | Prueba | Estado | Evidencia |
|---|---|---|---|
| 1 | Ring visible sobre el escritorio en MIUI (arco de batería 55% + Wi‑Fi + puntos, zona segura bajo la barra de estado) | **PASS** | `02_ring_xiaomi.png` / `_zoom` |
| 2 | Pantalla de configuración completa (cabecera Aurora, `v0.1.0 · Lights dancing in the sky`, permisos con botones correctos: "Abrir ajustes" donde abre ajustes) | **PASS** | `01_config_xiaomi.png` |
| 3 | **Toque en el ring** → abre la configuración | **PASS** (`mResumedActivity = MainActivity`) | logs |
| 4 | **Mantener pulsado** → panel de acciones rápidas (▶/⏸ y linterna) | **PASS** | `04_acciones_rapidas_xiaomi.png` |
| 5 | Ocultado en apps excluidas | **N/A aquí**: la lista de apps ocultas está vacía en este dispositivo (instalación nueva; en el Pixel la configuró el usuario) — el ring se mantiene visible en Ajustes, comportamiento correcto según su config | `03_oculto_en_ajustes.png` |

## 3. Incidencias / notas
- **MIUI-n (conocida):** tras instalar o reiniciar, MIUI puede resetear "Dibujar sobre otras apps" y el auto‑arranque — la app ya muestra la nota MIUI en la pantalla de permisos.
- **Configuración pendiente en el Xiaomi (a elección del usuario):** apps ocultas (p. ej. el banco), escenas, horario "No molestar", posición del ring. Se trasfiere ajustando en la UI; las preferencias son por dispositivo.
- **Pendiente de prueba en mano:** efecto físico de la linterna del panel de acciones y la vibración háptica (no capturables por captura de pantalla).

## 4. Estado final
- Ambos dispositivos con la última versión. Sin cambios de código en esta fase (solo despliegue + evidencias).
- **Veredicto propuesto: COMPLETADA.**
