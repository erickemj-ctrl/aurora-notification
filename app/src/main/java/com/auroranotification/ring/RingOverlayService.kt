package com.auroranotification.ring

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap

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
    private var ringParams: WindowManager.LayoutParams? = null
    private var windowAttached = false

    private var batteryReceiver: BroadcastReceiver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var telephonyCallback: TelephonyCallback? = null
    private var mediaCallback: MediaController.Callback? = null
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private val trackedControllers = mutableListOf<MediaController>()

    // Estado acumulado
    private var batteryPct = 100
    private var charging = false
    private var onWifi = true
    private var networkLabel = "•"
    private var signalLevel = 0
    private var musicPlaying = false          // F2
    private var notifIcon: Bitmap? = null     // F2: icono de la app que notificó (4 s)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val clearNotifRunnable = Runnable {
        notifIcon = null
        publish()
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        telephonyManager = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        isRunning = true
        RingSettings.applyTheme(this)   // F7/F8: tema persistido
        // F2: el listener de notificaciones avisa aquí (solo el paquete emisor).
        // Se encola en el hilo principal para tocar el estado del ring con seguridad.
        RingEvents.onAppNotification = { pkg -> mainHandler.post { showNotificationIcon(pkg) } }
        // F2B/F4: cambios de ajustes (tamaño y posición del ring) aplicados en vivo.
        RingEvents.onSettingsChanged = { applyRingSize() }
        // F4: ocultar/mostrar el ring durante la reubicación.
        RingEvents.onRingVisibility = { visible ->
            ringView?.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        }
        // F11: ocultado animado al entrar en apps protegidas/elegidas.
        RingEvents.onForegroundApp = { pkg -> mainHandler.post { applyForeground(pkg) } }
        // F15: previsualizar la animación desde la configuración.
        RingEvents.onPreviewAnimation = {
            mainHandler.post {
                val view = ringView ?: return@post
                ensureWindowAttached()
                view.setRingVisible(false, animated = false)
                view.setRingVisible(true, animated = true)
            }
        }
        // F15: asegurar visibilidad (p. ej. al abrir la app tras un ocultado).
        RingEvents.onEnsureVisible = {
            mainHandler.post {
                ensureWindowAttached()
                ringView?.setRingVisible(true, animated = true)
            }
        }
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
        RingEvents.onAppNotification = null
        RingEvents.onSettingsChanged = null
        RingEvents.onRingVisibility = null
        RingEvents.onForegroundApp = null
        RingEvents.onPreviewAnimation = null
        RingEvents.onEnsureVisible = null
        mainHandler.removeCallbacks(clearNotifRunnable)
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
        // F2B/F4/F15: tamaño, escala del icono y animación configurables
        view.ringSizePx = RingSettings.sizeDp(this) * resources.displayMetrics.density
        view.glyphScaleFactor = RingSettings.glyphScale(this)
        view.animStyleId = RingSettings.animStyle(this)
        view.animDurationMs = RingSettings.animDurationMs(this)
        windowManager.addView(view, params)
        ringView = view
        ringParams = params
        windowAttached = true
        applyRingPosition()
        view.update(buildStatus())
        // F13: entrada animada — el ring se desdobla desde un punto
        view.setRingVisible(false, animated = false)
        view.setRingVisible(true, animated = true)
    }

    /**
     * F15 (fix apps bancarias): al ocultar el ring se RETIRA LA VENTANA del
     * overlay (no solo deja de dibujarse). Muchas apps bancarias detectan la
     * existencia de ventanas de superposición y se bloquean; sin ventana, no
     * hay nada que detectar. Al volver, se re-adjunta y se anima la entrada.
     */
    private fun ensureWindowAttached() {
        val view = ringView ?: return
        if (windowAttached) return
        runCatching { windowManager.addView(view, ringParams ?: return) }
        windowAttached = true
        applyRingPosition()
    }

    private fun detachWindow() {
        val view = ringView ?: return
        if (!windowAttached) return
        runCatching { windowManager.removeView(view) }
        windowAttached = false
    }

    /** F2B/F15: aplica en vivo tamaño, escala y animación configurados. */
    private fun applyRingSize() {
        val view = ringView ?: return
        view.ringSizePx = RingSettings.sizeDp(this) * resources.displayMetrics.density
        view.glyphScaleFactor = RingSettings.glyphScale(this)
        view.animStyleId = RingSettings.animStyle(this)
        view.animDurationMs = RingSettings.animDurationMs(this)
        applyRingPosition()
    }

    /**
     * F4: posiciona el ring. Con posición por defecto, esquina superior derecha
     * (referencia iPhone Duo); con posición guardada, coordenadas relativas (0..1)
     * al centro del ring sobre la pantalla.
     */
    private fun applyRingPosition() {
        val view = ringView ?: return
        val params = ringParams ?: return
        val ringPx = view.ringSizePx.toInt()
        val bounds = windowManager.currentWindowMetrics.bounds
        val maxX = (bounds.width() - ringPx).coerceAtLeast(0)
        val maxY = (bounds.height() - ringPx).coerceAtLeast(0)
        val relX = RingSettings.posX(this)
        val relY = RingSettings.posY(this)
        if (relX == RingSettings.DEFAULT_POS || relY == RingSettings.DEFAULT_POS) {
            params.gravity = Gravity.TOP or Gravity.END
            params.x = dp(10)
            params.y = dp(10)
        } else {
            params.gravity = Gravity.TOP or Gravity.START
            params.x = (relX * maxX).toInt().coerceIn(0, maxX)
            params.y = (relY * maxY).toInt().coerceIn(0, maxY)
        }
        runCatching { windowManager.updateViewLayout(view, params) }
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
                handleBatteryIntent(intent)
            }
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        batteryReceiver = receiver
        // I-006: lectura explícita del intent pegajoso. En algunos dispositivos
        // (MIUI) el registro no entrega el estado inicial y el ring se quedaba
        // con los valores por defecto (100%) hasta el primer evento.
        ContextCompat.registerReceiver(this, null, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            ?.let { handleBatteryIntent(it) }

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

        // F2: reproducción de música → nota musical.
        // MediaSessionManager (API pública) vía el listener de notificaciones ya habilitado.
        val msm = getSystemService(MediaSessionManager::class.java)
        val component = ComponentName(this, AuroraNotificationListener::class.java)
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            trackControllers(controllers)
        }
        try {
            msm.addOnActiveSessionsChangedListener(listener, component, mainHandler)
            sessionsListener = listener
            trackControllers(msm.getActiveSessions(component))
        } catch (_: SecurityException) {
            // Sin acceso a notificaciones: el ring sigue con conectividad/notificaciones.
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
        val msm = runCatching { getSystemService(MediaSessionManager::class.java) }.getOrNull()
        sessionsListener?.let { listener ->
            runCatching { msm?.removeOnActiveSessionsChangedListener(listener) }
        }
        sessionsListener = null
        mediaCallback?.let { cb ->
            trackedControllers.forEach { c -> runCatching { c.unregisterCallback(cb) } }
        }
        trackedControllers.clear()
        mediaCallback = null
    }

    /** F2: sigue los controladores de sesión multimedia y detecta reproducción activa. */
    private fun trackControllers(controllers: List<MediaController>?) {
        val cb = mediaCallback ?: object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) = updateMusicState()
        }.also { mediaCallback = it }
        trackedControllers.forEach { c -> runCatching { c.unregisterCallback(cb) } }
        trackedControllers.clear()
        controllers?.forEach { c ->
            runCatching { c.registerCallback(cb) }
            trackedControllers.add(c)
        }
        updateMusicState()
    }

    private fun updateMusicState() {
        musicPlaying = trackedControllers.any {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        }
        publish()
    }

    /** Estado de batería desde un intent (evento o pegajoso). */
    private fun handleBatteryIntent(intent: Intent) {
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

    /**
     * F11/F15: al cambiar de app, el ring se oculta con animación en las apps
     * elegidas y RETIRA su ventana del overlay (apps bancarias); reaparece con
     * animación al salir.
     */
    private fun applyForeground(pkg: String) {
        val hide = RingSettings.autoHideEnabled(this) &&
            RingSettings.hiddenApps(this).contains(pkg)
        if (hide) {
            ringView?.setRingVisible(false, animated = true) {
                detachWindow()   // sin ventana: nada que detectar por las apps
            }
        } else {
            val view = ringView ?: return
            ensureWindowAttached()
            view.setRingVisible(true, animated = true)
        }
    }

    /**
     * F2/F3: muestra el icono de la app que notificó durante ~4 s.
     * Solo se usa el paquete para obtener su icono; nunca el contenido.
     *
     * I-005: se ignoran las notificaciones de apps con sesión multimedia activa
     * (Spotify, reproductores…), porque sus notificaciones se actualizan al
     * pausar o cambiar de canción y pisaban la nota musical sin motivo.
     */
    private fun showNotificationIcon(pkg: String) {
        if (pkg == packageName) return   // evita bucles con la notificación propia
        if (trackedControllers.any { it.packageName == pkg }) return   // I-005
        val icon = runCatching {
            packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
        }.getOrNull() ?: return
        notifIcon = icon
        mainHandler.removeCallbacks(clearNotifRunnable)
        mainHandler.postDelayed(clearNotifRunnable, 4000)
        publish()
    }

    private fun buildStatus() = RingStatus(
        batteryPct = batteryPct,
        charging = charging,
        onWifi = onWifi,
        networkLabel = networkLabel,
        signalLevel = signalLevel,
        musicPlaying = musicPlaying,
        notificationIcon = notifIcon,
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
