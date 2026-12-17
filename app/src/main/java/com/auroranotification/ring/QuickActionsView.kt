package com.auroranotification.ring

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/**
 * F16/F30/F55 — Mini panel que aparece al mantener pulsado el ring principal.
 * F55: solo DOS acciones — cuenta atrás y brújula — con iconos reales
 * dibujados (cronómetro con corona · brújula con aguja norte roja).
 * (Se retiraron reproducción y linterna: la música vive en su propio ring y
 * la linterna puede quedarse para una futura reaparición.)
 */
class QuickActionsView(
    context: Context,
    private val onCountdown: () -> Unit,
    private val onCompass: () -> Unit,
    private val onClose: () -> Unit,
) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(235, 18, 24, 32)
    }
    private val btnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = RingTheme.current.accent
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.BLACK
        strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val needleNorth = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(239, 68, 68)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(dp(140f).toInt(), dp(56f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRoundRect(RectF(0f, 0f, w, h), dp(28f), dp(28f), bgPaint)

        val c1x = w * 0.30f   // F55: cronómetro (cuenta atrás)
        val c2x = w * 0.70f   // F55: brújula
        val cy = h / 2f
        val r = dp(18f)
        btnPaint.color = RingTheme.current.accent
        canvas.drawCircle(c1x, cy, r, btnPaint)
        canvas.drawCircle(c2x, cy, r, btnPaint)

        // ---- Icono real: cronómetro (corona + aro + manecillas) ----
        // Corona superior
        canvas.drawRoundRect(
            RectF(c1x - dp(2.6f), cy - dp(11.5f), c1x + dp(2.6f), cy - dp(8.2f)),
            dp(1f), dp(1f), glyphPaint
        )
        // Aro
        canvas.drawCircle(c1x, cy + dp(1f), dp(8f), strokePaint)
        // Manecilla del minuto + segundero
        canvas.drawLine(c1x, cy + dp(1f), c1x, cy - dp(4.2f), strokePaint)
        canvas.drawLine(c1x, cy + dp(1f), c1x + dp(4.4f), cy + dp(3.4f), strokePaint)
        // Punto central
        canvas.drawCircle(c1x, cy + dp(1f), dp(1.4f), glyphPaint)
        // Marca de las 12
        canvas.drawLine(c1x, cy - dp(6.2f), c1x, cy - dp(4.4f), strokePaint)

        // ---- Icono real: brújula (aro + aguja norte roja / sur negra) ----
        val ccx = c2x
        val ccy = cy + dp(1f)
        canvas.drawCircle(ccx, ccy, dp(8f), strokePaint)
        // Aguja sur (negra, detrás)
        val south = Path().apply {
            moveTo(ccx, ccy + dp(6.2f))
            lineTo(ccx + dp(2.6f), ccy - dp(1.2f))
            lineTo(ccx - dp(2.6f), ccy - dp(1.2f))
            close()
        }
        canvas.drawPath(south, glyphPaint)
        // Aguja norte (roja, encima)
        val north = Path().apply {
            moveTo(ccx, ccy - dp(6.2f))
            lineTo(ccx + dp(2.6f), ccy + dp(1.2f))
            lineTo(ccx - dp(2.6f), ccy + dp(1.2f))
            close()
        }
        canvas.drawPath(north, needleNorth)
        // Eje
        canvas.drawCircle(ccx, ccy, dp(1.2f), glyphPaint)
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.actionMasked == android.view.MotionEvent.ACTION_UP) {
            if (event.x < width / 2f) onCountdown() else onCompass()
            onClose()
            return true
        }
        return true
    }
}
