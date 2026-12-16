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

        content.addView(card("La serie de versiones") {
            it.addView(body(
                "Cada versión de " + getString(R.string.app_name) + " lleva su verso.\n\n" +
                "v0.1.0 — Lights dancing in the sky\n" +
                "v0.2.0-beta — Lights dancing in the sky (beta)\n" +
                "v0.3.0-beta — First light over the horizon (próxima versión)"
            ))
        })
        content.addView(card("Créditos") {
            it.addView(body(
                "· Icono de la app y diseños \"Ícono Aurora con anillo de actividad " +
                "neón\" y \"Aurora Noti\": autor del proyecto.\n" +
                "· Banner Aurora: arte del autor del proyecto.\n" +
                "· Mockups de dispositivos: creados para este proyecto (30 modelos).\n" +
                "· Referencia visual: el indicador circular presentado por Apple para " +
                "el iPhone Duo (2026). Implementación, glifos y animaciones son propios; " +
                "no se usan assets de Apple."
            ))
        })
        content.addView(card("Privacidad") {
            it.addView(body(
                "· La app NO tiene permiso INTERNET: no puede enviar ni recibir datos.\n" +
                "· El contenido de las notificaciones nunca se lee ni se guarda; solo se " +
                "usa el nombre del paquete para dibujar su icono.\n" +
                "· La detección de apps (accesibilidad) solo observa qué app está en " +
                "primer plano; no lee el contenido de la pantalla.\n" +
                "· Los ajustes viven solo en tu teléfono."
            ))
        })
        content.addView(card("Licencia") {
            it.addView(body(
                "Apache License 2.0 — puedes usar, modificar y compartir la app " +
                "respetando la licencia (ver archivo LICENSE del proyecto).\n\n" +
                getString(R.string.app_name) + " · Aurora suite · Hecho con cariño."
            ))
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
