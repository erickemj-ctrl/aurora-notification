package com.auroranotification.ring

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.animation.PathInterpolator
import android.widget.SeekBar

class AuroraThumbDrawable(private val d: Float, private val accent: Int = 0xFF38BDF8.toInt()) : Drawable() {
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * d }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private var on = true

    /** 0 = normal, 1 = arrastrando */
    var t = 0f
        set(v) { field = v; invalidateSelf() }

    private fun Int.a(f: Float) = (this and 0x00FFFFFF) or ((f.coerceIn(0f, 1f) * 255).toInt() shl 24)

    override fun getIntrinsicWidth() = (38 * d).toInt()
    override fun getIntrinsicHeight() = (38 * d).toInt()
    override fun isStateful() = true
    override fun onStateChange(s: IntArray): Boolean {
        val e = s.contains(android.R.attr.state_enabled)
        return (e != on).also { if (it) { on = e; invalidateSelf() } }
    }

    override fun draw(c: Canvas) {
        val cx = bounds.exactCenterX(); val cy = bounds.exactCenterY()
        val r = (9f + 2f * t) * d
        val hr = r + 8 * d
        val k = if (on) 1f else 0.3f
        if (on) {
            val a = 0.4f + 0.6f * t
            halo.shader = RadialGradient(cx, cy, hr,
                intArrayOf(accent.a(a), accent.a(a), accent.a(0f)),
                floatArrayOf(0f, r / hr, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, hr, halo)
        }
        disc.color = accent.a(k); c.drawCircle(cx, cy, r, disc)
        ring.color = Color.WHITE.a(k); c.drawCircle(cx, cy, r * 5f / 9f, ring)
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Aplica track + thumb animado (18 -> 22 dp en 150 ms). */
fun SeekBar.applyAurora() {
    val thumbD = AuroraThumbDrawable(resources.displayMetrics.density)
    thumb = thumbD
    fun go(to: Float) = ValueAnimator.ofFloat(thumbD.t, to).apply {
        duration = 150; interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
        addUpdateListener { thumbD.t = it.animatedValue as Float }
    }.start()
    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {}
        override fun onStartTrackingTouch(s: SeekBar?) = go(1f)
        override fun onStopTrackingTouch(s: SeekBar?) = go(0f)
    })
}

/** Cambia el gradiente del slider al acento del tema en tiempo de ejecucion. */
fun SeekBar.setAuroraAccent(start: Int, end: Int) {
    val layer = progressDrawable as android.graphics.drawable.LayerDrawable
    val clip = layer.findDrawableByLayerId(android.R.id.progress) as android.graphics.drawable.ClipDrawable
    ((clip.drawable as android.graphics.drawable.StateListDrawable).current as android.graphics.drawable.GradientDrawable).colors = intArrayOf(start, end)
}
