package com.auroranotification.ring

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.VideoView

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
            // F82: el encabezado de la sección es «About Aurora Ring»
            text = getString(R.string.about_title)
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(2))
        })
        root.addView(TextView(this).apply {
            text = "v" + versionName() + " · " + getString(R.string.version_codename)
            textSize = 12f
            setTextColor(UiAccent.get(this))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(2))
        })
        // F38: frase de identidad bajo la versión — F82: eslogan del About
        root.addView(TextView(this).apply {
            text = getString(R.string.about_slogan)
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

        // F82: contenido nuevo del About (EMJ Apps) — primero la identidad
        content.addView(card(getString(R.string.about_desc_title)) {
            it.addView(body(getString(R.string.about_desc_body)))
        })
        // F90: ver el video de bienvenida bajo demanda (el mismo de la primera
        // instalación) — solo cuando el usuario lo pide
        content.addView(card(getString(R.string.about_video_title)) {
            it.addView(body(getString(R.string.about_video_desc)))
            it.addView(Button(this@AboutActivity).apply {
                text = getString(R.string.about_video_btn)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
                setOnClickListener { showWelcomeVideo() }
            })
        })
        // F82: logo original de EMJ Apps (sin redibujar, proporción intacta,
        // FIT_CENTER con espacio alrededor) + crédito de creación
        content.addView(card(getString(R.string.about_dev_title)) {
            it.addView(ImageView(this@AboutActivity).apply {
                setImageResource(R.drawable.emj_apps_logo)
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = getString(R.string.about_logo_desc)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(150)
                ).apply { gravity = Gravity.CENTER_HORIZONTAL }
            })
            it.addView(body(getString(R.string.about_dev_body)).apply {
                setPadding(0, dp(14), 0, 0)
            })
        })
        content.addView(card(getString(R.string.about_tools_title)) {
            fun sub(t: String) = TextView(this@AboutActivity).apply {
                text = t
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding(0, dp(8), 0, dp(2))
            }
            it.addView(sub(getString(R.string.about_tools_chatgpt)))
            it.addView(body(getString(R.string.about_tools_chatgpt_body)))
            it.addView(sub(getString(R.string.about_tools_opencode)))
            it.addView(body(getString(R.string.about_tools_opencode_body)))
            it.addView(body(getString(R.string.about_tools_note)).apply {
                setPadding(0, dp(10), 0, 0)
                alpha = 0.85f
            })
        })
        content.addView(card(getString(R.string.about_thanks_title)) {
            it.addView(body(getString(R.string.about_thanks_body)))
            it.addView(TextView(this@AboutActivity).apply {
                text = getString(R.string.about_thanks_sign)
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(UiAccent.get(this@AboutActivity))
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, dp(2))
            })
            it.addView(TextView(this@AboutActivity).apply {
                text = getString(R.string.about_thanks_slogan)
                textSize = 11f
                setTypeface(typeface, Typeface.ITALIC)
                setTextColor(RingTheme.TEXT_SECONDARY)
                gravity = Gravity.CENTER
            })
        })
        // F16: secciones informativas existentes (se conservan intactas)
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

    // ---------- F90: video de bienvenida bajo demanda (diálogo a pantalla completa) ----------

    private fun showWelcomeVideo() {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val video = VideoView(this)
        video.setOnPreparedListener { mp ->
            mp.isLooping = true
            mp.setVolume(0f, 0f)   // el archivo sale sin audio
            video.start()
        }
        video.setVideoURI(Uri.parse("android.resource://$packageName/raw/aurora_welcome"))
        //9:16 centrado, sin deformar (misma cuenta que en el onboarding)
        val dm = resources.displayMetrics
        var vW = dm.widthPixels
        var vH = (vW * 16f / 9f).toInt()
        if (vH > dm.heightPixels) {
            vH = dm.heightPixels
            vW = (vH * 9f / 16f).toInt()
        }
        val close = Button(this).apply {
            text = "✕"
            textSize = 18f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#66000000"))
            }
            setOnClickListener { dialog.dismiss() }
        }
        val frame = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(video, FrameLayout.LayoutParams(vW, vH, Gravity.CENTER))
            addView(close, FrameLayout.LayoutParams(dp(48), dp(48)).apply {
                gravity = Gravity.TOP or Gravity.END
                setMargins(dp(16), dp(28), dp(16), dp(16))
            })
        }
        dialog.setContentView(frame)
        dialog.setOnDismissListener { runCatching { video.stopPlayback() } }
        dialog.show()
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
            setTextColor(UiAccent.get(this))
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
