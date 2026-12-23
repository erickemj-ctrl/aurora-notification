package com.auroranotification.ring

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.VideoView

/**
 * F16 — Acerca de: identidad Aurora, créditos, privacidad y licencia.
 */
class AboutActivity : Activity() {

    companion object {
        /** Página de donación de Ko-fi (panel simplificado, sin JS de terceros). */
        const val KOFI_URL = "https://ko-fi.com/emjapps/donate"
    }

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
        // F127: apoyo del proyecto (Ko-fi). Es un enlace normal: se abre en el
        // navegador externo, así que la app NO necesita el permiso INTERNET
        // (REQ-007 intacto, sin permisos nuevos).
        content.addView(card(getString(R.string.about_support_title)) {
            it.addView(body(getString(R.string.about_support_body)))
            it.addView(TextView(this@AboutActivity).apply {
                text = getString(R.string.about_support_amounts)
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(UiAccent.get(this@AboutActivity))
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(4))
            })
            it.addView(Button(this@AboutActivity).apply {
                text = getString(R.string.about_support_btn)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
                setOnClickListener {
                    val ok = runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KOFI_URL)))
                    }.isSuccess
                    android.util.Log.d("AuroraDbg", "F127 ko-fi desde Acerca open=$ok")
                }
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

    // ---------- F95: video bajo demanda — EL MISMO popup que la bienvenida ----------

    private fun showWelcomeVideo() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val videoW = dp(260)
        val videoH = (videoW * 16f / 9f).toInt()   //9:16 exacto, sin deformar

        val video = VideoView(this).apply {
            alpha = 0f
            setOnPreparedListener { mp ->
                mp.isLooping = false              // UNA vez, como en la bienvenida
                animate().alpha(1f).setDuration(300).start()
                start()
            }
            setOnCompletionListener { runCatching { dialog.dismiss() } }   // fin → sola
            setOnErrorListener { _, _, _ ->
                runCatching { dialog.dismiss() }
                true
            }
            layoutParams = LinearLayout.LayoutParams(videoW, videoH)
        }
        video.setVideoURI(Uri.parse("android.resource://$packageName/raw/aurora_welcome"))

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(video)
        }

        dialog.setContentView(box)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.window?.setBackgroundDrawable(GradientDrawable().apply {
            cornerRadius = dp(26).toFloat()
            setColor(Color.rgb(11, 16, 32))                    // superficie #0B1020
            setStroke(dp(1), Color.parseColor("#33FFFFFF"))
        })
        dialog.window?.setDimAmount(0.65f)
        dialog.setCancelable(true)                             // Back o toque fuera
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
