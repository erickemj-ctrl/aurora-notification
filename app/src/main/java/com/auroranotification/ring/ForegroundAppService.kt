package com.auroranotification.ring

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import android.view.Display
import android.view.accessibility.AccessibilityEvent

/**
 * F11 — Detección de la app en primer plano para ocultar/mostrar el ring
 * con animación al entrar en apps protegidas o elegidas.
 *
 * F31 — Además mide SOLO el brillo medio tras la zona del ring (captura de
 * accesibilidad, muestreada al cambiar de app y como mucho cada 4 s) para
 * que el ring oscurezca sus colores sobre fondos claros. La captura se
 * procesa en memoria y se destruye al instante: no se guarda ni se envía.
 *
 * PRIVACIDAD: eventos de ventana y brillo ambiental; sin lectura de
 * contenido (canRetrieveWindowContent = false).
 */
class ForegroundAppService : AccessibilityService() {

    private var lastSampleAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.packageName?.toString()?.let { pkg ->
                lastPkg = pkg   // F113: último pkg conocido (arranque del ring)
                RingEvents.onForegroundApp?.invoke(pkg)
                maybeSampleBackground()
            }
        }
    }

    override fun onInterrupt() {}

    companion object {
        /**
         * F113: último pkg en primer plano que se ha visto. Lo guarda el
         * servicio de accesibilidad (vive en el mismo proceso) para que al
         * arrancar el ring se sepa DÓNDE está el usuario y no se monte la
         * ventana sobre una app de la lista de ocultar.
         */
        @Volatile
        var lastPkg: String? = null
    }

    private fun maybeSampleBackground() {
        // F83: solo Aurora Ambient (maestro + color) muestrea — «Adaptar al
        // fondo» (F31) se eliminó: un único sistema de adaptación
        if (!(RingSettings.ambientEnabled(this) && RingSettings.ambientColor(this))) {
            android.util.Log.d("AuroraSample", "omitido: ambient off")
            return
        }
        // F39 (batería): sin ring activo u oculto por el usuario, muestrear no sirve.
        if (!RingOverlayService.isRunning || RingSettings.userHidden(this)) {
            android.util.Log.d(
                "AuroraSample",
                "omitido: running=${RingOverlayService.isRunning} userHidden=${RingSettings.userHidden(this)}"
            )
            return
        }
        val now = SystemClock.uptimeMillis()
        // F100: ultra ahorro → muestreo de brillo ×3 más espaciado (24 s)
        val minGap = if (RingSettings.ultraSaverActive(this)) 24_000L else 8_000L
        if (now - lastSampleAt < minGap) return   // F39: 4 s → 8 s (copia/captura es lo caro)
        lastSampleAt = now
        // F83: marca de que el intento SÍ se lanza (si no hay más líneas,
        // el fallo está en el silencio de onSuccess/onFailure/catch)
        android.util.Log.d("AuroraSample", "captura solicitada")
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        var hw: Bitmap? = null
                        var region: Bitmap? = null   // recorte (o pantalla completa si falla)
                        var soft: Bitmap? = null
                        try {
                            val buffer = result.hardwareBuffer ?: return
                            hw = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                            buffer.close()
                            val src = hw ?: return
                            // F39 (batería): RECORTAR primero la zona del ring
                            // (~200×200 px) y copiar a software solo el recorte;
                            // antes se copiaba la pantalla entera (~10 MB) para
                            // leer unas 1200 muestras. Si el recorte no es
                            // posible, se vuelve al camino anterior (F32).
                            val cx = ringCenterX(src.width)
                            val cy = ringCenterY(src.height)
                            val half = ringHalfPx()
                            val x0 = (cx - half).coerceAtLeast(0)
                            val y0 = (cy - half).coerceAtLeast(0)
                            val w = (2 * half).coerceAtMost(src.width - x0).coerceAtLeast(1)
                            val h = (2 * half).coerceAtMost(src.height - y0).coerceAtLeast(1)
                            region = runCatching { Bitmap.createBitmap(src, x0, y0, w, h) }
                                .getOrNull() ?: src
                            // F32 fix: getPixel() no soporta Config#HARDWARE (crash en
                            // bucle). Se copia a un bitmap software ARGB_8888 y se
                            // procesa ese; cualquier error se traga sin tumbar el servicio.
                            // F42: si copiar el recorte falla, se copia la pantalla
                            // completa (camino F32) antes de rendirse.
                            soft = if (region.config == Bitmap.Config.HARDWARE) {
                                region.copy(Bitmap.Config.ARGB_8888, false)
                                    ?: if (region !== src) src.copy(Bitmap.Config.ARGB_8888, false) else null
                            } else region
                            if (soft == null) {
                                android.util.Log.w("AuroraSample", "copia software nula region=${region.config}")
                                return
                            }
                            android.util.Log.d(
                                "AuroraSample",
                                "region=${region.width}x${region.height} cfg=${region.config} soft=${soft.width}x${soft.height}"
                            )
                            val inRegion = if (region === src || soft.width == src.width) {
                                sampleRegionLuminance(soft, cx, cy, half)
                            } else {
                                sampleRegionLuminance(soft, cx - x0, cy - y0, half)
                            }
                            android.util.Log.d("AuroraSample", "luminance=$inRegion")
                            RingEvents.onBackgroundLuminance?.invoke(inRegion)
                        } catch (e: Exception) {
                            // Nunca tumbar el servicio de accesibilidad por una captura.
                            // F83: antes se tragaba en silencio — imposible
                            // diagnosticar por qué dejaba de adaptarse el ring
                            android.util.Log.w("AuroraSample", "excepcion captura: $e")
                        } finally {
                            // F42: liberar copia/recorte sin fugas ni dobles recycle
                            soft?.let { if (it !== hw) runCatching { it.recycle() } }
                            region?.let { if (it !== hw && it !== soft) runCatching { it.recycle() } }
                            hw?.recycle()
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        android.util.Log.w("AuroraSample", "takeScreenshot fallo error=$errorCode")
                    }
                })
        } catch (_: Exception) {
            // Sin captura disponible (pantalla segura, OEM…): el ring sigue normal.
        }
    }

    /** Centro del ring en píxeles según tus ajustes (fracción de pantalla). */
    private fun ringCenterX(width: Int): Int {
        val fx = RingSettings.posX(this).takeIf { it != RingSettings.DEFAULT_POS } ?: 0.93f
        return (fx * width).toInt()
    }

    private fun ringCenterY(height: Int): Int {
        val fy = RingSettings.posY(this).takeIf { it != RingSettings.DEFAULT_POS } ?: 0.05f
        return (fy * height).toInt()
    }

    private fun ringHalfPx(): Int {
        val ringPx = RingSettings.sizeDp(this) * resources.displayMetrics.density
        return (ringPx * 0.75f).toInt().coerceAtLeast(1)
    }

    /** F78: radio del anillo en px (para NO medir sus propios píxeles). */
    private fun ringRadiusPx(): Float =
        RingSettings.sizeDp(this) * resources.displayMetrics.density * 0.5f

    /**
     * Luminancia media (0..1) muestreando el cuadrado centrado en (cx, cy)
     * con paso 6. F78: se DESCARTA el anillo del ring (banda alrededor del
     * radio) — si no, el propio ring contaminaría la medida y entraría en
     * bucle de realimentación (el color cambia → cambia la medida → …).
     * Se muestrea el interior del anillo (fondo real visible) y el exterior.
     */
    private fun sampleRegionLuminance(bmp: Bitmap, cx: Int, cy: Int, half: Int): Float {
        val r = ringRadiusPx()
        val in2 = (r * 0.80f).let { it * it }     // interior: hasta40 % del diámetro
        val out2 = (r * 1.14f).let { it * it }    // exterior: desde57 % del diámetro
        var sum = 0.0
        var n = 0
        var y = (cy - half).coerceAtLeast(0)
        val yEnd = (cy + half).coerceAtMost(bmp.height - 1)
        while (y <= yEnd) {
            var x = (cx - half).coerceAtLeast(0)
            val xEnd = (cx + half).coerceAtMost(bmp.width - 1)
            while (x <= xEnd) {
                val dx = (x - cx).toFloat()
                val dy = (y - cy).toFloat()
                val d2 = dx * dx + dy * dy
                if (d2 <= in2 || d2 >= out2) {
                    val c = bmp.getPixel(x, y)
                    sum += (0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)) / 255.0
                    n++
                }
                x += 6
            }
            y += 6
        }
        return if (n > 0) (sum / n).toFloat() else 0f
    }
}
