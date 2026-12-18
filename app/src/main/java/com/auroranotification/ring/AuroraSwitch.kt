package com.auroranotification.ring

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.PathInterpolator
import androidx.core.graphics.ColorUtils

class AuroraSwitch @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    var compact = false
        set(v) { field = v; requestLayout(); invalidate() }
    var checked = false
        private set
    var onCheckedChange: ((Boolean) -> Unit)? = null

    private val d = resources.displayMetrics.density
    private val ease = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var pos = 0f     // 0 off, 1 on
    private var press = 0f
    private val cOff = ctx.getColor(R.color.aurora_switch_off)
    private val cOffThumb = ctx.getColor(R.color.aurora_switch_off_thumb)
    private val cDisTrack = ctx.getColor(R.color.aurora_switch_dis_track)
    private val cDisThumb = ctx.getColor(R.color.aurora_switch_dis_thumb)
    private val cA = ctx.getColor(R.color.aurora_switch_on_start)
    private val cB = ctx.getColor(R.color.aurora_switch_on_end)

    private val w get() = (if (compact) 36 else 44) * d
    private val h get() = (if (compact) 20 else 24) * d
    private val td get() = (if (compact) 16 else 20) * d
    private val g get() = (if (compact) 5 else 6) * d   // margen para el glow = area tactil extra

    init { isClickable = true; isFocusable = true }

    override fun onMeasure(ws: Int, hs: Int) = setMeasuredDimension((w + 2 * g).toInt(), (h + 2 * g).toInt())

    override fun onDraw(c: Canvas) {
        val k = if (isEnabled) 1f else 0.3f
        val l = g; val t = g; val r = h / 2
        p.shader = null
        p.color = if (isEnabled) cOff else cDisTrack
        c.drawRoundRect(l, t, l + w, t + h, r, r, p)
        p.shader = LinearGradient(l, 0f, l + w, 0f, cA, cB, Shader.TileMode.CLAMP)
        p.alpha = (255 * pos * k).toInt()
        c.drawRoundRect(l, t, l + w, t + h, r, r, p)
        p.shader = null; p.alpha = 255

        val rad = td / 2 + press * d
        val x0 = l + 2 * d + td / 2
        val x1 = l + w - 2 * d - td / 2
        val cx = x0 + (x1 - x0) * pos
        val cy = t + h / 2
        val gl = 0.45f * maxOf(pos, press * 0.6f)
        if (isEnabled && gl > 0f) {
            val hr = rad + g
            val col = (cA and 0x00FFFFFF) or ((gl * 255).toInt() shl 24)
            p.shader = RadialGradient(cx, cy, hr, intArrayOf(col, col, cA and 0x00FFFFFF),
                floatArrayOf(0f, rad / hr, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, hr, p); p.shader = null
        }
        p.color = if (isEnabled) ColorUtils.blendARGB(cOffThumb, Color.WHITE, pos) else cDisThumb
        c.drawCircle(cx, cy, rad, p)
    }

    fun check(v: Boolean, animate: Boolean = true) {
        if (v == checked) return
        checked = v
        if (animate) anim(pos, if (v) 1f else 0f, 200) { pos = it } else { pos = if (v) 1f else 0f; invalidate() }
        onCheckedChange?.invoke(v)
    }

    override fun performClick(): Boolean { check(!checked); return super.performClick() }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> anim(press, 1f, 120) { press = it }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> anim(press, 0f, 120) { press = it }
        }
        return super.onTouchEvent(e)
    }

    private fun anim(from: Float, to: Float, ms: Long, set: (Float) -> Unit) =
        ValueAnimator.ofFloat(from, to).apply {
            duration = ms; interpolator = ease
            addUpdateListener { set(it.animatedValue as Float); invalidate() }
        }.start()

    override fun onInitializeAccessibilityNodeInfo(i: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(i)
        i.className = "android.widget.Switch"; i.isCheckable = true; i.isChecked = checked
    }
}
