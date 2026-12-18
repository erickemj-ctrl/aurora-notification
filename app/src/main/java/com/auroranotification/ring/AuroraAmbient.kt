package com.auroranotification.ring

import android.graphics.Color
import androidx.core.graphics.ColorUtils
import kotlin.math.exp

/**
 * F78 — Aurora Ambient: núcleo del algoritmo de contraste adaptativo.
 *
 * Uno de los sellos de Aurora Ring: el anillo decide su color según el
 * fondo real de la pantalla manteniendo SIEMPRE el matiz elegido por el
 * usuario (se adapta L* y croma, nunca el hue) — fondo claro → anillo
 * oscuro con contraste ≥3:1; fondo oscuro → anillo claro con ≥3:1.
 *
 * Fuentes del diseño:
 * - WCAG 2.2: umbral de oscuro Y=0.179 (L*=50, el midpoint que usa AOSP
 *   ContrastColorUtil.isColorDark), anillo = elemento gráfico →3:1 (1.4.11),
 *   halo/scrim si el contraste es imposible (G145).
 * - Estabilidad: EMA τ≈300 ms + banda muerta ±10 % (histeresis de
 *   HysteresisLevels de AOSP) sobre muestras ya limitadas a8 s (F39) —
 *   nada de parpadeos con scrolls o transiciones.
 * - La medición excluye los píxeles del propio anillo (máscara anular en
 *   ForegroundAppService) para evitar bucle de realimentación.
 */
object AuroraAmbient {

    /** Y relativo que separa fondo oscuro de claro (L*=50, midpoint WCAG). */
    const val DARK_BG_LUMINANCE = 0.179f

    /** Banda muerta ±10 % alrededor del umbral (histeresis AOSP). */
    const val HYST_FACTOR = 0.10f

    /** Contraste mínimo del anillo (WCAG 1.4.11, elemento gráfico). */
    const val MIN_RING_RATIO = 3.0

    /** Contraste mínimo para texto sobre superficie (WCAG 1.4.3 AA). */
    const val MIN_TEXT_RATIO = 4.5

    /** Constante de tiempo del filtro exponencial (ms). */
    const val EMA_TAU_MS = 300f

    /** Muestreo típico de la luminancia (ms). */
    const val SAMPLE_INTERVAL_MS = 100f

    /**
     * Estabilizador de luminancia: EMA + histeresis ±10 %. Con el muestreo
     * ya limitado a8 s (F39), la banda muerta + el EMA bastan para no
     * parpadear: el estado gira en la primera muestra que se desvía claro.
     */
    class LuminanceStabilizer {
        var smoothed = -1f
            private set
        var isDark = false
            private set

        /** Alimenta una muestra cruda (0..1) y devuelve la luminancia suavizada. */
        fun onSample(yRaw: Float, now: Long): Float {
            val y = yRaw.coerceIn(0f, 1f)
            smoothed = if (smoothed < 0f) y else {
                val alpha = 1f - exp(-SAMPLE_INTERVAL_MS / EMA_TAU_MS)
                smoothed + alpha * (y - smoothed)
            }
            val darkLimit = DARK_BG_LUMINANCE * (1f - HYST_FACTOR)   // ~0.161
            val lightLimit = DARK_BG_LUMINANCE * (1f + HYST_FACTOR)  // ~0.197
            isDark = when {
                smoothed < darkLimit -> true
                smoothed > lightLimit -> false
                else -> isDark                  // dentro de la banda: sin cambios
            }
            return smoothed
        }

        /** Fuerza el estado inicial (p.ej. desde el modo oscuro del sistema). */
        fun seed(y: Float, dark: Boolean, now: Long) {
            smoothed = y.coerceIn(0f, 1f)
            isDark = dark
        }
    }

    /** Gris perceptualmente equivalente a una luminancia relativa Y. */
    fun grayFromY(y: Float): Int {
        val yy = y.coerceIn(0f, 1f)
        val c = if (yy <= 0.0031308f) 12.92f * yy
        else 1.055f * Math.pow(yy.toDouble(), 1.0 / 2.4).toFloat() - 0.055f
        val v = (c * 255f + 0.5f).toInt().coerceIn(0, 255)
        return Color.rgb(v, v, v)
    }

    /**
     * Ajusta [color] contra [bg] manteniendo el MATIZ del usuario:
     * - lightBg (lighten=false): oscurece hasta cumplir [minRatio];
     * - darkBg (lighten=true): aclara hasta cumplir [minRatio].
     * [chromaBoost] escala el croma (a*,b*) sin tocar el matiz; si la
     * búsqueda LAB no alcanza el ratio (gamut), cae a una búsqueda en HSL.
     */
    fun adaptColor(
        color: Int,
        bg: Int,
        minRatio: Double,
        lighten: Boolean,
        chromaBoost: Float = 1f,
    ): Int {
        val lab = DoubleArray(3)
        ColorUtils.colorToLAB(color, lab)
        val boost = if (chromaBoost == 1f) 1f else chromaBoost
        val a = lab[1] * boost
        val b = lab[2] * boost

        // Si ya cumple (con el croma ajustado), se queda como está
        val asIs = ColorUtils.LABToColor(lab[0], a, b)
        if (ColorUtils.calculateContrast(asIs, bg) >= minRatio) return asIs

        // Búsqueda binaria del L* frontera que cumple el ratio
        var lo = 0.0
        var hi = 100.0
        var best = if (lighten) ColorUtils.LABToColor(100.0, a, b)
        else ColorUtils.LABToColor(0.0, a, b)
        repeat(24) {
            val mid = (lo + hi) / 2.0
            val candidate = ColorUtils.LABToColor(mid, a, b)
            val ok = ColorUtils.calculateContrast(candidate, bg) >= minRatio
            if (ok) {
                best = candidate
                if (lighten) hi = mid else lo = mid
            } else {
                if (lighten) lo = mid else hi = mid
            }
        }
        if (ColorUtils.calculateContrast(best, bg) >= minRatio) return best
        return fallbackHsl(color, bg, minRatio, lighten)
    }

    /** Red de seguridad en HSL cuando el LAB se queda corto por gamut. */
    private fun fallbackHsl(color: Int, bg: Int, minRatio: Double, lighten: Boolean): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        val steps = 40
        for (i in 0..steps) {
            val l = if (lighten) 0.5f + i * (0.5f / steps)
            else 0.5f - i * (0.5f / steps)
            hsl[2] = l.coerceIn(0f, 1f)
            val c = ColorUtils.HSLToColor(hsl)
            if (ColorUtils.calculateContrast(c, bg) >= minRatio) return c
        }
        return if (lighten) Color.WHITE else Color.BLACK
    }

    /** Ajusta saturación conservando el matiz (fondos claros lo "apagan"). */
    fun boostSaturation(color: Int, factor: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[1] = (hsl[1] * factor).coerceIn(0f, 1f)
        return ColorUtils.HSLToColor(hsl)
    }

    /** Resultado del cálculo del anillo. */
    data class RingResult(val ring: Int, val glow: Int, val darkBg: Boolean)

    /**
     * Decisión principal: color de anillo y glow a partir de la luminancia
     * estabilizada y el color elegido por el usuario (matiz intacto).
     */
    fun computeRing(ySmoothed: Float, userColor: Int, darkBg: Boolean): RingResult {
        val bg = grayFromY(ySmoothed)
        // Croma: en fondo claro el oscurecido pierde vida → +25 %; en oscuro
        // el aclarado puede quedar neón →92 %
        val chromaBoost = if (darkBg) 0.92f else 1.25f
        var ring = adaptColor(userColor, bg, MIN_RING_RATIO, lighten = darkBg, chromaBoost = chromaBoost)
        // Refuerzo con verificación directa (por si el boost hizo fallar el ratio)
        if (ColorUtils.calculateContrast(ring, bg) < MIN_RING_RATIO) {
            ring = adaptColor(userColor, bg, MIN_RING_RATIO, lighten = darkBg, chromaBoost = 1f)
        }
        val glowAlpha = if (darkBg) 90 else 70
        val glow = ColorUtils.setAlphaComponent(ring, glowAlpha)
        return RingResult(ring, glow, darkBg)
    }

    /**
     * Texto sobre superficie: asegura ≥4.5:1 (WCAG AA) eligiendo el
     * contraluz correcto (blanco/negro) y ajustando si hace falta.
     */
    fun contrastText(surface: Int): Int {
        val white = ColorUtils.calculateContrast(Color.WHITE, surface)
        val black = ColorUtils.calculateContrast(Color.BLACK, surface)
        val base = if (white >= black) Color.WHITE else Color.BLACK
        return if (maxOf(white, black) >= MIN_TEXT_RATIO) base
        else adaptColor(base, surface, MIN_TEXT_RATIO, lighten = white >= black)
    }
}
