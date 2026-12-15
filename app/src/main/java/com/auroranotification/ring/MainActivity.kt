package com.auroranotification.ring

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Onboarding de permisos (F1B) + control del ring.
 */
class MainActivity : Activity() {

    private val stateProviders = mutableMapOf<TextView, () -> String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)   // F7/F8: tema persistido

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(56))
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(RingTheme.current.accent)   // F6/F7: acento del tema
            setPadding(0, dp(8), 0, dp(4))
        })

        root.addView(title(getString(R.string.onboarding_title)))
        root.addView(body(getString(R.string.onboarding_hint)))
        root.addView(body(getString(R.string.miui_hint)))

        root.addView(permRow(
            getString(R.string.perm_overlay),
            getString(R.string.perm_overlay_desc),
            { Settings.canDrawOverlays(this) },
            {
                startActivity(Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                ))
            }
        ))

        root.addView(permRow(
            getString(R.string.perm_notif),
            getString(R.string.perm_notif_desc),
            { notificationPermissionGranted() },
            { requestRuntimePermissions() }
        ))

        root.addView(permRow(
            getString(R.string.perm_phone),
            getString(R.string.perm_phone_desc),
            { phonePermissionGranted() },
            { requestRuntimePermissions() }
        ))

        root.addView(permRow(
            getString(R.string.perm_listener),
            getString(R.string.perm_listener_desc),
            { listenerEnabled() },
            { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        ))

        root.addView(title(getString(R.string.size_title)))
        val sizeLabel = TextView(this).apply { textSize = 13f }
        fun refreshLabel(dpValue: Float) {
            sizeLabel.text = getString(R.string.size_value, dpValue)
        }
        refreshLabel(RingSettings.sizeDp(this))
        val seek = SeekBar(this).apply {
            max = ((RingSettings.MAX_SIZE_DP - RingSettings.MIN_SIZE_DP) * 2).toInt()
            progress = ((RingSettings.sizeDp(this@MainActivity) - RingSettings.MIN_SIZE_DP) * 2).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val dpValue = RingSettings.MIN_SIZE_DP + p / 2f
                    refreshLabel(dpValue)
                    if (fromUser) {
                        RingSettings.setSizeDp(this@MainActivity, dpValue)
                        RingEvents.onSettingsChanged?.invoke()
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(sizeLabel)
        root.addView(seek)

        // F8: tamaño del icono central
        root.addView(title(getString(R.string.icon_size_title)))
        val iconLabel = TextView(this).apply { textSize = 13f }
        fun refreshIconLabel(v: Float) {
            iconLabel.text = getString(R.string.icon_size_value, (v * 100).toInt())
        }
        refreshIconLabel(RingSettings.glyphScale(this))
        val iconSeek = SeekBar(this).apply {
            max = ((RingSettings.MAX_GLYPH_SCALE - RingSettings.MIN_GLYPH_SCALE) / 0.05f).toInt()
            progress =
                ((RingSettings.glyphScale(this@MainActivity) - RingSettings.MIN_GLYPH_SCALE) / 0.05f).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = RingSettings.MIN_GLYPH_SCALE + p * 0.05f
                    refreshIconLabel(v)
                    if (fromUser) {
                        RingSettings.setGlyphScale(this@MainActivity, v)
                        RingEvents.onSettingsChanged?.invoke()
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(iconLabel)
        root.addView(iconSeek)

        // F7: selector de tema del ring
        root.addView(title(getString(R.string.theme_title)))
        val themeLabel = TextView(this).apply { textSize = 13f }
        stateProviders[themeLabel] = { "Tema actual: ${RingTheme.current.name}" }
        root.addView(themeLabel)
        for (row in RingTheme.ALL.chunked(4)) {
            root.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                for (th in row) {
                    addView(Button(this@MainActivity).apply {
                        text = th.name
                        textSize = 12f
                        setOnClickListener {
                            RingTheme.select(th.id)
                            RingSettings.setThemeId(this@MainActivity, th.id)
                            RingEvents.onSettingsChanged?.invoke()
                            refreshStates()
                        }
                    }, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ))
                }
            })
        }
        root.addView(Button(this).apply {
            text = getString(R.string.btn_random_theme)
            setOnClickListener {
                val t = RingTheme.randomCustom()
                RingTheme.setCustom(t)
                RingSettings.saveCustomTheme(this@MainActivity, t)
                RingSettings.setThemeId(this@MainActivity, "custom")
                RingEvents.onSettingsChanged?.invoke()
                refreshStates()
            }
        })

        root.addView(Button(this).apply {
            text = getString(R.string.btn_reubicar)
            setOnClickListener {
                startActivity(Intent(this@MainActivity, ReubicarActivity::class.java))
            }
        })

        root.addView(title("Ring"))
        root.addView(Button(this).apply {
            text = getString(R.string.btn_start_ring)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(
                        this@MainActivity,
                        R.string.perm_overlay_desc, Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                RingOverlayService.start(this@MainActivity)
                refreshStates()
                // I-004: el servicio se marca activo en su onCreate (asíncrono);
                // se refresca de nuevo tras un margen.
                it.postDelayed({ refreshStates() }, 600)
            }
        })
        root.addView(Button(this).apply {
            text = getString(R.string.btn_stop_ring)
            setOnClickListener {
                RingOverlayService.stop(this@MainActivity)
                refreshStates()
            }
        })
        root.addView(TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(8), 0, 0)
            stateProviders[this] = {
                if (RingOverlayService.isRunning) "Ring: activo" else "Ring: detenido"
            }
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refreshStates()
    }

    // ---------- UI ----------

    private fun permRow(
        name: String,
        desc: String,
        isGranted: () -> Boolean,
        onAction: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(4))
        }
        row.addView(TextView(this).apply {
            text = name
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        })
        row.addView(TextView(this).apply {
            text = desc
            textSize = 12f
            alpha = 0.7f
        })
        val state = TextView(this).apply { textSize = 13f }
        stateProviders[state] = {
            if (isGranted()) getString(R.string.state_granted) else getString(R.string.state_missing)
        }
        val action = Button(this).apply {
            text = when (name) {
                getString(R.string.perm_overlay),
                getString(R.string.perm_listener) -> getString(R.string.btn_open_settings)
                else -> getString(R.string.btn_grant)
            }
            setOnClickListener {
                onAction()
                refreshStates()
            }
        }
        row.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(state)
            addView(action, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(16) })
        })
        return row
    }

    private fun title(text: String) = TextView(this).apply {
        this.text = text
        textSize = 18f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(RingTheme.TEXT_PRIMARY)   // F6
        setPadding(0, dp(16), 0, dp(4))
    }

    private fun body(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        alpha = 0.8f
    }

    private fun refreshStates() {
        for ((view, provider) in stateProviders) {
            view.text = provider()
        }
    }

    // ---------- Permisos ----------

    private fun notificationPermissionGranted(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun phonePermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    private fun listenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver, "enabled_notification_listeners"
        ) ?: return false
        val component = ComponentName(this, AuroraNotificationListener::class.java).flattenToString()
        return flat.contains(component)
    }

    private fun requestRuntimePermissions() {
        val needed = mutableListOf<String>()
        if (!notificationPermissionGranted()) needed.add(Manifest.permission.POST_NOTIFICATIONS)
        if (!phonePermissionGranted()) needed.add(Manifest.permission.READ_PHONE_STATE)
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
