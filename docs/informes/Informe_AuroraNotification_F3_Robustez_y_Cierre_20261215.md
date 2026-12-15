# Informe F3 — Robustez MIUI, I-005, licencia y cierre

**Proyecto:** Aurora Notification · **Fase:** F3 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (autorización "F3 autorizada" + alcance confirmado: I-005 incluido, música en Xiaomi con ayuda del usuario)
**Dispositivos:** Xiaomi Redmi Note 9 Pro (`bab28ac9`, Android 12/MIUI 14) y Pixel 7 Pro (`29221FDH300G3F`)
**Backup previo:** `backups\F3_20261214_2339\` (14 archivos, hashes verificados)

---

## 1. Resumen ejecutivo
- **Resultado:** I-005 corregido y verificado; música validada en el Xiaomi (reserva cerrada); supervivencia en segundo plano **PASS con creces** (>12 h); LICENSE y README entregados; manifiesto revisado. **Prueba de reinicio: FAIL por restricción de MIUI** (documentado con guía de usuario).
- **Veredicto propuesto:** **COMPLETADA CON RESERVAS** (reserva: autoarranque tras reinicio en MIUI y medida de batería no cuantitativa).
- **¿Se modificó el proyecto?** Sí (autorizado).

## 2. Pruebas

| Prueba | Dispositivo | Resultado | Evidencia |
|---|---|---|---|
| **I-005**: al pausar música, el icono de la app no pisa el centro | Xiaomi | **PASS** — volvió directo a Wi-Fi; capturas a 1 s y 3 s idénticas | `F3_20261214/capturas/03_i005_pausa_1s.png` (y 3s) |
| **Nota musical con música real** (reserva pendiente) | Xiaomi | **PASS** | `02_nota_musical_xiaomi.png` |
| Reanudación → nota restaurada | Xiaomi | **PASS** | `04_nota_reanudada.png` |
| **Supervivencia 2.º plano** (plan: 30 min; real: **>12 h** con pantalla apagada) | Xiaomi | **PASS** — el mismo `ServiceRecord` siguió activo (`isForeground=true`) | Log de sesión + `05_ring_tras_12h.png` |
| Wake locks de la app | Xiaomi | **PASS** — ninguno desde el reset | `dumpsys batterystats` |
| Medida de batería (mAh) | Xiaomi | **NO OBTENIDA** — Android 12/MIUI no expone estimación de potencia y el dispositivo estuvo cargando toda la ventana (medición por nivel invalidada) | Limitación documentada |
| **Reinicio del dispositivo** → autoarranque del ring | Xiaomi | **FAIL (MIUI)** — MIUI no entregó `BOOT_COMPLETED`/resetó el permiso de overlay (`ignore` tras reboot). El BootReceiver es correcto (guarda si no hay permiso). Con el permiso reactivado y arranque manual, todo funciona | Log de sesión; README/onboarding actualizados con guía |
| I-005 implementación (código) | — | Solo notificaciones nuevas muestran icono; apps con sesión multimedia excluidas | `RingOverlayService.showNotificationIcon` |
| LICENSE Apache-2.0 + README | — | **PASS** (permisos, privacidad, notas MIUI documentadas) | `LICENSE`, `README.md` |
| Manifiesto revisado | — | **PASS** — 9 permisos justificados, sin `INTERNET` | Informe F1B §6 |

## 3. Hallazgos MIUI (actualización del registro)
- **MIUI-2 (ampliado):** el permiso de overlay se resetea al **reinstalar** y al **reiniciar**; además, MIUI puede revocarlo tras concesiones por `appops` en la misma sesión. Mitigación: guía visible en el onboarding + README (permiso manual en MIUI).
- **MIUI-4 (nuevo):** `BOOT_COMPLETED` no llega a la app sin autoarranque explícito en el Centro de Seguridad; y sin permiso de overlay el BootReceiver no arranca el ring por diseño (evita estado roto).
- **MIUI-5 (nuevo):** MIUI bloquea el arranque de actividades desde segundo plano (afecta al tile de acciones rápidas; ver informe F4).

## 4. Cambios realizados
| Archivo | Estado | Motivo |
|---|---|---|
| `app/.../RingOverlayService.kt` | Modificado | I-005: exclusión de apps con sesión multimedia; callback en hilo principal |
| `app/.../BootReceiver.kt` | Nuevo | F3: autoarranque tras reboot (con guarda de permiso) |
| `AndroidManifest.xml` | Modificado | `RECEIVE_BOOT_COMPLETED` + receiver |
| `MainActivity.kt`, `strings.xml` | Modificados | Avisos MIUI en el onboarding |
| `LICENSE`, `README.md` | Nuevos | Cierre open source (REQ-008) |

## 5. Estado final y cierre
- Repositorio al día (commits `832b5c1` + este). Dispositivos restaurados (ring activo en ambos, música como la tenía el usuario).
- **Veredicto propuesto: COMPLETADA CON RESERVAS.**
- **Próximo paso recomendado (sin ejecutar):** en MIUI, permitir manualmente "Autoarranque" y "Mostrar ventanas emergentes en segundo plano" (guía en README); opcionalmente una futura mejora: notificación guía cuando el permiso de overlay falta.
