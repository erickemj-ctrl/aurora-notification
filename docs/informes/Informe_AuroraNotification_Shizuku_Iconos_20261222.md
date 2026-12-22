# Informe — Ocultar los iconos nativos (wifi, batería, señal) con Shizuku

**Fecha:** 2026-12-22 · **Dispositivo de pruebas:** Xiaomi Redmi Note 9 Pro (`bab28ac9`), Android 12, MIUI V140 · **Estado:** investigación completada (sin implementar)

---

## 1. Pregunta

¿Se pueden ocultar los iconos nativos de la barra de estado — **wifi, batería y señal** — (y de paso el reloj) usando **Shizuku**, para que el ring de Aurora sea la única fuente de esos datos?

## 2. Qué es Shizuku (resumen)

Shizuku es una app que otorga a otras apps **privilegios de shell (uid 2000) o root** sin root:

- Se inicia con **depuración inalámbrica** (Android 11+) o desde un PC con adb; una vez emparejado se mantiene hasta reiniciar (y puede arrancar solo con el permiso de Shizuku si el fabricante lo permite).
- Nuestra app pide permiso con `Shizuku.requestPermission()` y el usuario lo aprueba **una vez** en la interfaz de Shizuku («Permitir siempre»).
- Con eso puede ejecutar comandos `cmd`/`settings`/`pm` como shell, o hacer llamadas binder privilegiadas.
- **Es opcional**: sin Shizuku la app funciona igual; solo esa función queda desactivada. No añade permisos al manifiesto (salvo el `<provider>` de Shizuku).

Ya lo usan apps exactamente para esto: **CleanBar**, **Droidtools**, **Expressive Cutout** (isla dinámica), **O.status** (indicador de batería/wifi) — en ShizuStore hay toda una categoría de «status bar hiders».

## 3. Mecanismos posibles (y qué hace cada uno)

| Mecanismo | Comando | Requiere |
|---|---|---|
| **A. Disable flags de SystemUI** ← el bueno | `cmd statusbar send-disable-flag clock system-icons` / `… none` | shell (Shizuku) |
| B. Lista negra de iconos | `settings put secure icon_blacklist wifi,signal,battery` | `WRITE_SECURE_SETTINGS` (se puede otorgar con `pm grant` vía Shizuku) |
| C. Política inmersiva global | `settings put global policy_control immersive.status=*` | `WRITE_SECURE_SETTINGS` (esconde **toda** la barra, demasiado) |
| D. Binder directo | `IStatusBarService.disable()` envuelto en `ShizukuBinderWrapper` | Shizuku (API recomendada por Rikka; es lo que hizo el PR «use IStatusBarService disable binder over Shizuku») |
| E. Nativo del fabricante | Samsung: *Good Lock → QuickStar → Visibility of Indicator Icons*; MIUI/HyperOS: sus ajustes de barra de estado | sin Shizuku |

## 4. Resultado de las pruebas EN EL XIAOMI (real, con capturas)

### A. `send-disable-flag` → **FUNCIONA** ✅

```
$ adb shell cmd statusbar send-disable-flag clock system-icons
$ adb shell dumpsys statusbar | grep mDisabled1
   antes: mDisabled1=0x0
   después: mDisabled1=0x900000      ← bits 0x00800000 (clock) + 0x00100000 (system-icons)
$ adb shell cmd statusbar send-disable-flag none
   tras revertir: mDisabled1=0x0
```

**Evidencia visual** (capturas `a0` antes · `a1` con flags · `a2` tras revertir, recortes de la barra `*_st.png`):

- **a0 (antes):** `12:36` + iconos a la derecha (bluetooth, **señal, wifi, batería**).
- **a1 (con flags):** **reloj desaparecido** y **derecha completamente vacía** — solo quedan los iconos de notificación (Instagram, S, 31…), que no desactivamos.
- **a2 (tras `none`):** reloj e iconos **de vuelta** ✓ — reversión limpia.

La ayuda del comando en este aparato lista: `none`, `search`, `home`, `recents`, `notification-peek`, `statusbar-expansion`, **`system-icons`**, **`clock`**, **`notification-icons`** (también sirve para ocultar los iconos de notificación, si algún día se quiere).

### B. `icon_blacklist` → **NO funciona en MIUI** ❌

`settings put secure icon_blacklist wifi,signal,battery` → `mDisabled1` no cambia y las capturas (`sb0` antes / `sb1` después) muestran **los iconos intactos**. La clave existe (`icon_blacklist=null`) pero MIUI la ignora. (Puede funcionar en AOSP/Pixel — sin verificar — por eso la dejaría como *fallback*.)

### C. `policy_control immersive.status=*` → no probado

Esconde **toda** la barra (reloj + iconos + notificaciones), no solo los iconos: queda como opción de emergencia, no como solución.

### Matices descubiertos

1. **Pantalla de bloqueo**: los flags se registran (`mDisabled1`) pero el keyguard de MIUI **ignora** al dibujar su propia barra → en pantalla de bloqueo los iconos siguen visibles. Habría que documentarlo (o usar también `policy_control` solo para el keyguard, si se quiere).
2. **Flags transitorios**: se borran al reiniciar el dispositivo o al reiniciar SystemUI → hay que **re-aplicar** (ver §6).
3. **No todos los OEMs responden igual**: aquí MIUI14/Android 12 responde ✓; Samsung One UI y otros habría que probarlos (Good Lock es su vía nativa).
4. **`icon_blacklist` es inútil en MIUI**, así que el plan A es el único fiable aquí.

## 5. Diseño propuesto para Aurora (si se decide implementar)

**Ubicación:** Ajustes → **Permisos** (junto a «Guía anti-kill») → sección «Barra de estado (Shizuku)»:

- Fila de estado: `Shizuku no instalado` / `Shizuku sin autorizar` (botón «Autorizar») / `Activo ✓`.
- Switches: **Ocultar reloj** · **Ocultar wifi/señal/batería** · (opcional) **Ocultar iconos de notificación**.
- Botón **«Restaurar todo»** → `send-disable-flag none`.
- Texto explicando que Shizuku es de terceros, opcional y que sin él la función no está disponible.

**Integración técnica:**

```kotlin
// dependencias (Shizuku API v13.1.5, la que usan CleanBar/Droidtools)
implementation("dev.rikka.shizuku:api:13.1.5")
implementation("dev.rikka.shizuku:provider:13.1.5")
// + <provider rikka.shizuku.ShizukuProvider> en el manifiesto

// aplicar/ocultar (ejecutar como shell vía Shizuku)
val args = if (ocultar) arrayOf("cmd","statusbar","send-disable-flag","clock","system-icons")
           else          arrayOf("cmd","statusbar","send-disable-flag","none")
@Suppress("DEPRECATION")
val p = Shizuku.newProcess(args, null, null); p.waitFor(); p.destroy()
```

**API:** `Shizuku.newProcess()` sigue funcionando en v13.1.5 (lo usan las apps actuales) pero está **marcada para retirarse en la API 14**; la alternativa estable es *UserService* / llamada binder (`IStatusBarService.disable()` con `ShizukuBinderWrapper`). Para no complicarlo: empezar con `newProcess` y dejar la migración a UserService anotada.

**Persistencia** (los flags se pierden al reiniciar):

1. Re-aplicar en `BootReceiver` (ya existe) si el usuario lo dejó activo.
2. Re-aplicar cuando el servicio arranca y cada ~10 min un *re-assert* barato (o comprobar `dumpsys statusbar` y reenviar solo si `mDisabled1=0`).
3. Guardar la preferencia en `RingSettings` (`statusbar_hide_clock`, `statusbar_hide_icons`).

**Sin Shizuku:** la fila aparece con el estado «no disponible» y el resto de la app sigue igual (mismo criterio que F121 con la ubicación).

## 6. Riesgos y limitaciones

| Riesgo | Impacto | Mitigación |
|---|---|---|
| Shizuku requiere emparejar/arrancarlo (y MIUI puede matarlo por batería) | la función se queda sin efecto hasta reactivarlo | estado visible en Ajustes + re-assert periódico; añadir Shizuku a la guía anti-kill |
| `newProcess` se retira en API 14 de Shizuku | mantenimiento futuro | migrar a UserService/binder cuando toque |
| Algunos OEM ignoran los flags (probado: MIUI ✓, resto desconocido) | no funcionaría en ese aparato | probar en el Pixel cuando se conecte; fallback nativo (Good Lock) documentado |
| Reestablecer SystemUI / reinicio borra los flags | iconos vuelven | re-assert (§5) |
| Política de «solo shell»: no hay API pública soportada | Google puede cambiar el comando en futuras versiones | es lo mismo que hacen las apps de la categoría; detectar y avisar |

## 7. Conclusión

**Sí es viable, y queda demostrado en el aparato del usuario:**

- ✅ `cmd statusbar send-disable-flag clock system-icons` **oculta reloj + wifi + señal + batería** en el Xiaomi (MIUI14/Android 12), verificado con capturas antes/después y con reversión limpia.
- ✅ Shizuku es la vía estándar para ejecutarlo sin root (mismo patrón que CleanBar, Droidtools, Expressive Cutout).
- ✅ Es **opcional**, no pide permisos nuevos y encaja con el concepto de Aurora: el ring ya dibuja el % de batería, los4 puntos de señal y el glifo wifi en su centro → al ocultar los nativos, Aurora pasa a ser **la única fuente** (exactamente lo que hacen O.status y Energy Ring).
- ⚠️ Lo único no resuelto aquí: la pantalla de bloqueo de MIUI ignora los flags, y en otros fabricantes habría que verificar.

**Coste estimado:** dependencia Shizuku (~0,5 MB), una sección nueva en Ajustes, ~150 líneas + re-assert. Nada de permisos nuevos.

**Siguiente paso si se aprueba:** implementar en un lote (build → prueba en Xiaomi con capturas → adenda → commit), empezando por ocultar «wifi/señal/batería» y reloj con un switch cada uno.
