package com.auroranotification.ring

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * F10 — Experiencia Aurora en la configuración:
 * fondo negro puro, banner de aurora con "Aurora Notification" y la versión
 * con nombre poético ("Lights dancing in the sky"), y menú organizado en
 * tarjetas con la identidad Aurora.
 */
class MainActivity : Activity() {

    private val stateProviders = mutableMapOf<TextView, () -> String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)   // F7/F8: tema persistido
        // F20: guía de inicio la primera vez (se relanza desde Información)
        if (!RingSettings.onboardingDone(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)   // F10: negro puro
        }

        // ---------- Cabecera Aurora ----------
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.banner_aurora)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(170)
            )
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(2))
        })
        root.addView(TextView(this).apply {
            text = "v" + versionName() + " · " + getString(R.string.version_codename)
            textSize = 12f
            setTextColor(RingTheme.current.accent)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        })
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            addView(TextView(this@MainActivity).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(
                        RingTheme.VIOLETA.dotOn, RingTheme.NEON.dotOn, RingTheme.AURORA.dotOn
                    )
                )
                layoutParams = LinearLayout.LayoutParams(dp(180), dp(3))
            })
        })

        // ---------- Contenido ----------
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(48))
        }

        // SECCIÓN: Permisos
        content.addView(section(getString(R.string.section_permissions)) { card ->
            card.addView(body(getString(R.string.onboarding_hint)))
            card.addView(permRow(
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
            card.addView(permRow(
                getString(R.string.perm_notif),
                getString(R.string.perm_notif_desc),
                { notificationPermissionGranted() },
                { requestRuntimePermissions() }
            ))
            card.addView(permRow(
                getString(R.string.perm_phone),
                getString(R.string.perm_phone_desc),
                { phonePermissionGranted() },
                { requestRuntimePermissions() }
            ))
            card.addView(permRow(
                getString(R.string.perm_listener),
                getString(R.string.perm_listener_desc),
                { listenerEnabled() },
                { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            ))
            card.addView(body(getString(R.string.miui_hint)).apply {
                textSize = 11f
                alpha = 0.55f
                setPadding(0, dp(10), 0, 0)
            })
        })

        // SECCIÓN: Apariencia
        content.addView(section(getString(R.string.section_appearance)) { card ->
            // F22/F23: modo de visualización — tarjetas lado a lado, nombre arriba y vista previa real
            card.addView(label("Modo de visualización"))
            card.addView(body("Toca una tarjeta para elegir. La isla se expande al mantenerla pulsada y se colapsa al volver a mantener."))
            val ringCardBg = GradientDrawable()
            val islandCardBg = GradientDrawable()
            fun styleModeCard(bg: GradientDrawable, selected: Boolean) {
                bg.setColor(Color.rgb(30, 38, 50))
                bg.cornerRadius = dp(16).toFloat()
                bg.setStroke(
                    if (selected) dp(2) else dp(1),
                    if (selected) RingTheme.current.accent else Color.rgb(55, 65, 80)
                )
            }
            fun refreshModeCards() {
                val island = RingSettings.displayMode(this@MainActivity) == RingSettings.MODE_ISLAND
                styleModeCard(ringCardBg, !island)
                styleModeCard(islandCardBg, island)
            }
            fun modeCard(bg: GradientDrawable, title: String, preview: View, onClick: () -> Unit): LinearLayout {
                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    background = bg
                    setPadding(dp(10), dp(10), dp(10), dp(12))
                    setOnClickListener { onClick() }
                }
                col.addView(TextView(this).apply {
                    text = title
                    textSize = 13f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                })
                col.addView(preview)
                return col
            }
            val ringPreview = RingView(this).apply {
                ringSizePx = dp(58).toFloat()
                update(RingStatus(batteryPct = 72, onWifi = true, signalLevel = 3))
                layoutParams = LinearLayout.LayoutParams(dp(58), dp(58))
            }
            val islandPreview = IslandView(this).apply {
                scaleFactor = 0.55f
                update(RingStatus(batteryPct = 72, onWifi = true, signalLevel = 3))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(54)
                )
            }
            val ringCard = modeCard(ringCardBg, "Ring", ringPreview) {
                RingSettings.setDisplayMode(this@MainActivity, RingSettings.MODE_RING)
                RingEvents.onSettingsChanged?.invoke()
                refreshModeCards()
            }
            val islandCard = modeCard(islandCardBg, "Dynamic Island", islandPreview) {
                RingSettings.setDisplayMode(this@MainActivity, RingSettings.MODE_ISLAND)
                RingEvents.onSettingsChanged?.invoke()
                refreshModeCards()
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(ringCard, LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ))
                addView(islandCard, LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(10) })
            })
            refreshModeCards()

            // Tamaño del ring
            val sizeLabel = TextView(this).apply { textSize = 13f }
            fun refreshSizeLabel(v: Float) {
                sizeLabel.text = getString(R.string.size_value, v)
            }
            refreshSizeLabel(RingSettings.sizeDp(this))
            sizeLabel.setTextColor(RingTheme.TEXT_SECONDARY)
            card.addView(label("Tamaño del ring"))
            card.addView(sizeLabel)
            card.addView(SeekBar(this).apply {
                max = ((RingSettings.MAX_SIZE_DP - RingSettings.MIN_SIZE_DP) * 2).toInt()
                progress =
                    ((RingSettings.sizeDp(this@MainActivity) - RingSettings.MIN_SIZE_DP) * 2).toInt()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        val v = RingSettings.MIN_SIZE_DP + p / 2f
                        refreshSizeLabel(v)
                        if (fromUser) {
                            RingSettings.setSizeDp(this@MainActivity, v)
                            RingEvents.onSettingsChanged?.invoke()
                        }
                    }

                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            })

            // Tamaño del icono
            val iconLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            fun refreshIconLabel(v: Float) {
                iconLabel.text = getString(R.string.icon_size_value, (v * 100).toInt())
            }
            refreshIconLabel(RingSettings.glyphScale(this))
            card.addView(label("Tamaño del icono").apply { setPadding(0, dp(14), 0, 0) })
            card.addView(iconLabel)
            card.addView(SeekBar(this).apply {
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
            })

            // Temas
            val themeLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            stateProviders[themeLabel] = { "Tema actual: ${RingTheme.current.name}" }
            card.addView(label("Tema del ring").apply { setPadding(0, dp(14), 0, 0) })
            card.addView(themeLabel)
            for (row in RingTheme.ALL.chunked(4)) {
                card.addView(LinearLayout(this).apply {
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
            card.addView(Button(this).apply {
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

            // F16: porcentaje de batería y háptica
            card.addView(permRow(
                "Mostrar porcentaje de batería",
                "Solo aparece si lo activas. Cifra dentro del ring, con el color del nivel",
                { RingSettings.showBatteryPct(this) },
                {
                    RingSettings.setShowBatteryPct(this, !RingSettings.showBatteryPct(this))
                    RingEvents.onSettingsChanged?.invoke()
                    refreshStates()
                },
                actionLabel = "Mostrar / Ocultar",
                grantedText = "Visible",
                missingText = "Oculto"
            ))
            card.addView(permRow(
                "Feedback háptico",
                "Vibración corta al usar el ring y cambiar ajustes",
                { RingSettings.hapticsEnabled(this) },
                {
                    RingSettings.setHapticsEnabled(this, !RingSettings.hapticsEnabled(this))
                    refreshStates()
                },
                actionLabel = "Activar / Desactivar",
                grantedText = "Activado",
                missingText = "Desactivado"
            ))
        })

        // SECCIÓN: Animaciones (F15)
        // SECCIÓN: Dynamic Island (F23) — posición y tamaño de la píldora
        content.addView(section("Dynamic Island") { card ->
            card.addView(body("Ajustes de la píldora superior. Se ven en el modo Dynamic Island; en modo Ring se guardan para cuando vuelvas a él."))
            card.addView(label("Posición"))
            val posBarBtn = Button(this).apply { text = "Arriba (en la barra)" }
            val posBelowBtn = Button(this).apply { text = "Debajo de la barra" }
            fun refreshPosButtons() {
                val bar = RingSettings.islandPosition(this@MainActivity) == RingSettings.ISLAND_POS_BAR
                posBarBtn.setBackgroundColor(if (bar) RingTheme.current.accent else Color.rgb(45, 55, 70))
                posBelowBtn.setBackgroundColor(if (!bar) RingTheme.current.accent else Color.rgb(45, 55, 70))
                posBarBtn.setTextColor(if (bar) Color.BLACK else Color.WHITE)
                posBelowBtn.setTextColor(if (!bar) Color.BLACK else Color.WHITE)
            }
            posBarBtn.setOnClickListener {
                RingSettings.setIslandPosition(this@MainActivity, RingSettings.ISLAND_POS_BAR)
                RingEvents.onSettingsChanged?.invoke()
                refreshPosButtons()
            }
            posBelowBtn.setOnClickListener {
                RingSettings.setIslandPosition(this@MainActivity, RingSettings.ISLAND_POS_BELOW)
                RingEvents.onSettingsChanged?.invoke()
                refreshPosButtons()
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(posBarBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(posBelowBtn, LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(10) })
            })
            refreshPosButtons()

            card.addView(label("Tamaño"))
            val sizeSBtn = Button(this).apply { text = "Pequeño" }
            val sizeMBtn = Button(this).apply { text = "Normal" }
            val sizeLBtn = Button(this).apply { text = "Grande" }
            fun refreshSizeButtons() {
                val s = RingSettings.islandScale(this@MainActivity)
                val selS = kotlin.math.abs(s - RingSettings.ISLAND_SCALE_S) < 0.01f
                val selM = kotlin.math.abs(s - RingSettings.ISLAND_SCALE_M) < 0.01f
                val selL = kotlin.math.abs(s - RingSettings.ISLAND_SCALE_L) < 0.01f
                sizeSBtn.setBackgroundColor(if (selS) RingTheme.current.accent else Color.rgb(45, 55, 70))
                sizeMBtn.setBackgroundColor(if (selM) RingTheme.current.accent else Color.rgb(45, 55, 70))
                sizeLBtn.setBackgroundColor(if (selL) RingTheme.current.accent else Color.rgb(45, 55, 70))
                sizeSBtn.setTextColor(if (selS) Color.BLACK else Color.WHITE)
                sizeMBtn.setTextColor(if (selM) Color.BLACK else Color.WHITE)
                sizeLBtn.setTextColor(if (selL) Color.BLACK else Color.WHITE)
            }
            sizeSBtn.setOnClickListener {
                RingSettings.setIslandScale(this@MainActivity, RingSettings.ISLAND_SCALE_S)
                RingEvents.onSettingsChanged?.invoke(); refreshSizeButtons()
            }
            sizeMBtn.setOnClickListener {
                RingSettings.setIslandScale(this@MainActivity, RingSettings.ISLAND_SCALE_M)
                RingEvents.onSettingsChanged?.invoke(); refreshSizeButtons()
            }
            sizeLBtn.setOnClickListener {
                RingSettings.setIslandScale(this@MainActivity, RingSettings.ISLAND_SCALE_L)
                RingEvents.onSettingsChanged?.invoke(); refreshSizeButtons()
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(sizeSBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(sizeMBtn, LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(8) })
                addView(sizeLBtn, LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(8) })
            })
            refreshSizeButtons()
        })

        content.addView(section("Animaciones") { card ->
            val animLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            val animNames = mapOf(
                RingSettings.ANIM_UNFOLD to "Folding",
                RingSettings.ANIM_SOFT to "Suave",
                RingSettings.ANIM_CIRCLE to "Círculo",
                RingSettings.ANIM_SPRING to "Rebote",
            )
            stateProviders[animLabel] = {
                "Animación: ${animNames[RingSettings.animStyle(this)] ?: "Folding"} · " +
                    "Velocidad: " + when (RingSettings.animSpeed(this)) {
                        RingSettings.SPEED_FAST -> "Rápida"
                        RingSettings.SPEED_SLOW -> "Lenta"
                        else -> "Normal"
                    }
            }
            card.addView(label("Estilo de animación"))
            card.addView(animLabel)
            for (row in animNames.entries.chunked(4)) {
                card.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    for ((id, name) in row) {
                        addView(Button(this@MainActivity).apply {
                            text = name
                            textSize = 12f
                            setOnClickListener {
                                RingSettings.setAnimStyle(this@MainActivity, id)
                                RingEvents.onSettingsChanged?.invoke()
                                refreshStates()
                            }
                        }, LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        ))
                    }
                })
            }
            card.addView(label("Velocidad").apply { setPadding(0, dp(14), 0, 0) })
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                for ((id, name) in listOf(
                    RingSettings.SPEED_FAST to "Rápida",
                    RingSettings.SPEED_NORMAL to "Normal",
                    RingSettings.SPEED_SLOW to "Lenta",
                )) {
                    addView(Button(this@MainActivity).apply {
                        text = name
                        textSize = 12f
                        setOnClickListener {
                            RingSettings.setAnimSpeed(this@MainActivity, id)
                            RingEvents.onSettingsChanged?.invoke()
                            refreshStates()
                        }
                    }, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ))
                }
            })
            card.addView(Button(this).apply {
                text = getString(R.string.btn_preview_anim)
                setOnClickListener {
                    RingEvents.onPreviewAnimation?.invoke()
                }
            })
        })

        // SECCIÓN: Escenas (F16 — presets con nombre)
        content.addView(section("Escenas") { card ->
            card.addView(body(
                "Guarda tu combinación actual (tema, tamaños, animación, posición y " +
                    "porcentaje) con un nombre. También sirve para guardar tus " +
                    "combinaciones aleatorias favoritas tras pulsar 🎲."
            ))
            val nameField = EditText(this).apply {
                hint = "Nombre de la escena"
                setTextColor(RingTheme.TEXT_PRIMARY)
                setHintTextColor(RingTheme.TEXT_SECONDARY)
                background = GradientDrawable().apply {
                    setColor(Color.rgb(26, 32, 40))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            card.addView(nameField)
            card.addView(Button(this).apply {
                text = "Guardar escena actual"
                setOnClickListener {
                    val name = nameField.text.toString().trim()
                    if (name.isEmpty()) {
                        Toast.makeText(
                            this@MainActivity, "Ponle un nombre primero",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    RingSettings.savePreset(
                        this@MainActivity, name,
                        RingSettings.currentAsPreset(this@MainActivity)
                    )
                    hapticIfEnabled()
                    recreate()
                }
            })
            val names = RingSettings.presetNames(this)
            if (names.isEmpty()) {
                card.addView(body("Todavía no hay escenas guardadas."))
            } else {
                for (n in names) {
                    card.addView(LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(TextView(this@MainActivity).apply {
                            text = n
                            textSize = 14f
                            setTextColor(RingTheme.TEXT_PRIMARY)
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        addView(Button(this@MainActivity).apply {
                            text = "Aplicar"
                            textSize = 11f
                            setOnClickListener {
                                RingSettings.getPreset(this@MainActivity, n)?.let {
                                    RingSettings.applyPreset(this@MainActivity, it)
                                }
                                RingEvents.onSettingsChanged?.invoke()
                                hapticIfEnabled()
                                recreate()
                            }
                        })
                        addView(Button(this@MainActivity).apply {
                            text = "✕"
                            setOnClickListener {
                                RingSettings.deletePreset(this@MainActivity, n)
                                recreate()
                            }
                        })
                    })
                }
            }
        })

        // SECCIÓN: Comportamiento (F11/F12)
        content.addView(section(getString(R.string.section_behavior)) { card ->
            card.addView(body(getString(R.string.auto_hide_desc)))
            // F17: visibilidad manual del ring (también desde el tile de ajustes rápidos)
            card.addView(permRow(
                "Mostrar el ring",
                "Ocúltalo del todo cuando quieras. También puedes usar el tile de ajustes rápidos",
                { !RingSettings.userHidden(this) },
                {
                    RingSettings.setUserHidden(this, !RingSettings.userHidden(this))
                    RingEvents.onSettingsChanged?.invoke()
                    refreshStates()
                },
                actionLabel = "Mostrar / Ocultar",
                grantedText = "Visible",
                missingText = "Oculto"
            ))
            // F16c: gestos opcionales en el ring
            // F23: ocultar la vista (ring o isla) en modo horizontal
            card.addView(permRow(
                "Ocultar en horizontal",
                "El ring (o la isla) se esconde solo cuando giras el teléfono a horizontal — ideal para vídeos y juegos",
                { RingSettings.hideInLandscape(this) },
                {
                    RingSettings.setHideInLandscape(this, !RingSettings.hideInLandscape(this))
                    RingEvents.onSettingsChanged?.invoke()
                    refreshStates()
                },
                actionLabel = "Activar / Desactivar",
                grantedText = "Oculto en horizontal",
                missingText = "Visible siempre"
            ))
            card.addView(permRow(
                "Gestos en el ring",
                "Tocar abre la configuración; mantener = acciones rápidas. " +
                    "Desactivado: el ring es solo decorativo y los toques pasan a la app",
                { RingSettings.touchEnabled(this) },
                {
                    RingSettings.setTouchEnabled(this, !RingSettings.touchEnabled(this))
                    RingEvents.onSettingsChanged?.invoke()
                    refreshStates()
                },
                actionLabel = "Activar / Desactivar",
                grantedText = "Activados",
                missingText = "Decorativo"
            ))
            card.addView(permRow(
                getString(R.string.auto_hide),
                getString(R.string.picker_hint),
                { RingSettings.autoHideEnabled(this) },
                {
                    RingSettings.setAutoHideEnabled(this, !RingSettings.autoHideEnabled(this))
                },
                actionLabel = "Activar / Desactivar",
                grantedText = "Activado",
                missingText = "Desactivado"
            ))
            val countView = TextView(this).apply {
                textSize = 12f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            stateProviders[countView] = {
                getString(R.string.picker_count, RingSettings.hiddenApps(this).size)
            }
            card.addView(countView)
            card.addView(Button(this).apply {
                text = getString(R.string.btn_pick_apps)
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, AppPickerActivity::class.java))
                }
            })
            card.addView(permRow(
                getString(R.string.accessibility_label),
                getString(R.string.accessibility_desc),
                { accessibilityEnabled() },
                { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                actionLabel = "Abrir ajustes",
                grantedText = "Activado",
                missingText = "⚠ Desactivado — el ocultado automático NO funcionará"
            ))
            // F13: arranque automático configurable
            card.addView(permRow(
                getString(R.string.auto_start),
                getString(R.string.auto_start_desc),
                { RingSettings.autoStartEnabled(this) },
                {
                    RingSettings.setAutoStartEnabled(this, !RingSettings.autoStartEnabled(this))
                },
                actionLabel = "Activar / Desactivar",
                grantedText = "Activado",
                missingText = "Desactivado"
            ))

            // F16: modo "No molestar" por horario
            card.addView(permRow(
                "Ocultar por horario (No molestar)",
                "El ring se esconde solo en el rango indicado (p. ej. de noche)",
                { RingSettings.dndEnabled(this) },
                {
                    RingSettings.setDndEnabled(this, !RingSettings.dndEnabled(this))
                    RingEvents.onSettingsChanged?.invoke()
                    refreshStates()
                },
                actionLabel = "Activar / Desactivar",
                grantedText = "Activado",
                missingText = "Desactivado"
            ))
            val dndLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            fun refreshDnd() {
                dndLabel.text = "Desde " + fmtMin(RingSettings.dndStartMin(this)) +
                    " hasta " + fmtMin(RingSettings.dndEndMin(this))
            }
            refreshDnd()
            card.addView(dndLabel)
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(Button(this@MainActivity).apply {
                    text = "Cambiar hora de inicio"
                    textSize = 11f
                    setOnClickListener {
                        val s = RingSettings.dndStartMin(this@MainActivity)
                        android.app.TimePickerDialog(
                            this@MainActivity,
                            { _, h, m -> RingSettings.setDndRange(this@MainActivity, h * 60 + m, RingSettings.dndEndMin(this@MainActivity)); refreshDnd(); RingEvents.onSettingsChanged?.invoke() },
                            s / 60, s % 60, true
                        ).show()
                    }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(Button(this@MainActivity).apply {
                    text = "Cambiar hora final"
                    textSize = 11f
                    setOnClickListener {
                        val e = RingSettings.dndEndMin(this@MainActivity)
                        android.app.TimePickerDialog(
                            this@MainActivity,
                            { _, h, m -> RingSettings.setDndRange(this@MainActivity, RingSettings.dndStartMin(this@MainActivity), h * 60 + m); refreshDnd(); RingEvents.onSettingsChanged?.invoke() },
                            e / 60, e % 60, true
                        ).show()
                    }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            })

            // F16: permiso de cámara para la linterna de acciones rápidas
            card.addView(permRow(
                "Cámara (linterna)",
                "Para el atajo de linterna al mantener el ring",
                { ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED },
                {
                    ActivityCompat.requestPermissions(
                        this, arrayOf(android.Manifest.permission.CAMERA), 2
                    )
                }
            ))
        })

        // SECCIÓN: Posición
        content.addView(section(getString(R.string.section_position)) { card ->
            card.addView(Button(this).apply {
                text = getString(R.string.btn_reubicar)
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, ReubicarActivity::class.java))
                }
            })
        })

        // SECCIÓN: Control del ring
        content.addView(section(getString(R.string.section_ring)) { card ->
            card.addView(Button(this).apply {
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
                    it.postDelayed({ refreshStates() }, 600)
                }
            })
            card.addView(Button(this).apply {
                text = getString(R.string.btn_stop_ring)
                setOnClickListener {
                    RingOverlayService.stop(this@MainActivity)
                    refreshStates()
                }
            })
            card.addView(TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
                setPadding(0, dp(8), 0, 0)
                stateProviders[this] = {
                    if (RingOverlayService.isRunning) "Ring: activo" else "Ring: detenido"
                }
            })
        })

        // SECCIÓN: Información (F16)
        content.addView(section("Información") { card ->
            card.addView(body(
                "Aurora Notification · v" + versionName() + " · " +
                    getString(R.string.version_codename)
            ))
            card.addView(Button(this).apply {
                text = "Acerca de"
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, AboutActivity::class.java))
                }
            })
            // F20: ayuda y reporte de problemas (sin telemetría: solo portapapeles)
            card.addView(Button(this).apply {
                text = "Reportar un problema"
                setOnClickListener { ReportInfo.copyToClipboard(this@MainActivity) }
            })
            card.addView(Button(this).apply {
                text = "Ver guía inicial"
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, OnboardingActivity::class.java))
                }
            })
        })

        root.addView(content)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refreshStates()
        // F13: arranque automático si el ring no está activo
        if (RingSettings.autoStartEnabled(this) &&
            !RingOverlayService.isRunning &&
            Settings.canDrawOverlays(this)
        ) {
            RingOverlayService.start(this)
            refreshStates()
        }
        // F15: asegurar que el ring esté visible al abrir la app
        RingEvents.onEnsureVisible?.invoke()
    }

    // ---------- UI Aurora ----------

    /** Sección con título de acento y tarjeta oscura de esquinas redondeadas. */
    private fun section(title: String, build: (LinearLayout) -> Unit): LinearLayout {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(18), 0, 0)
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

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(RingTheme.TEXT_PRIMARY)
    }

    private fun body(text: String) = TextView(this).apply {
        this.text = text
        textSize = 12f
        setTextColor(RingTheme.TEXT_SECONDARY)
    }

    private fun versionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "0.1.0"
    }.getOrDefault("0.1.0")

    private fun fmtMin(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

    private fun hapticIfEnabled() {
        if (!RingSettings.hapticsEnabled(this)) return
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                val vm = getSystemService(android.os.VibratorManager::class.java)
                vm.defaultVibrator.vibrate(
                    android.os.VibrationEffect.createOneShot(18, 90)
                )
            }
        }
    }

    private fun permRow(
        name: String,
        desc: String,
        isGranted: () -> Boolean,
        onAction: () -> Unit,
        actionLabel: String? = null,
        grantedText: String? = null,
        missingText: String? = null
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(4))
        }
        row.addView(TextView(this).apply {
            text = name
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(RingTheme.TEXT_PRIMARY)
        })
        row.addView(TextView(this).apply {
            text = desc
            textSize = 11f
            setTextColor(RingTheme.TEXT_SECONDARY)
        })
        val state = TextView(this).apply {
            textSize = 12f
            maxLines = 2
        }
        stateProviders[state] = {
            if (isGranted()) grantedText ?: getString(R.string.state_granted)
            else missingText ?: getString(R.string.state_missing)
        }
        val action = Button(this).apply {
            text = actionLabel ?: when (name) {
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
            // F16c: el estado ocupa el ancho restante (peso 1) para que el
            // botón mantenga su tamaño natural y nunca se aplaste en vertical.
            addView(state, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            addView(action, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(16) })
        })
        return row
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

    /** F11: el servicio de detección de apps está habilitado. */
    private fun accessibilityEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val component = ComponentName(this, ForegroundAppService::class.java).flattenToString()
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
