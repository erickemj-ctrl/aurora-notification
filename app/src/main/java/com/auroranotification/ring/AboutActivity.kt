package com.auroranotification.ring

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * F16 — Acerca de: identidad Aurora, créditos, privacidad y licencia.
 */
class AboutActivity : Activity() {

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }

        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.banner_aurora)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(140)
            )
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(2))
        })
        root.addView(TextView(this).apply {
            text = "v" + versionName() + " · " + getString(R.string.version_codename)
            textSize = 12f
            setTextColor(RingTheme.current.accent)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(2))
        })
        // F38: frase de identidad bajo la versión
        root.addView(TextView(this).apply {
            text = getString(R.string.app_tagline)
            textSize = 11f
            setTextColor(RingTheme.TEXT_SECONDARY)
            alpha = 0.75f
            letterSpacing = 0.04f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        })
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            addView(TextView(this@AboutActivity).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(
                        RingTheme.VIOLETA.dotOn, RingTheme.NEON.dotOn, RingTheme.AURORA.dotOn
                    )
                )
                layoutParams = LinearLayout.LayoutParams(dp(160), dp(3))
            })
        })

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(32))
        }

        content.addView(card(getString(R.string.about_series_title)) {
            it.addView(body(getString(R.string.about_series_body, getString(R.string.app_name))))
        })
        content.addView(card(getString(R.string.about_credits_title)) {
            it.addView(body(getString(R.string.about_credits_body)))
        })
        content.addView(card(getString(R.string.about_privacy_title)) {
            it.addView(body(getString(R.string.about_privacy_body)))
        })
        content.addView(card(getString(R.string.about_license_title)) {
            it.addView(body(getString(R.string.about_license_body, getString(R.string.app_name))))
        })
        content.addView(Button(this).apply {
            text = getString(R.string.btn_done)
            setOnClickListener { finish() }
        })

        root.addView(content)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun card(title: String, build: (LinearLayout) -> Unit): LinearLayout {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, 0)
        }
        wrap.addView(TextView(this).apply {
            text = title
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(RingTheme.current.accent)
            letterSpacing = 0.08f
            setPadding(dp(4), 0, 0, dp(8))
        })
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(18, 24, 32))
                cornerRadius = dp(20).toFloat()
            }
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        build(card)
        wrap.addView(card)
        return wrap
    }

    private fun body(text: String) = TextView(this).apply {
        this.text = text
        textSize = 12f
        setTextColor(RingTheme.TEXT_SECONDARY)
    }

    private fun versionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "0.1.0"
    }.getOrDefault("0.1.0")

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
