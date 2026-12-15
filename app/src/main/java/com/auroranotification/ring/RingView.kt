package com.auroranotification.ring

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.cos
import kotlin.math.sin

/**
 * Status ring (referencia visual: indicador circular del iPhone Duo, medidas en
 * docs/informes/Informe_AuroraNotification_Investigacion_y_Definicion_20261214.md §3).
 *
 * F6/F7:
 * - Color del arco de batería SEMÁNTICO por nivel: 100–50 % verde,
 *   50–25 % amarillo, < 25 % rojo. Con carga, glow sutil del tema.
 * - Temas configurables (RingTheme): puntos, glifos, glow y acento propios.
 * - Tamaño configurable y animación de transformación del centro (F2B).
 *
 * Glifos propios; no se usan assets de Apple.
 */
class RingView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    /** Caja de diseño de los glifos; la escala real = ringSizePx / baseBoxPx. */
    private val baseBoxPx = dp(64f)

    // Geometría del anillo (proporciones de la referencia: trazo ≈ 0,067 del ancho)
    private val strokeRatio = 0.067f
    private val arcStart = -210.8f   // arco de 241,6° centrado arriba
    private val arcSweep = 241.6f

    // ---------- Contenido del centro (slot contextual) ----------
    sealed class CenterContent {
        object Wifi : CenterContent()
        data class Label(val text: String) : CenterContent()
        object Note : CenterContent()
        data class AppIcon(val bmp: Bitmap) : CenterContent()
    }

    // ---------- Tamaño configurable ----------
    var ringSizePx: Float = dp(RingSettings.DEFAULT_SIZE_DP)
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    /** F8: escala independiente del icono central (0,5–1,5). */
    var glyphScaleFactor: Float = 1f
        set(value) {
            field = value
            invalidate()
        }

    // ---------- F11/F13: animación de ocultado/mostrado ----------
    // 1 = ring completo · 0 = oculto (un punto).
    // ENTRADA: nace de un punto, se desdobla como un círculo y al final
    // aparece el icono del centro. SALIDA: la inversa (icono → círculo → punto).
    private var appear = 1f

    private val appearAnimator = ValueAnimator.ofFloat(1f, 1f).apply {
        // F14: un poco más lenta para apreciar la animación
        duration = 750
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            appear = it.animatedValue as Float
            invalidate()
        }
    }

    fun setRingVisible(show: Boolean, animated: Boolean) {
        val target = if (show) 1f else 0f
        if (!animated) {
            appearAnimator.cancel()
            appear = target
            invalidate()
            return
        }
        if (appear == target) return
        appearAnimator.cancel()
        appearAnimator.setFloatValues(appear, target)
        appearAnimator.start()
    }

    // ---------- Animación de transformación ----------
    private var currentContent: CenterContent = CenterContent.Wifi
    private var previousContent: CenterContent? = null
    private var transition = 1f   // 0 = arranca el nuevo · 1 = nuevo estable

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 280
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            transition = it.animatedValue as Float
            invalidate()
        }
    }

    private fun setCenterContent(content: CenterContent) {
        if (content == currentContent) return
        previousContent = currentContent
        currentContent = content
        transition = 0f
        animator.cancel()
        animator.start()
    }

    // ---------- Estado ----------
    private var status = RingStatus()

    fun update(newStatus: RingStatus) {
        status = newStatus
        val content = when {
            newStatus.notificationIcon != null -> CenterContent.AppIcon(newStatus.notificationIcon)
            newStatus.musicPlaying -> CenterContent.Note
            newStatus.onWifi -> CenterContent.Wifi
            else -> CenterContent.Label(newStatus.networkLabel)
        }
        setCenterContent(content)
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(ringSizePx.toInt(), ringSizePx.toInt())
    }

    // ---------- Pinturas (los colores se fijan en cada dibujo desde el tema) ----------
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val batteryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        letterSpacing = 0.02f
    }

    // ---------- Dibujo ----------
    override fun onDraw(canvas: Canvas) {
        if (appear <= 0.01f) return   // oculto (colapsado a un punto)

        val t = RingTheme.current
        val c = width / 2f
        val stroke = ringSizePx * strokeRatio
        val arcR = c - stroke / 2f
        val rect = RectF(c - arcR, c - arcR, c + arcR, c + arcR)

        // F13: el ring se desdobla desde un punto como un círculo
        val sweepIn = (appear / 0.7f).coerceIn(0f, 1f)
        val globalScale = 0.85f + 0.15f * sweepIn

        canvas.save()
        canvas.translate(c, c)
        canvas.scale(globalScale, globalScale)
        canvas.translate(-c, -c)

        if (sweepIn <= 0.02f) {
            // "El ring empieza en un punto": semilla en el origen del arco
            val rad = Math.toRadians(arcStart.toDouble())
            val px = c + arcR * cos(rad).toFloat()
            val py = c + arcR * sin(rad).toFloat()
            dotPaint.color = t.dotOn
            canvas.drawCircle(px, py, stroke * 0.6f, dotPaint)
            canvas.restore()
            return
        }

        // 1. Pista de batería desplegándose
        trackPaint.strokeWidth = stroke
        trackPaint.color = t.batteryTrack
        canvas.drawArc(rect, arcStart, arcSweep * sweepIn, false, trackPaint)

        // 2. Batería: color semántico por nivel (F7), crece con el desdoblado
        val pct = status.batteryPct.coerceIn(0, 100)
        val batteryFull = arcSweep * pct / 100f
        val sweep = minOf(batteryFull, arcSweep * sweepIn)
        batteryPaint.strokeWidth = stroke
        batteryPaint.color = RingTheme.batteryColorFor(pct)
        if (status.charging) {
            glowPaint.color = t.glow
            glowPaint.strokeWidth = stroke + dp(3f)
            canvas.drawArc(rect, arcStart, sweep, false, glowPaint)
        }
        canvas.drawArc(rect, arcStart, sweep, false, batteryPaint)

        // 3. Cuatro puntos de señal — aparecen al final del desdoblado
        val dotsAlpha = ((sweepIn - 0.75f) / 0.25f).coerceIn(0f, 1f)
        val dotR = ringSizePx * 0.04375f
        for (i in 0 until 4) {
            val angleDeg = 60f + i * 20f
            val rad = Math.toRadians(angleDeg.toDouble())
            val x = c + (arcR * cos(rad)).toFloat()
            val y = c + (arcR * sin(rad)).toFloat()
            val base = if (i < status.signalLevel) t.dotOn else t.dotOff
            dotPaint.color = withAlpha(base, dotsAlpha)
            canvas.drawCircle(x, y, dotR, dotPaint)
        }

        // 4. Centro con animación de transformación (el icono sale el último)
        drawCenter(canvas, c, c)

        canvas.restore()
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha * ((color ushr 24) and 0xFF)).toInt().coerceIn(0, 255)
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    /**
     * Transformación entre iconos: el anterior se reduce y desvanece mientras
     * el nuevo crece desde 0,75 y aparece (crossfade + escala, 280 ms).
     */
    private fun drawCenter(canvas: Canvas, cx: Float, cy: Float) {
        // F13: el icono sale el último al entrar y se va el primero al salir
        val iconAlpha = ((appear - 0.68f) / 0.32f).coerceIn(0f, 1f)
        if (iconAlpha <= 0.01f) return
        val k = ringSizePx / baseBoxPx * glyphScaleFactor * (0.85f + 0.15f * iconAlpha)
        previousContent?.let { prev ->
            val alpha = (1f - transition) * iconAlpha
            if (alpha > 0.01f) {
                drawGlyph(canvas, cx, cy, k * (1f - 0.25f * transition), alpha, prev)
            }
        }
        drawGlyph(canvas, cx, cy, k * (0.75f + 0.25f * transition), transition * iconAlpha, currentContent)
        if (transition >= 1f) previousContent = null
    }

    private fun drawGlyph(
        canvas: Canvas, cx: Float, cy: Float,
        scale: Float, alpha: Float, content: CenterContent
    ) {
        val ai = (alpha * 255).toInt().coerceIn(0, 255)
        val glyph = RingTheme.current.glyph
        iconPaint.color = glyph
        fillPaint.color = glyph
        textPaint.color = glyph
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.translate(-cx, -cy)
        when (content) {
            CenterContent.Wifi -> drawWifi(canvas, cx, cy, ai)
            is CenterContent.Label -> drawLabel(canvas, cx, cy, content.text, ai)
            CenterContent.Note -> drawNote(canvas, cx, cy, ai)
            is CenterContent.AppIcon -> drawAppIcon(canvas, cx, cy, content.bmp, ai)
        }
        canvas.restore()
    }

    // ---------- Glifos (caja base de 64 dp) ----------

    /** Abanico Wi-Fi: 3 arcos concéntricos + punto. */
    private fun drawWifi(canvas: Canvas, cx: Float, cy: Float, alpha: Int) {
        val baseY = cy + dp(5f)
        iconPaint.alpha = alpha
        iconPaint.strokeWidth = dp(2.2f)
        for (r in floatArrayOf(dp(4.2f), dp(7.8f), dp(11.4f))) {
            val rect = RectF(cx - r, baseY - r, cx + r, baseY + r)
            canvas.drawArc(rect, -135f, 90f, false, iconPaint)
        }
        fillPaint.alpha = alpha
        canvas.drawCircle(cx, baseY, dp(1.7f), fillPaint)
    }

    /** Etiqueta de red móvil (4G/5G). */
    private fun drawLabel(canvas: Canvas, cx: Float, cy: Float, text: String, alpha: Int) {
        textPaint.alpha = alpha
        textPaint.textSize = dp(14f)
        val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, cx, baseline, textPaint)
    }

    /** Nota musical (corchea): cabeza + asta + púa. */
    private fun drawNote(canvas: Canvas, cx: Float, cy: Float, alpha: Int) {
        fillPaint.alpha = alpha
        iconPaint.alpha = alpha
        val headR = dp(3.6f)
        val headCx = cx - dp(3.2f)
        val headCy = cy + dp(6f)
        canvas.save()
        canvas.rotate(-20f, headCx, headCy)
        canvas.drawOval(
            headCx - headR, headCy - headR * 0.72f,
            headCx + headR, headCy + headR * 0.72f, fillPaint
        )
        canvas.restore()
        iconPaint.strokeWidth = dp(2f)
        val stemX = headCx + headR * 0.92f
        canvas.drawLine(stemX, headCy - dp(1f), stemX, cy - dp(9f), iconPaint)
        val flag = Path().apply {
            moveTo(stemX, cy - dp(9f))
            cubicTo(
                stemX + dp(5.5f), cy - dp(7f),
                stemX + dp(5.5f), cy - dp(3.5f),
                stemX + dp(2f), cy - dp(1.5f)
            )
        }
        canvas.drawPath(flag, iconPaint)
    }

    /** Icono de la app que notificó: bitmap recortado en círculo. */
    private fun drawAppIcon(canvas: Canvas, cx: Float, cy: Float, icon: Bitmap, alpha: Int) {
        val r = dp(11.5f)
        val path = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        fillPaint.alpha = alpha
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(icon, null, RectF(cx - r, cy - r, cx + r, cy + r), fillPaint)
        canvas.restore()
    }
}
