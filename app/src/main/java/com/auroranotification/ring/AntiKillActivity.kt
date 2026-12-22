package com.auroranotification.ring

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * R2 (Lote A) — Guía anti-kill: el sistema del fabricante mata los servicios
 * en segundo plano y el ring desaparece sin avisar (pitfall nº1 del benchmark;
 * el Xiaomi del usuario es el caso más delicado).
 *
 * Muestra la lista de pasos según la familia detectada (Xiaomi/MIUI, Samsung,
 * Huawei, ColorOS, Vivo o Android stock), con botón «Abrir» cuando se puede
 * llegar directo a la pantalla del sistema (intent del fabricante con
 * respaldo a los ajustes de la app) y casilla «Ya lo hice» persistida.
 * Sin permisos nuevos.
 */
class AntiKillActivity : Activity() {

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    /** Un paso de la guía: [destinos] vacío = es manual (sin botón). */
    private data class Paso(val titulo: Int, val detalle: Int, val destinos: List<Intent>)

    private fun appDetails() = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:$packageName")
    )

    private fun cls(pkg: String, cmp: String) = Intent().setClassName(pkg, cmp)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)
        val accent = RingTheme.current.accent

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(RingTheme.SCREEN_BG)
            setPadding(dp(20), dp(28), dp(20), dp(16))
        }

        // Barra: volver + título
        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@AntiKillActivity).apply {
                text = "‹"
                textSize = 26f
                setTextColor(accent)
                setPadding(0, 0, dp(14), 0)
                setOnClickListener { finish() }
            })
            addView(TextView(this@AntiKillActivity).apply {
                text = getString(R.string.kill_name)
                textSize = 20f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(accent)
            })
        })

        val familia = familia()
        val pasos = pasosDe(familia)

        root.addView(TextView(this).apply {
            text = getString(R.string.kill_device, deviceLabel(), familiaLabel(familia))
            textSize = 12f
            setTextColor(accent)
            setPadding(0, dp(8), 0, dp(2))
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.kill_intro)
            textSize = 12.5f
            setTextColor(RingTheme.TEXT_SECONDARY)
            setPadding(0, dp(4), 0, dp(10))
        })

        pasos.forEachIndexed { i, paso -> root.addView(filaPaso(i, paso, familia)) }

        root.addView(TextView(this).apply {
            text = getString(R.string.kill_note)
            textSize = 11.5f
            setTextColor(RingTheme.TEXT_SECONDARY)
            alpha = 0.75f
            setPadding(0, dp(16), 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    // ---------- UI de un paso ----------

    private fun filaPaso(idx: Int, paso: Paso, familia: String): LinearLayout {
        val id = "$familia:$idx"
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(10))
            addView(TextView(this@AntiKillActivity).apply {
                text = getString(paso.titulo)
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(RingTheme.TEXT_PRIMARY)
            })
            addView(TextView(this@AntiKillActivity).apply {
                text = getString(paso.detalle)
                textSize = 12f
                setTextColor(RingTheme.TEXT_SECONDARY)
                setPadding(0, dp(2), 0, 0)
            })
            val fila = LinearLayout(this@AntiKillActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, 0)
                if (paso.destinos.isNotEmpty()) {
                    addView(Button(this@AntiKillActivity).apply {
                        text = getString(R.string.kill_open)
                        textSize = 12f
                        minHeight = 0
                        minimumHeight = 0
                        setPadding(dp(14), dp(6), dp(14), dp(6))
                        setOnClickListener { abrir(paso.destinos) }
                    })
                }
                addView(CheckBox(this@AntiKillActivity).apply {
                    text = getString(R.string.kill_done)
                    isChecked = RingSettings.guideDone(this@AntiKillActivity).contains(id)
                    textSize = 12f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                    setOnCheckedChangeListener { _, on ->
                        RingSettings.setGuideDone(this@AntiKillActivity, id, on)
                    }
                }, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(10) })
            }
            addView(fila)
        }
    }

    /** Prueba cada intent en orden; si ninguno abre, avisa. */
    private fun abrir(destinos: List<Intent>) {
        for (d in destinos) {
            if (runCatching { startActivity(d) }.isSuccess) return
        }
        Toast.makeText(this, R.string.kill_open_fail, Toast.LENGTH_SHORT).show()
    }

    // ---------- Familia del sistema ----------

    private fun familia(): String {
        val m = (Build.MANUFACTURER + " " + Build.BRAND + " " + Build.DISPLAY).lowercase()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ||
                m.contains("miui") || m.contains("hyperos") -> "xiaomi"
            m.contains("samsung") -> "samsung"
            m.contains("huawei") || m.contains("honor") -> "huawei"
            m.contains("oppo") || m.contains("realme") || m.contains("oneplus") ||
                m.contains("coloros") -> "coloros"
            m.contains("vivo") || m.contains("iqoo") -> "vivo"
            else -> "stock"
        }
    }

    private fun familiaLabel(f: String) = when (f) {
        "xiaomi" -> getString(R.string.kill_fam_xiaomi)
        "samsung" -> getString(R.string.kill_fam_samsung)
        "huawei" -> getString(R.string.kill_fam_huawei)
        "coloros" -> getString(R.string.kill_fam_coloros)
        "vivo" -> getString(R.string.kill_fam_vivo)
        else -> getString(R.string.kill_fam_stock)
    }

    private fun deviceLabel() = "${Build.MANUFACTURER} ${Build.MODEL}"

    private fun pasosDe(f: String): List<Paso> = when (f) {
        "xiaomi" -> listOf(
            Paso(
                R.string.kill_x1_t, R.string.kill_x1_d,
                listOf(
                    cls(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    ),
                    appDetails()
                )
            ),
            Paso(R.string.kill_x2_t, R.string.kill_x2_d, listOf(appDetails())),
            Paso(R.string.kill_x3_t, R.string.kill_x3_d, emptyList())
        )
        "samsung" -> listOf(
            Paso(R.string.kill_s1_t, R.string.kill_s1_d, listOf(appDetails())),
            Paso(R.string.kill_s2_t, R.string.kill_s2_d, emptyList()),
            Paso(R.string.kill_s3_t, R.string.kill_s3_d, emptyList())
        )
        "huawei" -> listOf(
            Paso(
                R.string.kill_h1_t, R.string.kill_h1_d,
                listOf(
                    cls(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.optimize.process.ProtectActivity"
                    ),
                    appDetails()
                )
            ),
            Paso(R.string.kill_h2_t, R.string.kill_h2_d, listOf(appDetails())),
            Paso(R.string.kill_h3_t, R.string.kill_h3_d, emptyList())
        )
        "coloros" -> listOf(
            Paso(
                R.string.kill_c1_t, R.string.kill_c1_d,
                listOf(
                    cls(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                    ),
                    appDetails()
                )
            ),
            Paso(R.string.kill_c2_t, R.string.kill_c2_d, listOf(appDetails())),
            Paso(R.string.kill_c3_t, R.string.kill_c3_d, emptyList())
        )
        "vivo" -> listOf(
            Paso(
                R.string.kill_v1_t, R.string.kill_v1_d,
                listOf(
                    cls(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    ),
                    appDetails()
                )
            ),
            Paso(R.string.kill_v2_t, R.string.kill_v2_d, listOf(appDetails())),
            Paso(R.string.kill_v3_t, R.string.kill_v3_d, emptyList())
        )
        else -> listOf(
            Paso(R.string.kill_p1_t, R.string.kill_p1_d, emptyList()),
            Paso(R.string.kill_p2_t, R.string.kill_p2_d, listOf(appDetails())),
            Paso(R.string.kill_p3_t, R.string.kill_p3_d, emptyList())
        )
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density + 0.5f).toInt()
}
