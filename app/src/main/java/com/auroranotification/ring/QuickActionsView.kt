package com.auroranotification.ring

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/**
 * F16/F30/F55/F56 — Mini panel que aparece al mantener pulsado el ring principal.
 * Solo DOS acciones — cuenta atrás y brújula — con iconos reales dibujados.
 * F56: iconos agrandados y remozados (cronómetro con corona + doble manecilla
 * y marcas; brújula con anillo, aguja norte roja y la N).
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
        strokeWidth = dp(2.4f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val needleNorth = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(239, 68, 68)
    }
    private val nPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(dp(152f).toInt(), dp(62f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRoundRect(RectF(0f, 0f, w, h), dp(31f), dp(31f), bgPaint)

        val c1x = w * 0.30f   // cronómetro (cuenta atrás)
        val c2x = w * 0.70f   // brújula
        val cy = h / 2f
        val r = dp(21f)
        btnPaint.color = RingTheme.current.accent
        canvas.drawCircle(c1x, cy, r, btnPaint)
        canvas.drawCircle(c2x, cy, r, btnPaint)

        // ---- Cronómetro (F56: más grande, con marcas) ----
        val tR = dp(10.5f)   // radio del aro
        // Corona superior + botón lateral
        canvas.drawRoundRect(
            RectF(c1x - dp(3f), cy - dp(14.5f), c1x + dp(3f), cy - dp(11f)),
            dp(1.4f), dp(1.4f), glyphPaint
        )
        canvas.drawRoundRect(
            RectF(c1x + dp(6.5f), cy - dp(13.6f), c1x + dp(10f), cy - dp(11.4f)),
            dp(1f), dp(1f), glyphPaint
        )
        // Aro
        canvas.drawCircle(c1x, cy + dp(1.5f), tR, strokePaint)
        // Marcas de las 12 y las 6
        canvas.drawLine(c1x, cy + dp(1.5f) - tR + dp(1f), c1x, cy + dp(1.5f) - tR + dp(3.2f), strokePaint)
        canvas.drawLine(c1x, cy + dp(1.5f) + tR - dp(1f), c1x, cy + dp(1.5f) + tR - dp(3.2f), strokePaint)
        // Doble manecilla
        canvas.drawLine(c1x, cy + dp(1.5f), c1x, cy - dp(5f), strokePaint)
        canvas.drawLine(c1x, cy + dp(1.5f), c1x + dp(5.6f), cy + dp(4.4f), strokePaint)
        // Centro
        canvas.drawCircle(c1x, cy + dp(1.5f), dp(1.7f), glyphPaint)

        // ---- Brújula (F56: anillo grueso, N y aguja) ----
        val bx = c2x
        val by = cy + dp(1.5f)
        canvas.drawCircle(bx, by, tR, strokePaint)
        // Aguja sur (gris, detrás)
        val south = Path().apply {
            moveTo(bx, by + tR * 0.78f)
            lineTo(bx + dp(3.4f), by - dp(1.6f))
            lineTo(bx - dp(3.4f), by - dp(1.6f))
            close()
        }
        glyphPaint.color = Color.argb(255, 120, 130, 145)
        canvas.drawPath(south, glyphPaint)
        glyphPaint.color = Color.BLACK
        // Aguja norte (roja)
        val north = Path().apply {
            moveTo(bx, by - tR * 0.78f)
            lineTo(bx + dp(3.4f), by + dp(1.6f))
            lineTo(bx - dp(3.4f), by + dp(1.6f))
            close()
        }
        canvas.drawPath(north, needleNorth)
        // Eje
        canvas.drawCircle(bx, by, dp(1.5f), glyphPaint)
        // Letra N
        nPaint.textSize = dp(5.6f)
        canvas.drawText("N", bx, by - tR + dp(5.4f), nPaint)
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
