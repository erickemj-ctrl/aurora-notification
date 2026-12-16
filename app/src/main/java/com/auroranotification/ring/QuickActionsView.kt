package com.auroranotification.ring

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/**
 * F16/F30 — Mini panel de acciones rápidas que aparece al mantener pulsado el ring:
 * ▶/⏸ (reproducción), linterna y cuenta atrás. Su propia ventana de overlay.
 */
class QuickActionsView(
    context: Context,
    private val isPlaying: () -> Boolean,
    private val onMedia: () -> Unit,
    private val onTorch: () -> Unit,
    private val onCountdown: () -> Unit,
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

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(dp(196f).toInt(), dp(56f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRoundRect(RectF(0f, 0f, w, h), dp(28f), dp(28f), bgPaint)

        // Botones: reproducir/pausar · linterna · cuenta atrás (F30)
        val c1x = w * 0.19f
        val c2x = w * 0.50f
        val c3x = w * 0.81f
        val cy = h / 2f
        val r = dp(18f)
        btnPaint.color = RingTheme.current.accent
        canvas.drawCircle(c1x, cy, r, btnPaint)
        canvas.drawCircle(c2x, cy, r, btnPaint)
        canvas.drawCircle(c3x, cy, r, btnPaint)

        // Glifo play/pause
        if (isPlaying()) {
            val bw = dp(2.6f)
            val bh = dp(8f)
            canvas.drawRoundRect(
                RectF(c1x - dp(5f), cy - bh, c1x - dp(5f) + bw, cy + bh), dp(1f), dp(1f), glyphPaint
            )
            canvas.drawRoundRect(
                RectF(c1x + dp(2.4f), cy - bh, c1x + dp(2.4f) + bw, cy + bh), dp(1f), dp(1f), glyphPaint
            )
        } else {
            val tri = Path().apply {
                moveTo(c1x - dp(5f), cy - dp(8f))
                lineTo(c1x + dp(8f), cy)
                lineTo(c1x - dp(5f), cy + dp(8f))
                close()
            }
            canvas.drawPath(tri, glyphPaint)
        }

        // Glifo linterna (cuerpo + haz)
        val body = RectF(c2x - dp(5f), cy - dp(9f), c2x + dp(5f), cy + dp(2f))
        canvas.drawRoundRect(body, dp(2f), dp(2f), glyphPaint)
        val beam = Path().apply {
            moveTo(c2x - dp(5f), cy + dp(2.5f))
            lineTo(c2x + dp(5f), cy + dp(2.5f))
            lineTo(c2x + dp(8f), cy + dp(10f))
            lineTo(c2x - dp(8f), cy + dp(10f))
            close()
        }
        canvas.drawPath(beam, glyphPaint)

        // Glifo temporizador: círculo exterior + manecillas + corona arriba
        val timerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.BLACK
            strokeWidth = dp(2f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawCircle(c3x, cy + dp(1f), dp(8f), timerStroke)
        canvas.drawLine(c3x, cy + dp(1f), c3x, cy - dp(4f), timerStroke)
        canvas.drawLine(c3x, cy + dp(1f), c3x + dp(4f), cy + dp(3f), timerStroke)
        canvas.drawLine(c3x - dp(3f), cy - dp(10f), c3x + dp(3f), cy - dp(10f), timerStroke)
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.actionMasked == android.view.MotionEvent.ACTION_UP) {
            val x = event.x
            when {
                x < width / 3f -> onMedia()
                x < width * 2f / 3f -> onTorch()
                else -> onCountdown()
            }
            onClose()
            return true
        }
        return true
    }
}
