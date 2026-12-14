package com.auroranotification.ring

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dibuja el status ring (referencia visual: indicador circular del iPhone Duo,
 * medidas de la referencia en docs/informes/Informe_AuroraNotification_...md §3).
 *
 * - Arco exterior = batería (241,6°, abertura inferior), con relleno proporcional.
 * - 4 puntos en la abertura = nivel de señal móvil (0..4).
 * - Centro = slot contextual (F1: icono Wi-Fi o etiqueta 4G/5G).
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
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = dp(13f)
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
        val dotRingR = arcR
        for (i in 0 until 4) {
            val angleDeg = 60f + i * 20f
            val rad = Math.toRadians(angleDeg.toDouble())
            val x = c + (dotRingR * cos(rad)).toFloat()
            val y = c + (dotRingR * sin(rad)).toFloat()
            dotPaint.color =
                if (i < status.signalLevel) Color.WHITE else Color.argb(60, 255, 255, 255)
            canvas.drawCircle(x, y, dotR, dotPaint)
        }

        // 4. Centro: slot contextual (Wi-Fi o 4G/5G)
        if (status.onWifi) {
            drawWifi(canvas, c, c)
        } else {
            val baseline = c - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(status.networkLabel, c, baseline, textPaint)
        }
    }

    /** Abanico Wi-Fi propio: 3 arcos + punto, centrado en (cx, cy). */
    private fun drawWifi(canvas: Canvas, cx: Float, cy: Float) {
        val baseY = cy + dp(5f)               // vértice del abanico
        iconPaint.strokeWidth = dp(2f)
        val radii = floatArrayOf(dp(4.5f), dp(8.5f), dp(12.5f))
        for (r in radii) {
            val rect = RectF(cx - r, baseY - r, cx + r, baseY + r)
            canvas.drawArc(rect, -135f, 90f, false, iconPaint)
        }
        dotPaint.color = Color.WHITE
        canvas.drawCircle(cx, baseY, dp(1.8f), dotPaint)
    }
}
