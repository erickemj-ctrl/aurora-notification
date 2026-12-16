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
                RingEvents.onForegroundApp?.invoke(pkg)
                maybeSampleBackground()
            }
        }
    }

    override fun onInterrupt() {}

    private fun maybeSampleBackground() {
        if (!RingSettings.adaptiveBackground(this)) return
        val now = SystemClock.uptimeMillis()
        if (now - lastSampleAt < 4000) return
        lastSampleAt = now
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        var hw: Bitmap? = null
                        var soft: Bitmap? = null
                        try {
                            val buffer = result.hardwareBuffer ?: return
                            hw = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                            buffer.close()
                            val src = hw ?: return
                            // F32 fix: getPixel() no soporta Config#HARDWARE (crash en
                            // bucle). Se copia a un bitmap software ARGB_8888 y se
                            // procesa ese; cualquier error se traga sin tumbar el servicio.
                            soft = if (src.config == Bitmap.Config.HARDWARE) {
                                src.copy(Bitmap.Config.ARGB_8888, false) ?: return
                            } else src
                            val lum = sampleRingAreaLuminance(soft)
                            RingEvents.onBackgroundLuminance?.invoke(lum)
                        } catch (_: Exception) {
                            // Nunca tumbar el servicio de accesibilidad por una captura.
                        } finally {
                            soft?.let { if (it !== hw) it.recycle() }
                            hw?.recycle()
                        }
                    }

                    override fun onFailure(errorCode: Int) {}
                })
        } catch (_: Exception) {
            // Sin captura disponible (pantalla segura, OEM…): el ring sigue normal.
        }
    }

    /** Luminancia media (0..1) en la zona donde está el ring según tus ajustes. */
    private fun sampleRingAreaLuminance(bmp: Bitmap): Float {
        val density = resources.displayMetrics.density
        val ringPx = RingSettings.sizeDp(this) * density
        val fx = RingSettings.posX(this).takeIf { it != RingSettings.DEFAULT_POS } ?: 0.93f
        val fy = RingSettings.posY(this).takeIf { it != RingSettings.DEFAULT_POS } ?: 0.05f
        val cx = (fx * bmp.width).toInt()
        val cy = (fy * bmp.height).toInt()
        val half = (ringPx * 0.75f).toInt().coerceAtLeast(1)
        var sum = 0.0
        var n = 0
        var y = (cy - half).coerceAtLeast(0)
        val yEnd = (cy + half).coerceAtMost(bmp.height - 1)
        while (y <= yEnd) {
            var x = (cx - half).coerceAtLeast(0)
            val xEnd = (cx + half).coerceAtMost(bmp.width - 1)
            while (x <= xEnd) {
                val c = bmp.getPixel(x, y)
                sum += (0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)) / 255.0
                n++
                x += 6
            }
            y += 6
        }
        return if (n > 0) (sum / n).toFloat() else 0f
    }
}
