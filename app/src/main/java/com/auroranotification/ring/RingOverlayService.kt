package com.auroranotification.ring

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Servicio en primer plano que mantiene el ring visible sobre las apps (F1).
 *
 * Fuentes de estado:
 * - Batería: broadcast pegajoso ACTION_BATTERY_CHANGED.
 * - Conectividad: ConnectivityManager (Wi-Fi vs móvil).
 * - Señal y tipo de red: TelephonyCallback + TelephonyManager (READ_PHONE_STATE).
 *
 * No usa INTERNET ni guarda datos (REQ-007). El contenido de notificaciones
 * no se toca en F1 (será F2, y solo icono/paquete).
 */
class RingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var telephonyManager: TelephonyManager
    private var ringView: RingView? = null

    private var batteryReceiver: BroadcastReceiver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var telephonyCallback: TelephonyCallback? = null

    // Estado acumulado
    private var batteryPct = 100
    private var charging = false
    private var onWifi = true
    private var networkLabel = "•"
    private var signalLevel = 0

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        telephonyManager = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            // Sin permiso de overlay no hay ring: se detiene con aviso.
            startForeground(NOTIF_ID, buildNotification("Falta el permiso de overlay"))
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIF_ID, buildNotification(getString(R.string.notif_text)))
        attachRing()
        registerSources()
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterSources()
        ringView?.let { windowManager.removeView(it) }
        ringView = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------- Ring como overlay ----------

    private fun attachRing() {
        if (ringView != null) return
        val view = RingView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // No intercepta toques: el ring es puramente informativo en F1.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            // Esquina superior derecha (referencia iPhone Duo).
            x = dp(10)
            y = dp(10)
        }
        windowManager.addView(view, params)
        ringView = view
        view.update(buildStatus())
    }

    // ---------- Fuentes de estado ----------

    private fun registerSources() {
        // Batería (pegajoso + receptor de cambios)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) batteryPct = (level * 100) / scale
                val status = intent.getIntExtra(
                    android.os.BatteryManager.EXTRA_STATUS,
                    android.os.BatteryManager.BATTERY_STATUS_UNKNOWN
                )
                charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == android.os.BatteryManager.BATTERY_STATUS_FULL
                publish()
            }
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        batteryReceiver = receiver

        // Conectividad: Wi-Fi vs móvil
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                onWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                publish()
            }

            override fun onLost(network: Network) {
                onWifi = false
                publish()
            }
        }
        cm.registerDefaultNetworkCallback(callback)
        networkCallback = callback

        // Señal móvil + tipo de red (4G/5G)
        val cb = object : TelephonyCallback(),
            TelephonyCallback.SignalStrengthsListener,
            TelephonyCallback.DataConnectionStateListener {
            override fun onSignalStrengthsChanged(signalStrength: android.telephony.SignalStrength) {
                signalLevel = signalStrength.cellSignalStrengths
                    .maxOfOrNull { it.level } ?: 0
                updateNetworkLabel()
                publish()
            }

            override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
                updateNetworkLabel()
                publish()
            }
        }
        try {
            telephonyManager.registerTelephonyCallback(mainExecutor, cb)
            telephonyCallback = cb
        } catch (_: SecurityException) {
            // Sin READ_PHONE_STATE: el ring sigue con batería y conectividad.
        }
        updateNetworkLabel()
        publish()
    }

    private fun unregisterSources() {
        batteryReceiver?.let { runCatching { unregisterReceiver(it) } }
        batteryReceiver = null
        networkCallback?.let {
            runCatching {
                (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager)
                    .unregisterNetworkCallback(it)
            }
        }
        networkCallback = null
        telephonyCallback?.let {
            runCatching { telephonyManager.unregisterTelephonyCallback(it) }
        }
        telephonyCallback = null
    }

    private fun updateNetworkLabel() {
        networkLabel = try {
            when (telephonyManager.dataNetworkType) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE -> "4G" // incluye LTE Advanced
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_UMTS,
                TelephonyManager.NETWORK_TYPE_EVDO_0,
                TelephonyManager.NETWORK_TYPE_EVDO_A,
                TelephonyManager.NETWORK_TYPE_EVDO_B -> "3G"
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_GPRS,
                TelephonyManager.NETWORK_TYPE_GSM -> "2G"
                else -> "•"
            }
        } catch (_: SecurityException) {
            "•"
        }
    }

    private fun buildStatus() = RingStatus(
        batteryPct = batteryPct,
        charging = charging,
        onWifi = onWifi,
        networkLabel = networkLabel,
        signalLevel = signalLevel,
    )

    private fun publish() {
        val status = buildStatus()
        ringView?.let { it.post { it.update(status) } }
    }

    // ---------- Notificación del servicio en primer plano ----------

    private fun buildNotification(text: String) = run {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_MIN
        )
        manager.createNotificationChannel(channel)
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ring)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val CHANNEL_ID = "aurora_ring_service"
        private const val NOTIF_ID = 1

        /** Indicación simple para la UI de MainActivity. */
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RingOverlayService::class.java)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RingOverlayService::class.java))
        }
    }
}
