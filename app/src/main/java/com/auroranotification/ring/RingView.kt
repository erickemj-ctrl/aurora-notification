package com.auroranotification.ring

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dibuja el status ring (referencia visual: indicador circular del iPhone Duo,
 * medidas de la referencia en docs/informes/Informe_AuroraNotification_...md §3).
 *
 * - Arco exterior = batería (241,6°, abertura inferior), con relleno proporcional.
 * - 4 puntos en la abertura = nivel de señal móvil (0..4).
 * - Centro = slot contextual (F1: icono Wi-Fi o etiqueta 4G/5G; F2: nota musical
 *   e icono de app, glifos ya preparados).
 *
 * Vectores propios; no se usan assets de Apple.
 */
class RingView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    // Geometría (anillo de 64 dp; en la referencia 46 pt con trazo 3,1 pt ≈ 0,067)
    private val ringSize = dp(64f)
    private val stroke = dp(4.3f)
    private val arcStart = -210.8f   // el arco de 241,6° queda centrado arriba
    private val arcSweep = 241.6f

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
        color = Color.argb(60, 255, 255, 255)
    }
    private val batteryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        textSize = dp(14f)
        letterSpacing = 0.02f
    }

    private var status = RingStatus()

    fun update(newStatus: RingStatus) {
        status = newStatus
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = ringSize.toInt()
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val arcR = c - stroke / 2f
        val rect = RectF(c - arcR, c - arcR, c + arcR, c + arcR)

        // 1. Pista de batería (arco completo apagado)
        canvas.drawArc(rect, arcStart, arcSweep, false, trackPaint)

        // 2. Batería: relleno proporcional; verde si carga
        batteryPaint.color = if (status.charging) Color.rgb(80, 220, 130) else Color.WHITE
        val pct = status.batteryPct.coerceIn(0, 100) / 100f
        canvas.drawArc(rect, arcStart, arcSweep * pct, false, batteryPaint)

        // 3. Cuatro puntos de señal en la abertura inferior (60°, 80°, 100°, 120°)
        val dotR = dp(2.8f)
        for (i in 0 until 4) {
            val angleDeg = 60f + i * 20f
            val rad = Math.toRadians(angleDeg.toDouble())
            val x = c + (arcR * cos(rad)).toFloat()
            val y = c + (arcR * sin(rad)).toFloat()
            dotPaint.color =
                if (i < status.signalLevel) Color.WHITE else Color.argb(60, 255, 255, 255)
            canvas.drawCircle(x, y, dotR, dotPaint)
        }

        // 4. Centro: slot contextual con prioridad
        //    NOTIFICACIÓN (icono de app) > MÚSICA (nota) > CONECTIVIDAD (Wi-Fi / 4G/5G)
        val icon = status.notificationIcon
        when {
            icon != null -> drawAppIcon(canvas, c, c, icon)
            status.musicPlaying -> drawNote(canvas, c, c)
            status.onWifi -> drawWifi(canvas, c, c)
            else -> {
                val baseline = c - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(status.networkLabel, c, baseline, textPaint)
            }
        }
    }

    /** Abanico Wi-Fi: 3 arcos concéntricos + punto, proporción de la referencia. */    private fun drawWifi(canvas: Canvas, cx: Float, cy: Float) {
        val baseY = cy + dp(5f)               // vértice del abanico
        iconPaint.strokeWidth = dp(2.2f)
        for (r in floatArrayOf(dp(4.2f), dp(7.8f), dp(11.4f))) {
            val rect = RectF(cx - r, baseY - r, cx + r, baseY + r)
            canvas.drawArc(rect, -135f, 90f, false, iconPaint)
        }
        canvas.drawCircle(cx, baseY, dp(1.7f), fillPaint)
    }

    /** Icono de la app que notificó (F2): bitmap recortado en círculo. */
    private fun drawAppIcon(canvas: Canvas, cx: Float, cy: Float, icon: Bitmap) {
        val r = dp(11.5f)
        val path = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(icon, null, RectF(cx - r, cy - r, cx + r, cy + r), fillPaint)
        canvas.restore()
    }

    /**
     * Nota musical (corchea). Preparado para F2: se usará mientras haya
     * reproducción activa. Glifo propio (cabeza + púa + asta).
     */
    private fun drawNote(canvas: Canvas, cx: Float, cy: Float) {
        val headR = dp(3.6f)
        val headCx = cx - dp(3.2f)
        val headCy = cy + dp(6f)
        // Cabeza elíptica ligeramente girada
        canvas.save()
        canvas.rotate(-20f, headCx, headCy)
        canvas.drawOval(
            headCx - headR, headCy - headR * 0.72f,
            headCx + headR, headCy + headR * 0.72f, fillPaint
        )
        canvas.restore()
        // Asta vertical
        iconPaint.strokeWidth = dp(2f)
        val stemX = headCx + headR * 0.92f
        canvas.drawLine(stemX, headCy - dp(1f), stemX, cy - dp(9f), iconPaint)
        // Púa (bandera)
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
}
