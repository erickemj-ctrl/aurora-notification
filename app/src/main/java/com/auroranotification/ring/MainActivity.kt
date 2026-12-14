package com.auroranotification.ring

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Pantalla mínima de control (F1): permisos + iniciar/detener el ring.
 */
class MainActivity : Activity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(48), dp(24), dp(24))
        }

        statusText = TextView(this).apply {
            text = estado()
            textSize = 14f
        }

        val grantOverlay = Button(this).apply {
            text = getString(R.string.btn_grant_overlay)
            setOnClickListener {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        val startRing = Button(this).apply {
            text = getString(R.string.btn_start_ring)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(
                        this@MainActivity,
                        "Concede primero el permiso de overlay",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                RingOverlayService.start(this@MainActivity)
                statusText.text = estado()
            }
        }

        val stopRing = Button(this).apply {
            text = getString(R.string.btn_stop_ring)
            setOnClickListener {
                RingOverlayService.stop(this@MainActivity)
                statusText.text = estado()
            }
        }

        root.addView(statusText)
        root.addView(grantOverlay)
        root.addView(startRing)
        root.addView(stopRing)
        setContentView(root)

        requestRuntimePermissions()
    }

    override fun onResume() {
        super.onResume()
        statusText.text = estado()
    }

    /** Permisos en tiempo de ejecución: notificaciones (API 33+) y estado de teléfono. */
    private fun requestRuntimePermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.READ_PHONE_STATE)
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1)
        }
    }

    private fun estado(): String {
        val overlay = if (Settings.canDrawOverlays(this)) "concedido" else "NO concedido"
        return "Permiso de overlay: $overlay\n" +
            "Ring: ${if (servicioActivo()) "activo" else "detenido"}\n\n" +
            "F1: arco de batería + 4 puntos de señal + centro Wi-Fi/4G/5G."
    }

    private fun servicioActivo(): Boolean = RingOverlayService.isRunning

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
