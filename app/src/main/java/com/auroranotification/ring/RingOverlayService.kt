package com.auroranotification.ring

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.RemoteInput
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.hardware.display.DisplayManager
import android.view.Gravity
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Servicio en primer plano que mantiene el ring visible sobre las apps (F1).
 *
 * Fuentes de estado:
 * - Batería: broadcast pegajoso ACTION_BATTERY_CHANGED.
 * - Conectividad: ConnectivityManager (Wi-Fi vs móvil).
 * - Señal y tipo de red: TelephonyCallback + TelephonyManager (READ_PHONE_STATE).
 *
 * No usa INTERNET ni guarda datos en disco (REQ-007). Por defecto el
 * contenido de notificaciones no se toca (solo paquete/icono, F2); en F63
 * existe la «Vista previa de mensajes», OPCIONAL y apagada por defecto, que
 * lee el texto únicamente en memoria ([MessageStore]) mientras el usuario
 * la tenga activada.
 */
class RingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var telephonyManager: TelephonyManager
    private var ringView: RingView? = null
    private var ringParams: WindowManager.LayoutParams? = null
    private var windowAttached = false

    // F23: ocultar en horizontal (rotación de pantalla vía DisplayListener)
    private var displayListener: DisplayManager.DisplayListener? = null
    private var isLandscape = false
    // F104: últimos bounds conocidos (detectar plegar/desplegar)
    private var lastDisplayW = 0
    private var lastDisplayH = 0

    // F30: modo vistazo (destellos) + cuenta atrás
    private var lastGlanceAt = 0L
    private var glanceRotation = 0
    private var countdownEndAt = 0L

    // F51: segundo ring de multimedia — se oculta a los 60 s sin reproducción
    private var mediaRingShown = false
    private val mediaHideRunnable = Runnable {
        mediaRingShown = false
        ringView?.hideMediaRing()
    }

    // F56: el arco del ring de media se consume con la canción (ticker 800 ms)
    private val mediaProgressTick = object : Runnable {
        override fun run() {
            if (!musicPlaying || !mediaRingShown) return
            val ctrl = mediaController() ?: return
            val st = ctrl.playbackState ?: return
            val dur = runCatching {
                ctrl.metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            }.getOrDefault(0L)
            val pr = if (dur > 0) {
                (st.position.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            } else -1f
            ringView?.setMediaProgress(pr)
            // F100: ultra ahorro → el progreso se refresca ×3 más lento
            mainHandler.postDelayed(
                this,
                if (RingSettings.ultraSaverActive(this@RingOverlayService)) 2_400L else 800L
            )
        }
    }

    private val countdownRunnable = object : Runnable {
        override fun run() {
            if (SystemClock.uptimeMillis() < countdownEndAt) {
                publish()
                mainHandler.postDelayed(this, 250)
            } else {
                countdownEndAt = 0L
                publish()
                haptic()
                triggerGlance("done", getString(R.string.glance_done))
            }
        }
    }

    private var batteryReceiver: BroadcastReceiver? = null
    // F102: batería de accesorios Bluetooth
    private var btReceiver: BroadcastReceiver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var telephonyCallback: TelephonyCallback? = null
    private var mediaCallback: MediaController.Callback? = null
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private val trackedControllers = mutableListOf<MediaController>()

    // Estado acumulado
    private var batteryPct = 100
    // F101: sesión de carga actual (ETA = velocidad real de esta sesión)
    private var chargeStartAt = 0L
    private var chargeStartPct = -1
    private var chargeRatePerMin = 0f   // %/min con suavizado (EMA)
    private var chargeWatts = -1f       // vatios cuando el hardware los da (-1 = no)
    // F105: descargas en curso (DownloadManager primario, % de notif de respaldo)
    private var dlIcon: Bitmap? = null
    private var dlIconPkg: String? = null
    private var dlText: String? = null
    private var dlPct = -1
    private var dlActiveUntil = 0L      // uptime hasta el que el % de notif sigue fresco
    private var dlTicking = false
    private var dlLastBytes = -1L
    private var dlLastAt = 0L
    private var dlRateBps = 0f          // velocidad de bajada (EMA, bytes/s)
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
        // F89: el cesto de la burbuja 💬 se re-sincroniza en vivo (500 ms)
        mainHandler.post(msgTouchTick)
        RingSettings.applyTheme(this)   // F7/F8: tema persistido
        maybeApplyOccasion()            // F103: si hoy hay ocasión, decora ya
        // F2: el listener de notificaciones avisa aquí (solo el paquete emisor).
        // Se encola en el hilo principal para tocar el estado del ring con seguridad.
        RingEvents.onAppNotification = { pkg -> mainHandler.post { showNotificationIcon(pkg) } }
        // F2B/F4: cambios de ajustes (tamaño y posición del ring) aplicados en vivo.
        // F17: reevalúa también la visibilidad (tile/widget de mostrar/ocultar).
        RingEvents.onSettingsChanged = {
            applyRingSize()
            mainHandler.post {
                applyForeground(currentForegroundPkg)
                startStepSensor()   // F109: reintenta si se concedió el permiso
                // F63: si desactivan la vista previa, se pliega todo al instante
                if (!RingSettings.msgPreviewEnabled(this@RingOverlayService)) {
                    ringView?.hideMessageDot(animated = false)
                    hideMessageBox()
                }
                // F97: re-evalúa el tramo al instante (toggle o tramo editado)
                lastAutoTramo = -1
                if (!maybeApplyOccasion()) maybeApplyAutoTheme()   // F103 manda un día de ocasión
                // F121: el switch de «aviso de accesos» entra al instante
                stopPrivacyWatch()
                startPrivacyWatch()
            }
        }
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
        // F17: respeta el ocultado manual del usuario (tile/widget).
        // F78: usa la condición ÚNICA shouldHide — antes se saltaba
        // hiddenApps/DND (ocultado estricto de Aurora Ambient).
        RingEvents.onEnsureVisible = {
            mainHandler.post {
                if (shouldHide(currentForegroundPkg)) return@post
                ensureWindowAttached()
                ringView?.setRingVisible(true, animated = true)
            }
        }
        // F18: acciones rápidas invocadas desde el widget del escritorio.
        RingEvents.onQuickMedia = { mainHandler.post { haptic(); toggleMedia() } }
        RingEvents.onQuickTorch = { mainHandler.post { haptic(); toggleTorch() } }
        // F124: widget maestro — las 6 acciones del panel de burbujas.
        RingEvents.onQuickAction = { cmd -> mainHandler.post { haptic(); dispatchQuick(cmd) } }
        RingEvents.onQuickCountdown = {
            mainHandler.post { startCountdown(RingSettings.countdownMinutes(this)) }
        }
        // F107f: la popup de tiempo (burbuja ⏱) elige los minutos
        RingEvents.onStartCountdown = { mins ->
            mainHandler.post { startCountdown(mins) }
        }
        // F107g: la popup suma al contador en marcha (no reinicia)
        RingEvents.onAddCountdown = { mins ->
            mainHandler.post { addCountdownMinutes(mins) }
        }
        // F63: mensaje nuevo de una app permitida (vista previa activada)
        RingEvents.onMessagePosted = { pkg -> mainHandler.post { onMessagePosted(pkg) } }
        // F31: luminosidad del fondo (accesibilidad) → el ring adapta sus colores
        RingEvents.onBackgroundLuminance = { lum ->
            ringView?.post { ringView?.setLightBackground(lum) }
        }
        // F105: notificación con progreso de descarga → icono + lo que falta
        RingEvents.onDownloadProgress = { pkg, pct ->
            mainHandler.post { onDownloadProgress(pkg, pct) }
        }
        // F119: nombre del llamador (notificación de llamada del marcador)
        RingEvents.onCallName = { nm ->
            mainHandler.post {
                callName = nm
                android.util.Log.d(
                    "AuroraDbg", "F119 nombre del llamador=${nm ?: "-"} " +
                        "estado=$callStateNow vista=${ringView != null}"
                )
                // si la llamada ya está visible, actualiza el nombre al vuelo
                if (callStateNow != TelephonyManager.CALL_STATE_IDLE) {
                    ringView?.showCall(
                        callStateNow == TelephonyManager.CALL_STATE_RINGING, nm,
                        callAnswerIntent != null, callDeclineIntent != null
                    )
                }
            }
        }
        // F133: acciones de la notificación → Contestar / Rechazar desde la píldora
        RingEvents.onCallActions = { ans, dec ->
            mainHandler.post {
                callAnswerIntent = ans
                callDeclineIntent = dec
                if (callStateNow != TelephonyManager.CALL_STATE_IDLE) {
                    ringView?.showCall(
                        callStateNow == TelephonyManager.CALL_STATE_RINGING, callName,
                        ans != null, dec != null
                    )
                }
            }
        }
        // F101b (SOLO depuración): forzar el ETA bajo el ring (--es eta "≈9 min")
        RingEvents.onDebugEta = { eta ->
            mainHandler.post { ringView?.showChargeEta(eta, 10_000L) }
        }
        // F108 (SOLO depuración): abrir la tarjeta de mensajes (--es opencard)
        RingEvents.onDebugOpenCard = { mainHandler.post { showMessageBox() } }
        // F108 (SOLO depuración): responder al hilo más reciente (--es replymsg)
        RingEvents.onDebugReply = { txt ->
            mainHandler.post {
                val m = MessageStore.latest
                if (m == null) {
                    android.util.Log.d("AuroraDbg", "F108 reply SKIP (sin hilos)")
                } else {
                    android.util.Log.d(
                        "AuroraDbg", "F108 reply intento '${txt}' -> ${sendReply(m, txt)}"
                    )
                }
            }
        }
        // F102/F109/F110 (SOLO depuración): destello BT y vistazos a pedido
        RingEvents.onDebugBt = { name, lvl ->
            mainHandler.post { flashBt(name, lvl) }
        }
        RingEvents.onDebugGlance = { kind ->
            mainHandler.post {
                when (kind) {
                    "steps" -> showStepsGlance()
                    "storage" -> showStorageGlance()
                    else -> android.util.Log.d("AuroraDbg", "glancepreview ?$kind")
                }
            }
        }
        // F113 (SOLO depuración): ocultar/mostrar el ring a pedido
        // (`--es hide1 true|false`) — para probar el plegado de salida
        // sin cambiar de app (la transición congela los fotogramas).
        RingEvents.onDebugHide = { ocultar ->
            mainHandler.post {
                android.util.Log.d("AuroraDbg", "F113 debugHide=$ocultar")
                if (ocultar) startAnimatedHide() else showRingAnimated()
            }
        }
        // F117 (SOLO depuración): un paso del anti burn-in
        RingEvents.onDebugBurn = {
            mainHandler.post {
                burnIdx = (burnIdx + 1) % burnOffsets.size
                applyRingPosition()
                android.util.Log.d(
                    "AuroraDbg",
                    "F117 burn idx=$burnIdx off=(${burnOffsets[burnIdx][0]},${burnOffsets[burnIdx][1]})"
                )
            }
        }
        // F119 (SOLO depuración): simular una llamada — `--es call1 … --es name …`
        RingEvents.onDebugCall = { state, nm ->
            mainHandler.post {
                if (nm != null) callName = nm
                applyCallState(state)
            }
        }
        // F121 (SOLO depuración): sondeo isOpActive — `--es opcheck1`
        RingEvents.onDebugOpCheck = { mainHandler.post { debugOpScan() } }
        // F122 (SOLO depuración): forzar temperatura — `--es temp1 45`
        RingEvents.onDebugTemp = { t -> mainHandler.post { onBatteryTemp(t) } }
        // F134 (SOLO depuración): forzar el aviso de accesos — `--es privacy1 mic|cam`
        RingEvents.onDebugPrivacy = { e ->
            mainHandler.post { ringView?.setPrivacyBadge(e) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            // Sin permiso de overlay no hay ring: se detiene con aviso.
            startForeground(NOTIF_ID, buildNotification(getString(R.string.overlay_missing_notif)))
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIF_ID, buildNotification(getString(R.string.notif_text)))
        // F113: arrancar «sabiendo» dónde está el usuario (último pkg visto por
        // el servicio de accesibilidad) — si está en la lista de ocultar, el
        // ring NO se monta (antes aparecía un instante sobre la app protegida).
        ForegroundAppService.lastPkg?.let { currentForegroundPkg = it }
        attachRing()
        registerSources()
        updateLandscapeListener()
        maybeFetchWeather()
        // F17: el tile/widget puede arrancar el servicio para aplicar el
        // estado de visibilidad actual (mostrar/ocultar manual).
        mainHandler.post { applyForeground(currentForegroundPkg) }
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
        RingEvents.onQuickMedia = null
        RingEvents.onQuickTorch = null
        RingEvents.onQuickAction = null            // F124
        RingEvents.onQuickCountdown = null
        RingEvents.onStartCountdown = null           // F107f
        RingEvents.onAddCountdown = null             // F107g
        RingEvents.onMessagePosted = null
        RingEvents.onBackgroundLuminance = null
        RingEvents.onDownloadProgress = null   // F105
        RingEvents.onDebugEta = null           // F101b
        RingEvents.onDebugOpenCard = null      // F108
        RingEvents.onDebugReply = null         // F108
        RingEvents.onDebugBt = null            // F102/F109/F110
        RingEvents.onDebugGlance = null        // F109/F110
        RingEvents.onDebugHide = null          // F113
        RingEvents.onDebugBurn = null          // F117
        RingEvents.onCallName = null           // F119
        RingEvents.onCallActions = null        // F133
        RingEvents.onDebugCall = null          // F119
        RingEvents.onDebugOpCheck = null       // F121
        RingEvents.onDebugTemp = null          // F122
        RingEvents.onDebugPrivacy = null       // F134
        mainHandler.removeCallbacks(downloadTick)   // F105
        dlTicking = false
        mainHandler.removeCallbacks(countdownRunnable)
        mainHandler.removeCallbacks(clearNotifRunnable)
        mainHandler.removeCallbacks(mediaHideRunnable)   // F51
        mainHandler.removeCallbacks(compassSensorStop)   // F55
        mainHandler.removeCallbacks(mediaProgressTick)   // F56
        stopCompassSensor()
        mainHandler.removeCallbacks(scheduleTick)
        mainHandler.removeCallbacks(msgTouchTick)   // F89
        removeMsgTouchCatcher()                    // F89
        displayListener?.let {
            getSystemService(DisplayManager::class.java).unregisterDisplayListener(it)
        }
        displayListener = null
        hideQuickActions()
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
            // F16c: los gestos son opcionales; si están desactivados el ring
            // es decorativo y los toques pasan a la app de debajo.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                (if (RingSettings.touchEnabled(this)) {
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                } else {
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                }),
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
        // F113: si el usuario está en una app de la lista, la vista se crea
        // pero NO se monta la ventana (sin ventana no hay nada que detectar
        // en apps bancarias ni ring visible); al salir de la app se adjunta
        // con ensureWindowAttached() desde showRingAnimated().
        val arrancaOculto = shouldHide(currentForegroundPkg)
        if (arrancaOculto) {
            android.util.Log.d("AuroraDbg", "F113 attachRing OMITIDO (app en la lista)")
        } else {
            windowManager.addView(view, params)
        }
        ringView = view
        ringParams = params
        windowAttached = !arrancaOculto
        if (windowAttached) applyRingPosition()
        view.update(buildStatus())
        // F16: gestos y opciones
        view.showBatteryPct = RingSettings.showBatteryPct(this)
        view.dotsMode = RingSettings.dotsMode(this)   // F64/F65
        view.pctTextSize = RingSettings.pctTextSize(this)   // F67
        view.pctTop = RingSettings.pctTop(this)   // F81
        view.pctTextPos = RingSettings.pctTextPos(this)     // F67
        view.pctTextX = RingSettings.pctTextX(this)         // F85
        view.msgAutoCloseS = RingSettings.msgAutoCloseS(this)      // F74
        view.msgBadgePersistent = RingSettings.msgBadgePersistent(this) // F74
        view.arcGradient = RingSettings.arcGradientEnabled(this)   // F99
        // F78/F79: Aurora Ambient (menú con opciones) — color + encogido
        view.ambientEnabled = RingSettings.ambientEnabled(this) && RingSettings.ambientColor(this)
        view.setAmbientShrink(
            RingSettings.ambientEnabled(this) && RingSettings.ambientShrink(this) &&
                isLandscape && !RingSettings.hideInLandscape(this),
            animated = false
        )
        view.onTap = {
            haptic()
            view.hideQuickActionsDots(animated = true)   // F61
            startActivity(Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
        view.onLongPress = { toggleQuickActions() }   // F61: burbujas ⏱/🧭
        // F118: doble toque = linterna · deslizar = volumen (↑↓) / pista (←→)
        view.onDoubleTap = {
            haptic()
            android.util.Log.d("AuroraDbg", "F118 doble toque → linterna")
            toggleTorch()
        }
        view.onSwipe = { dir -> haptic(); swipeAction(dir) }
        // F119: toque en la píldora de llamada → app de teléfono (para contestar)
        view.onCallTap = {
            haptic()
            runCatching {
                // ACTION_DIAL abre el marcador; con una llamada entrante el
                // propio marcador muestra la pantalla de contestar.
                startActivity(
                    Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
        // F133: botones Contestar / Rechazar de la píldora (llamada entrante)
        view.onCallAnswer = { haptic(); sendCallAction(answer = true) }
        view.onCallDecline = { haptic(); sendCallAction(answer = false) }
        // F107: chips +1/+5/+10 min — suman a la cuenta atrás en marcha
        view.onAddTime = { mins -> haptic(); addCountdownMinutes(mins) }
        // F63: tocar la burbuja 💬 abre la tarjeta con el mensaje
        view.onMessageTap = { mainHandler.post { showMessageBox() } }
        // F51: toque en el ring de multimedia = play/pausa (el icono ▶/⏸
        // se actualiza solo cuando la sesión cambia de estado)
        view.onMediaTap = { haptic(); toggleMedia() }
        // F52: mantener pulsado → bajan los dos puntos; soltar encima = saltar pista
        view.onSkip = { next ->
            haptic()
            runCatching {
                val c = mediaController()
                if (next) c?.transportControls?.skipToNext()
                else c?.transportControls?.skipToPrevious()
            }
        }
        // F89: si la pila cambia de tamaño (música/brújula/mensaje) se reubica
        // el cesto tocable de la burbuja 💬
        view.onBoundsChanged = { mainHandler.post { updateMsgTouchCatcher() } }
        // F13: entrada animada — el ring se desdobla desde un punto
        view.setRingVisible(false, animated = false)
        view.setRingVisible(true, animated = true)
        // F16: vigilancia del horario "No molestar"
        mainHandler.removeCallbacks(scheduleTick)
        mainHandler.post(scheduleTick)
        updateMsgTouchCatcher()   // F89
    }

    /** F23: activa/apaga la escucha de rotación (modo horizontal visible). */
    private fun refreshLandscapeState() {
        // Ojo: `display` del contexto de un Service puede ser null; se consulta
        // la pantalla por defecto vía DisplayManager (id 0).
        val dm = getSystemService(DisplayManager::class.java)
        val rot = dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.rotation
            ?: Surface.ROTATION_0
        val land = rot == Surface.ROTATION_90 || rot == Surface.ROTATION_270
        // F104: plegar/desplegar cambia el tamaño de pantalla SIN rotación —
        // se detecta por los bounds y se re-aplica tamaño + posición.
        val b = runCatching { windowManager.currentWindowMetrics.bounds }
            .getOrDefault(null)
        val sizeChanged = b != null && b.width() > 0 &&
            (b.width() != lastDisplayW || b.height() != lastDisplayH)
        if (b != null && b.width() > 0) {
            lastDisplayW = b.width()
            lastDisplayH = b.height()
        }
        if (land != isLandscape || sizeChanged) {
            isLandscape = land
            mainHandler.post {
                if (sizeChanged) {
                    android.util.Log.d(
                        "AuroraDbg", "F104 display changed: " +
                            "${lastDisplayW}x${lastDisplayH} -> reapply size+pos"
                    )
                    applyRingSize()   // reescala (sw≥600dp) y reposiciona
                }
                applyForeground(currentForegroundPkg)
                // F78/F79: Aurora Ambient — en horizontal el ring se encoge y los
                // puntos se recogen (si no está configurado para ocultarse
                // del todo); además se recalcula la posición porque los
                // bounds cambian al rotar (antes quedaban desactualizados).
                if (RingSettings.ambientEnabled(this@RingOverlayService) &&
                    RingSettings.ambientShrink(this@RingOverlayService)
                ) {
                    val shrink = land && !RingSettings.hideInLandscape(this@RingOverlayService)
                    if (shrink) {
                        ringView?.hideMediaRing(animated = true)
                        ringView?.hideCompass(animated = true)
                        ringView?.hideQuickActionsDots(animated = true)
                        ringView?.hideMessageDot(animated = true)
                    }
                    ringView?.setAmbientShrink(shrink)
                }
                if (windowAttached) {
                    applyRingPosition()
                    // F78: los metrics pueden estar en0 a mitad de la
                    // rotación → se reaplica cuando esta ya terminó
                    mainHandler.postDelayed({
                        if (windowAttached) applyRingPosition()
                    }, 500)
                }
            }
        }
    }

    private fun updateLandscapeListener() {
        // F104: el listener SIEMPRE está activo (además de Aurora Ambient,
        // detecta plegar/desplegar para reescalar/reubicar el ring)
        val dm = getSystemService(DisplayManager::class.java)
        if (displayListener == null) {
            val listener = object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) {}
                override fun onDisplayRemoved(displayId: Int) {}
                override fun onDisplayChanged(displayId: Int) { refreshLandscapeState() }
            }
            dm.registerDisplayListener(listener, mainHandler)
            displayListener = listener
            refreshLandscapeState()
        }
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
        if (!windowAttached) { android.util.Log.d("AuroraDbg", "detachWindow SKIP (no adjunta)"); return }
        val r = runCatching { windowManager.removeView(view) }
        android.util.Log.d("AuroraDbg", "detachWindow ok=${r.isSuccess} err=${r.exceptionOrNull()?.message}")
        windowAttached = false
        removeMsgTouchCatcher()   // F89: sin ring no hay burbuja que coger
    }

    /** F15: aplica en vivo tamaño, escala y animación configurados. */
    private fun applyRingSize() {
        updateLandscapeListener()
        maybeFetchWeather()
        val view = ringView ?: return
        // F104: tablet / plegable abierto (sw ≥600dp) → el ring crece ×1,3
        // para no quedarse diminuto en pantallas grandes (el usuario manda
        // con su dp; esto es solo una escala relativa).
        val swDp = resources.configuration.smallestScreenWidthDp
        val bigFactor = if (swDp >= 600) 1.3f else 1f
        view.ringSizePx = RingSettings.sizeDp(this) * resources.displayMetrics.density * bigFactor
        if (bigFactor > 1f) {
            android.util.Log.d(
                "AuroraDbg", "F104 big screen sw=${swDp}dp -> ring x$bigFactor " +
                    "(${RingSettings.sizeDp(this)}dp -> ${view.ringSizePx.toInt()}px)"
            )
        }
        view.glyphScaleFactor = RingSettings.glyphScale(this)
        view.animStyleId = RingSettings.animStyle(this)
        view.animDurationMs = RingSettings.animDurationMs(this)
        view.showBatteryPct = RingSettings.showBatteryPct(this)
        view.dotsMode = RingSettings.dotsMode(this)   // F64/F65
        view.pctTextSize = RingSettings.pctTextSize(this)   // F67
        view.pctTop = RingSettings.pctTop(this)   // F81
        view.pctTextPos = RingSettings.pctTextPos(this)     // F67
        view.pctTextX = RingSettings.pctTextX(this)         // F85
        view.msgAutoCloseS = RingSettings.msgAutoCloseS(this)      // F74
        view.msgBadgePersistent = RingSettings.msgBadgePersistent(this) // F74
        view.arcGradient = RingSettings.arcGradientEnabled(this)   // F99
        // F78/F79: Aurora Ambient (menú con opciones) — color + encogido
        view.ambientEnabled = RingSettings.ambientEnabled(this) && RingSettings.ambientColor(this)
        view.setAmbientShrink(
            RingSettings.ambientEnabled(this) && RingSettings.ambientShrink(this) &&
                isLandscape && !RingSettings.hideInLandscape(this),
            animated = false
        )
        applyTouchMode()
        applyRingPosition()
    }

    /**
     * F4/F16: posiciona el ring (esquina por defecto o posición relativa),
     * sin solaparse con la barra de estado ni el hueco de la cámara.
     * F104: la zona segura cubre TODOS los bordes (izq/der/abajo también —
     * en plegables/tablets el hueco y la barra de navegación pueden estar
     * a un lado u abajo).
     */
    // ---------- F117: anti burn-in (micro-desplazamiento) ----------
    // AMOLED: el ring quieto en la misma esquina quema los píxeles — cada
    //15 min se mueve unos px por un patrón de8 posiciones (invisible a simple
    // vista; la posición guardada del usuario NO se toca, solo se offseta).
    private var burnIdx = 0
    private val burnOffsets = arrayOf(
        intArrayOf(0, 0), intArrayOf(5, 0), intArrayOf(5, 5), intArrayOf(0, 5),
        intArrayOf(-5, 0), intArrayOf(-5, -5), intArrayOf(0, -5), intArrayOf(5, -5),
    )
    private val burnTick = object : Runnable {
        override fun run() {
            if (windowAttached) {
                burnIdx = (burnIdx + 1) % burnOffsets.size
                applyRingPosition()
            }
            mainHandler.postDelayed(this, 15 * 60_000L)
        }
    }

    // R3: los flags de la barra de estado (Shizuku) son TRANSITORIOS — se
    // pierden al reiniciar el dispositivo o al reiniciar SystemUI. Se
    // re-aplican al arrancar el servicio y cada10 min mientras estén activos
    // (si Shizuku no está viva, StatusBarHide lo registra y no hace nada).
    private val sbTick = object : Runnable {
        override fun run() {
            if (RingSettings.sbHideClock(this@RingOverlayService) ||
                RingSettings.sbHideIcons(this@RingOverlayService)
            ) {
                StatusBarHide.reaplicarAsync(this@RingOverlayService)
            }
            mainHandler.postDelayed(this, 10 * 60_000L)
        }
    }

    private fun applyRingPosition() {
        val view = ringView ?: return
        val params = ringParams ?: return
        val ringPx = view.ringSizePx.toInt()
        val bounds = windowManager.currentWindowMetrics.bounds
        // F78: durante la animación de rotación los metrics pueden llegar en0
        // — no se reubica con basura (se re-aplica al terminar la rotación)
        if (bounds.width() <= 0 || bounds.height() <= 0) return
        // F16/F104: zona segura (barra de estado / cámara / navegación)
        val insets = runCatching {
            windowManager.currentWindowMetrics.windowInsets
                .getInsets(
                    android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout()
                )
        }.getOrDefault(android.graphics.Insets.NONE)
        val topInset = insets.top
        val rightInset = insets.right
        val bottomInset = insets.bottom
        val leftInset = insets.left
        val maxX = (bounds.width() - ringPx - rightInset).coerceAtLeast(leftInset)
        // F51: con el ring de media activo la ventana es más alta; el clamp
        // considera la altura total para que el ring de media no se salga.
        // F70: idem con el hueco del % (modo Porcentaje).
        val maxY = (bounds.height() - ringPx - bottomInset -
            (ringView?.mediaExtraPx() ?: 0f) -
            (ringView?.pctExtraPx() ?: 0f)).toInt().coerceAtLeast(0)
        val relX = RingSettings.posX(this)
        val relY = RingSettings.posY(this)
        if (relX == RingSettings.DEFAULT_POS || relY == RingSettings.DEFAULT_POS) {
            params.gravity = Gravity.TOP or Gravity.END
            params.x = maxOf(dp(10), rightInset + dp(4))
            params.y = maxOf(dp(10), topInset + dp(4))
        } else {
            params.gravity = Gravity.TOP or Gravity.START
            // F86: la fracción = CENTRO del ring (igual que el punto del
            // mockup). Antes se mapeaba la esquina superior de la ventana y
            // el ring quedaba hasta ~0,45·tamaño (≈70px) MÁS ABAJO de donde
            // el usuario había puesto el punto.
            params.x = (relX * bounds.width() - ringPx / 2f).toInt()
                .coerceIn(leftInset, maxX)
            // F86: sin tope superior — el usuario quiere poder llevarlo hasta
            // el borde de la barra de estado (la posición por defecto SIN
            // guardar sigue usando la zona segura más abajo). F104: sí se
            // respeta la zona segura lateral/inferior (plegables/tablets).
            params.y = (relY * bounds.height() - ringPx / 2f).toInt()
                .coerceIn(0, maxY)
            // R2 (Lote D): en horizontal la barra de estado sigue en la parte
            // superior y su VENTANA (por encima de la nuestra) se come los
            // toques de esa banda — el ring nunca se coloca por debajo de su
            // borde. En vertical se respeta el tope superior de F86 (el
            // usuario puede subirlo hasta el borde, como pidió).
            if (isLandscape) params.y = params.y.coerceAtLeast(topInset)
        }
        // F117: anti burn-in — micro-desplazamiento cíclico (~5 px); el base
        // se recalcula arriba en cada llamada, así que el offset no se acumula.
        params.x += burnOffsets[burnIdx][0]
        params.y += burnOffsets[burnIdx][1]
        runCatching { windowManager.updateViewLayout(view, params) }
        updateMsgTouchCatcher()   // F89: el slot se mueve con el ring
    }

    /** F16c: activa/desactiva la recepción de toques del ring. */
    private fun applyTouchMode() {
        val view = ringView ?: return
        val params = ringParams ?: return
        if (RingSettings.touchEnabled(this)) {
            params.flags = (params.flags and
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()) or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            hideQuickActions()
            // F89: la burbuja de mensajes NO se pliega al desactivar los gestos:
            // sigue visible y clickeable a través de su propia ventana-cesto.
            params.flags = (params.flags or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) and
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL.inv()
        }
        runCatching { windowManager.updateViewLayout(view, params) }
        updateMsgTouchCatcher()   // F89
    }

    // ---------- F89: ventana-cesto para la burbuja 💬 con gestos desactivados ----------
    // El ring principal queda FLAG_NOT_TOUCHABLE (decorativo: los toques pasan
    // a la app de debajo, F16c intacto), pero la burbuja de mensajes conserva
    // un mini-overlay TOCABLE sobre su slot → seguir abriendo la tarjeta.
    private var msgTouchView: View? = null
    private var msgTouchParams: WindowManager.LayoutParams? = null
    private val msgTouchTick = object : Runnable {
        override fun run() {
            updateMsgTouchCatcher()
            mainHandler.postDelayed(this, 500)
        }
    }

    private fun updateMsgTouchCatcher() {
        val view = ringView ?: return removeMsgTouchCatcher()
        val want = windowAttached && !RingSettings.touchEnabled(this) &&
            view.isAttachedToWindow && view.isShown && view.messageTouchable()
        if (!want) { removeMsgTouchCatcher(); return }
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val slot = view.messageSlotCenter()
        val size = (view.messageHitRadius() * 2f).toInt().coerceAtLeast(dp(48))
        val nx = (loc[0] + slot[0] - size / 2f).toInt()
        val ny = (loc[1] + slot[1] - size / 2f).toInt()
        if (msgTouchView == null || msgTouchParams == null) {
            val np = WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                title = "AuroraMsgTouch"   // identificable en dumpsys
            }
            val nv = View(this)
            nv.setOnClickListener { haptic(); showMessageBox() }
            val add = runCatching { windowManager.addView(nv, np) }
            if (add.isFailure) return
            msgTouchView = nv
            msgTouchParams = np
            return
        }
        val v = msgTouchView ?: return
        val p = msgTouchParams ?: return
        if (p.width != size || p.height != size || p.x != nx || p.y != ny) {
            p.width = size
            p.height = size
            p.x = nx
            p.y = ny
            runCatching { windowManager.updateViewLayout(v, p) }
        }
    }

    private fun removeMsgTouchCatcher() {
        val v = msgTouchView ?: return
        runCatching { windowManager.removeView(v) }
        msgTouchView = null
        msgTouchParams = null
    }

    /** F16: vibración corta de confirmación. */
    private fun haptic() {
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

        // F102: batería de accesorios Bluetooth (auriculares/cargador).
        // Estas acciones son protected-broadcast del sistema Bluetooth: solo el
        // OS puede enviarlas, por eso el receiver va EXPORTED (y además solo se
        // lee tras pedir BLUETOOTH_CONNECT al usuario).
        val btFilter = IntentFilter().apply {
            addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
            addAction("android.bluetooth.device.action.ACL_CONNECTED")
        }
        val btRecv = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                handleBluetoothIntent(intent)
            }
        }
        ContextCompat.registerReceiver(this, btRecv, btFilter, ContextCompat.RECEIVER_EXPORTED)
        btReceiver = btRecv
        android.util.Log.d("AuroraDbg", "F102 bt receiver registered")

        // F109: sensor de pasos (se registra siempre para no perder la base
        // del día; el vistazo solo se MUESTRA si el switch está activo).
        startStepSensor()
        // F117: anti burn-in — primer salto a los15 min
        mainHandler.postDelayed(burnTick, 15 * 60_000L)
        // R3: barra de estado — re-aplica ya (al arrancar) y repite cada10 min
        if (RingSettings.sbHideClock(this) || RingSettings.sbHideIcons(this)) {
            StatusBarHide.reaplicarAsync(this)
        }
        mainHandler.postDelayed(sbTick, 10 * 60_000L)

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

        // Señal móvil + tipo de red (4G/5G) — F119: también estado de llamada
        val cb = object : TelephonyCallback(),
            TelephonyCallback.SignalStrengthsListener,
            TelephonyCallback.DataConnectionStateListener,
            TelephonyCallback.CallStateListener {
            override fun onSignalStrengthsChanged(signalStrength: android.telephony.SignalStrength) {
                signalLevel = signalStrength.cellSignalStrengths
                    .maxOfOrNull { it.level } ?: 0
                updateNetworkLabel()
                publish()
            }

            override fun onCallStateChanged(state: Int) {
                applyCallState(state)   // F119: píldora de llamada en el ring
            }

            override fun onDataConnectionStateChanged(state: Int, networkType: Int) {
                updateNetworkLabel()
                publish()
            }
        }
        try {
            telephonyManager.registerTelephonyCallback(mainExecutor, cb)
            telephonyCallback = cb
            android.util.Log.d("AuroraDbg", "F119 telephony: call-state REGISTRADO")
        } catch (e: SecurityException) {
            // Sin READ_PHONE_STATE: el ring sigue con batería y conectividad.
            android.util.Log.d("AuroraDbg", "F119 telephony: sin READ_PHONE_STATE")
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

        // F121: avisos de acceso al sensor (cámara/micro/ubicación)
        startPrivacyWatch()

        updateNetworkLabel()
        publish()
    }

    private fun unregisterSources() {
        batteryReceiver?.let { runCatching { unregisterReceiver(it) } }
        batteryReceiver = null
        btReceiver?.let { runCatching { unregisterReceiver(it) } }
        btReceiver = null
        stopStepSensor()   // F109
        mainHandler.removeCallbacks(burnTick)   // F117
        mainHandler.removeCallbacks(sbTick)     // R3
        stopPrivacyWatch()   // F121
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

            // F60: título/artista y portada cambian con la pista
            override fun onMetadataChanged(metadata: android.media.MediaMetadata?) {
                updateSongGlance(metadata)
                ringView?.setAlbumArt(
                    metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
                )
            }
        }.also { mediaCallback = it }
        trackedControllers.forEach { c -> runCatching { c.unregisterCallback(cb) } }
        trackedControllers.clear()
        controllers?.forEach { c ->
            runCatching { c.registerCallback(cb) }
            trackedControllers.add(c)
        }
        // F60: portada inicial si la sesión ya tiene metadatos
        controllers?.firstOrNull()?.metadata?.let { md ->
            ringView?.setAlbumArt(
                md.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
            )
        }
        updateMusicState()
    }

    // F60: flash «título · artista» en el centro del ring al cambiar de pista
    private var lastSongTitle: String? = null

    private fun updateSongGlance(md: android.media.MediaMetadata?) {
        val title = md?.getText(android.media.MediaMetadata.METADATA_KEY_TITLE)?.toString()
        if (title.isNullOrEmpty() || title == lastSongTitle) return
        lastSongTitle = title
        if (!musicPlaying) return
        val artist = md?.getText(android.media.MediaMetadata.METADATA_KEY_ARTIST)?.toString()
        val text = if (artist.isNullOrBlank()) title else "$title · $artist"
        ringView?.showGlance("song", text, 4000)
    }

    private fun updateMusicState() {
        val wasPlaying = musicPlaying
        musicPlaying = trackedControllers.any {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        }
        // F124: el widget maestro refleja ▶/⏸ en vivo.
        if (WidgetCommon.mediaPlaying != musicPlaying) {
            WidgetCommon.mediaPlaying = musicPlaying
            runCatching { WidgetCommon.updateAll(this) }
        }
        // F51: el ring de multimedia aparece al empezar a sonar y se oculta
        // a los 60 s de estar parado (reaparece cuando vuelva a sonar).
        if (musicPlaying) {
            mainHandler.removeCallbacks(mediaHideRunnable)
            // F57: si la superposición se está ocultando con animación, no re-spawnear
            if (!mediaRingShown && !overlayHiding) {
                mediaRingShown = true
                ringView?.showMediaRing()
                applyRingPosition()   // F51: re-clamp con la ventana más alta
            }
        } else if (mediaRingShown && wasPlaying) {
            mainHandler.removeCallbacks(mediaHideRunnable)
            mainHandler.postDelayed(mediaHideRunnable, 60_000L)
        }
        // F56: el arco consume con la canción mientras suena (para al pausar);
        // F57: mientras se oculta con animación no se re-spawnea nada
        mainHandler.removeCallbacks(mediaProgressTick)
        if (musicPlaying && mediaRingShown && !overlayHiding) mainHandler.post(mediaProgressTick)
        publish()
    }

    /** Estado de batería desde un intent (evento o pegajoso). */
    private fun handleBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
        val prev = batteryPct
        if (level >= 0 && scale > 0) batteryPct = (level * 100) / scale
        // A2 (F123): al cambiar el % se refrescan los widgets (el arco del
        // widget maestro/compacto deja de quedarse congelado). Solo si cambió.
        if (batteryPct != prev) runCatching { WidgetCommon.updateAll(this) }
        // F122: temperatura de la batería (décimas de °C) → aviso/calor
        val tenths = intent.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, -1)
        if (tenths > 0) onBatteryTemp(tenths / 10f)
        val status = intent.getIntExtra(
            android.os.BatteryManager.EXTRA_STATUS,
            android.os.BatteryManager.BATTERY_STATUS_UNKNOWN
        )
        val wasCharging = charging
        charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
            status == android.os.BatteryManager.BATTERY_STATUS_FULL
        // F101: velocidad de esta sesión de carga (ETA) + vatios si el hardware los da
        val now = SystemClock.uptimeMillis()
        if (charging && !wasCharging) {
            chargeStartAt = now
            chargeStartPct = batteryPct
            chargeRatePerMin = 0f
            lastEtaShownAt = 0L      // F101b: nueva sesión → primer ETA al haber estimación
        } else if (!charging && wasCharging) {
            chargeStartAt = 0L
            chargeStartPct = -1
            chargeRatePerMin = 0f
            chargeWatts = -1f
            lastEtaShownAt = 0L      // F101b
        }
        if (charging && chargeStartPct >= 0 && chargeStartAt > 0) {
            val elapsedMin = (now - chargeStartAt) / 60_000f
            val gained = batteryPct - chargeStartPct
            if (elapsedMin >= 1f && gained > 0) {
                val inst = gained / elapsedMin
                chargeRatePerMin =
                    if (chargeRatePerMin <= 0f) inst else chargeRatePerMin * 0.7f + inst * 0.3f
            }
            val volts = intent.getIntExtra(android.os.BatteryManager.EXTRA_VOLTAGE, 0)
            val amps = getSystemService(android.os.BatteryManager::class.java)
                ?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
            chargeWatts = if (volts > 0 && amps != 0 && kotlin.math.abs(amps) in 50..3000) {
                kotlin.math.abs(amps) * volts / 1_000_000f
            } else -1f
        }
        RingSettings.updateBatteryState(this, batteryPct, charging)   // F100
        publish()
    }

    /**
     * F101b — minutos hasta el100% con la velocidad real de la sesión
     * (EMA de %/min); null mientras no haya estimación.
     */
    private fun chargeEtaMinutes(): Int? {
        if (!charging || chargeRatePerMin <= 0.01f) return null
        val remaining = (100 - batteryPct).coerceAtLeast(0)
        if (remaining <= 0) return null          // ya está al100%
        return (remaining / chargeRatePerMin).toInt().coerceAtLeast(1)
    }

    // F101b: último momento en que se enseñó el ETA bajo el % (0 = nunca)
    private var lastEtaShownAt = 0L

    /**
     * F101b — el ETA baja desde el %, se queda10 s y vuelve (RingView):
     * primer aviso en cuanto hay estimación de la sesión y después cada15 min
     * hasta completar la carga. Sin animación en ultra ahorro (F100).
     */
    private fun maybeShowChargeEta() {
        if (!charging || batteryPct >= 100) {
            lastEtaShownAt = 0L
            return
        }
        val now = SystemClock.uptimeMillis()
        if (lastEtaShownAt != 0L && now - lastEtaShownAt < 15 * 60_000L) return
        val min = chargeEtaMinutes() ?: return   // aún sin estimación
        lastEtaShownAt = now
        val text = "≈" + fmtDur(min * 60L)
        android.util.Log.d("AuroraDbg", "F101b eta show: $text (próximo en15 min)")
        ringView?.showChargeEta(text, 10_000L)
    }

    // ---------- F105: descargas en curso (icono pulsante + lo que falta) ----------

    /** F105: bucle de muestreo; corre mientras haya descarga o % de notif fresco. */
    private val downloadTick = object : Runnable {
        override fun run() {
            // Blindaje: cualquier error de F105 se loguea y sigue, sin tumbar el ring
            val active = runCatching { updateDownloadState() }.getOrElse {
                android.util.Log.d("AuroraDbg", "F105 error recuperado: $it")
                false
            }
            if (active) mainHandler.postDelayed(this, 2_000L)
            else dlTicking = false
        }
    }

    /** Arranca el bucle (si ya corre, no hace nada). */
    private fun startDownloadTick() {
        if (dlTicking) return
        dlTicking = true
        mainHandler.post(downloadTick)
    }

    /** Nueva notificación con barra de progreso (paquete + %). */
    private fun onDownloadProgress(pkg: String, pct: Int) {
        android.util.Log.d("AuroraDbg", "F105 progress: $pkg $pct%")
        dlPct = pct
        dlActiveUntil = SystemClock.uptimeMillis() + 15_000L
        if (dlIconPkg != pkg) {
            dlIconPkg = pkg
            dlIcon = runCatching { packageManager.getApplicationIcon(pkg).toBitmap(96, 96) }
                .getOrNull()
        }
        startDownloadTick()
    }

    /**
     * F105 — Primario: DownloadManager (bytes restantes + velocidad → ETA).
     * Respaldo: el % de la notificación (apps con descargador propio, p. ej.
     * Chrome). Devuelve true si el bucle debe seguir.
     */
    private fun updateDownloadState(): Boolean {
        val now = SystemClock.uptimeMillis()
        var remaining = -1L
        var running = false
        val dm = getSystemService(android.app.DownloadManager::class.java)
        if (dm != null) {
            val cur = runCatching {
                dm.query(
                    android.app.DownloadManager.Query()
                        .setFilterByStatus(android.app.DownloadManager.STATUS_RUNNING)
                )
            }.getOrNull()
            cur?.use { c ->
                // Literales del API público de DownloadManager (mapea a los
                // nombres internos del provider: total_size/bytes_so_far).
                // DEFENSA: getColumnIndex (sin Throw) + guardas — F105 jamás
                // debe poder tumbar el servicio del ring por un cambio del SO.
                val iT = c.getColumnIndex("total_size")
                val iS = c.getColumnIndex("bytes_so_far")
                if (iT < 0 || iS < 0) {
                    android.util.Log.d("AuroraDbg", "F105 sin columnas DM: ${c.columnNames.joinToString()}")
                    return@use
                }
                while (c.moveToNext()) {
                    running = true
                    val total = c.getLong(iT)
                    val sofar = c.getLong(iS)
                    if (total > 0 && sofar in 0..total) {
                        val rem = total - sofar
                        remaining = if (remaining < 0) rem else remaining + rem
                    }
                }
            }
        }
        // velocidad de bajada (EMA entre muestras de2s)
        if (remaining >= 0) {
            if (dlLastBytes >= 0 && now > dlLastAt) {
                val inst = (dlLastBytes - remaining) * 1000f / (now - dlLastAt)
                if (inst > 0f) {
                    dlRateBps = if (dlRateBps <= 0f) inst else dlRateBps * 0.7f + inst * 0.3f
                }
            }
            dlLastBytes = remaining
            dlLastAt = now
        } else {
            dlLastBytes = -1L
        }
        val notifFresh = now < dlActiveUntil
        if (running || notifFresh) {
            android.util.Log.d(
                "AuroraDbg", "F105 tick: running=$running rem=$remaining " +
                    "pct=$dlPct rate=${dlRateBps.toInt()}B/s"
            )
        }
        val text = when {
            remaining >= 0 -> {
                val size = fmtBytes(remaining)
                if (dlRateBps > 1024f) {
                    getString(R.string.dl_left_eta, size, fmtDur((remaining / dlRateBps).toLong()))
                } else getString(R.string.dl_left, size)
            }
            notifFresh && dlPct >= 0 -> getString(R.string.dl_left, "$dlPct %")
            running -> getString(R.string.dl_downloading)
            else -> null
        }
        val active = text != null
        if (text != dlText) {
            dlText = text
            android.util.Log.d("AuroraDbg", "F105 state: $text (dm=$remaining notif=$notifFresh)")
            publish()
        }
        if (!active) {
            // se acabó: limpia icono, % y velocidad
            dlIcon = null
            dlIconPkg = null
            dlPct = -1
            dlRateBps = 0f
            dlActiveUntil = 0L
        }
        return active
    }

    /** Bytes → "45,3 MB" (con Locale del usuario: coma decimal en ES). */
    private fun fmtBytes(b: Long): String = when {
        b >= 1024L * 1024 * 1024 ->
            String.format(Locale.getDefault(), "%.1f GB", b / (1024.0 * 1024 * 1024))
        b >= 1024L * 1024 ->
            String.format(Locale.getDefault(), "%.1f MB", b / (1024.0 * 1024))
        else -> String.format(Locale.getDefault(), "%.0f KB", b / 1024.0)
    }

    /** Segundos → "4 min" / "1 h 05". */
    private fun fmtDur(sec: Long): String {
        val m = (sec / 60).coerceAtLeast(1)
        return if (m < 60) "$m min" else "${m / 60} h ${"%02d".format(m % 60)}"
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
     * animación al salir. F16: respeta también el horario "No molestar".
     */
    private var currentForegroundPkg: String = ""

    // ---------- F57: ocultar/mostrar con la secuencia completa ----------
    // Al ocultar (widget, No molestar, apps elegidas…): primero se pliegan la
    // pila de skip y el ring de media (el punto vuelve a su hueco) y SOLO
    // después el ring principal se desvanece y se retira la ventana.
    private var overlayHiding = false

    private val pendingMainHide = Runnable {
        overlayHiding = false
        android.util.Log.d("AuroraDbg", "pendingMainHide -> setRingVisible(false)")
        ringView?.setRingVisible(false, animated = true) { detachWindow() }
    }

    private fun startAnimatedHide() {
        if (overlayHiding) { android.util.Log.d("AuroraDbg", "startAnimatedHide SKIP (overlayHiding)"); return }
        android.util.Log.d("AuroraDbg", "startAnimatedHide ->")
        mainHandler.removeCallbacks(pendingMainHide)
        val view = ringView ?: return
        var retracted = false
        if (view.mediaActive) {
            retracted = true
            overlayHiding = true
            mediaRingShown = false
            mainHandler.removeCallbacks(mediaHideRunnable)
            mainHandler.removeCallbacks(mediaProgressTick)
            view.hideMediaRing(animated = true)   // retracta también la pila (F53)
        }
        // F58: la burbuja de brújula también se pliega (el punto vuelve) antes de apagar
        if (view.compassShowing()) {
            retracted = true
            overlayHiding = true
            view.hideCompass(animated = true)
        }
        // F61: las burbujas de acciones rápidas se pliegan (los puntos vuelven)
        if (view.quickActionsShowing()) {
            retracted = true
            overlayHiding = true
            view.hideQuickActionsDots(animated = true)
        }
        // F63: la burbuja de mensaje se pliega y la tarjeta se cierra
        if (view.messageShowing()) {
            retracted = true
            overlayHiding = true
            view.hideMessageDot(animated = true)
        }
        hideMessageBox()
        if (retracted) {
            mainHandler.postDelayed(pendingMainHide, 660)   // pliegue 640 + holgura
        } else {
            pendingMainHide.run()
        }
    }

    private fun showRingAnimated() {
        android.util.Log.d("AuroraDbg", "showRingAnimated ->")
        mainHandler.removeCallbacks(pendingMainHide)
        overlayHiding = false
        val view = ringView ?: return
        ensureWindowAttached()
        view.setRingVisible(true, animated = true)
        // F57: si la música sigue sonando, el ring de media vuelve con su caída
        if (musicPlaying && !mediaRingShown) {
            mediaRingShown = true
            mainHandler.postDelayed({ ringView?.showMediaRing() }, 600)
        }
        if (musicPlaying && mediaRingShown) {
            mainHandler.removeCallbacks(mediaProgressTick)
            mainHandler.post(mediaProgressTick)
        }
    }

    /**
     * F78: condición ÚNICA de ocultado (antes duplicada en4 sitios:
     * applyForeground, scheduleTick, glanceAllowedHere y onEnsureVisible).
     * Con Aurora Ambient las apps elegidas se ocultan SIEMPRE (estricto),
     * aunque auto_hide esté apagado.
     * F83: «ocultar en horizontal» vive en el menú de Ambient → aplica con
     * el maestro (igual que «encoger en horizontal»).
     */
    private fun shouldHide(pkg: String?): Boolean =
        RingSettings.userHidden(this) ||
            (RingSettings.ambientEnabled(this) &&
                RingSettings.hideInLandscape(this) && isLandscape) ||
            RingSettings.inDndWindow(this) ||
            // F113: la lista de apps se aplica SIEMPRE (bien estricto) — ya
            // no depende de auto-ocultar ni del modo estricto de Ambient
            // (feedback: «todavía el ring aparece en apps que tengo en la
            // lista que no aparezcan»).
            RingSettings.hiddenApps(this).contains(pkg)

    private fun applyForeground(pkg: String) {
        currentForegroundPkg = pkg
        val hide = shouldHide(pkg)
        android.util.Log.d("AuroraDbg", "applyForeground pkg=$pkg hide=$hide autoHide=${RingSettings.autoHideEnabled(this)} ambient=${RingSettings.ambientEnabled(this)}")
        if (hide) {
            startAnimatedHide()
        } else {
            showRingAnimated()
        }
    }

    /** F16: revisa el horario "No molestar" periódicamente. */
    private var lastAutoTramo = -1   // F97
    private var lastOccasionDay = "" // F103: "dd-MM" de la ocasión ya aplicada

    /**
     * F103 — Anillos de ocasión: si HOY coincide con una fecha elegida, el ring
     * se decora con el tema asignado (prioridad sobre F97 y sobre la selección
     * manual). No se persiste: al terminar el día vuelve el tema normal.
     * Devuelve true si hay una ocasión activa (el llamador no debe tocar el tema).
     */
    private fun maybeApplyOccasion(): Boolean {
        val cal = java.util.Calendar.getInstance()
        val today = "%02d-%02d".format(
            cal.get(java.util.Calendar.DAY_OF_MONTH),
            cal.get(java.util.Calendar.MONTH) + 1
        )
        val occ = RingSettings.occasionToday(this)
            ?.takeIf { RingSettings.occasionsEnabled(this) }
        if (occ == null) {
            if (lastOccasionDay.isNotEmpty()) {
                // la ocasión terminó: vuelve el tema persistido (y F97 re-aplica su tramo)
                android.util.Log.d("AuroraDbg", "F103 occasion end: $lastOccasionDay -> restore")
                lastOccasionDay = ""
                lastAutoTramo = -1
                RingSettings.applyTheme(this)
                maybeApplyAutoTheme()
                ringView?.invalidate()
            }
            return false
        }
        if (lastOccasionDay == occ.dateMd && RingTheme.current.id == occ.themeId) return true
        val firstOfToday = lastOccasionDay != occ.dateMd
        lastOccasionDay = occ.dateMd
        android.util.Log.d("AuroraDbg", "F103 occasion: ${occ.dateMd} ${occ.name} -> ${occ.themeId}")
        RingTheme.select(occ.themeId)      // en memoria (no persistir: es solo hoy)
        runCatching { WidgetCommon.updateAll(this) }
        ringView?.invalidate()
        if (firstOfToday) triggerGlance("occasion", occ.name)   // destello de saludo
        return true
    }

    /**
     * F97 — Tema automático por tramo de hora: cuando cambia la franja (o se
     * activa/recaba algo), persiste y aplica el tema correspondiente (select +
     * widgets + repaint). Solo corre si el usuario lo activó; coste: una
     * comparación por minuto.
     */
    private fun maybeApplyAutoTheme() {
        if (!RingSettings.autoThemeEnabled(this)) {
            lastAutoTramo = -1
            return
        }
        val hour = java.util.Calendar.getInstance()
            .get(java.util.Calendar.HOUR_OF_DAY)
        val idx = RingSettings.autoThemeTramoIndex(hour)
        if (idx == lastAutoTramo) return
        lastAutoTramo = idx
        val want = RingSettings.autoThemeTramos(this).getOrNull(idx) ?: return
        if (RingTheme.current.id == want) return
        RingSettings.setThemeId(this, want)
        RingSettings.applyTheme(this)      // select del tema + widgets
        ringView?.invalidate()             // repinta el ring real
    }

    private val scheduleTick = object : Runnable {
        override fun run() {
            mainHandler.postDelayed(this, 60_000L)
            maybeTriggerScheduledGlance()
            // F60: escenas automáticas (hora diaria programada por escena)
            RingSettings.dueScene(this@RingOverlayService)?.let { name ->
                RingSettings.getPreset(this@RingOverlayService, name)?.let { preset ->
                    RingSettings.applyPreset(this@RingOverlayService, preset)
                    // F123 (B9): los widgets muestran la escena activa.
                    RingSettings.setActiveScene(this@RingOverlayService, name)
                    WidgetCommon.updateAll(this@RingOverlayService)
                    RingEvents.onSettingsChanged?.invoke()
                    haptic()
                }
            }
            if (!maybeApplyOccasion()) maybeApplyAutoTheme()   // F103 > F97: tema por tramo de hora
            maybeShowChargeEta()     // F101b: ETA bajo el % (al conectar y cada15 min)
            startDownloadTick()     // F105: red de seguridad por si la notif no trajo progreso
            // F78: condición única (incluye el modo estricto de Aurora Ambient)
            if (shouldHide(currentForegroundPkg)) {
                if (windowAttached) {
                    startAnimatedHide()
                }
            } else if (!windowAttached) {
                showRingAnimated()
            }
        }
    }

    // ---------- F16/F61: acciones rápidas (mantener el ring) ----------

    private var torchOn = false

    /** F61: mantener pulsado alterna las dos burbujas ⏱ y 🧭 que bajan del ring. */
    private fun toggleQuickActions() {
        val v = ringView ?: return
        if (v.quickActionsShowing()) {
            v.hideQuickActionsDots()
        } else {
            showQuickActions()
        }
    }

    private fun showQuickActions() {
        val v = ringView ?: return
        // F115: acciones intercambiables (máx.4) elegidas en Ajustes
        v.qaActions = RingSettings.quickActions(this)
        v.onQuickCountdown = { haptic(); openTimerPopup() }   // F107f: popup con el tiempo
        v.onQuickCompass = { haptic(); showCompass() }
        v.onQuickTorch = { haptic(); toggleTorch() }
        v.onQuickWeather = { haptic(); showWeatherGlanceNow() }
        v.onQuickApp = { haptic(); openFavApp() }
        v.onQuickDnd = { haptic(); toggleDndNow() }
        v.onQuickCamera = { haptic(); openCameraApp() }
        v.qaAppIcon = favAppIcon()   // icono real para la burbuja 📱
        v.showQuickActionsDots()
        // F107: la 🧭 de las burbujas sigue el rumbo vivo → sensor encendido
        mainHandler.removeCallbacks(compassSensorStop)
        if ("compass" in v.qaActions) startCompassSensor()
    }

    // ---------- F115: implementación de las nuevas acciones ----------

    /**
     * F124: despacha una acción rápida del widget maestro por id. Usa la MISMA
     * lógica que las burbujas del ring (una sola fuente de verdad).
     */
    private fun dispatchQuick(cmd: String) {
        when (cmd) {
            "timer" -> openTimerPopup()
            "compass" -> showCompass()
            "weather" -> showWeatherGlanceNow()
            "app" -> openFavApp()
            "dnd" -> toggleDndNow()
            "camera" -> openCameraApp()
            "torch" -> toggleTorch()
            "media" -> toggleMedia()
        }
    }

    /** Destello del clima ahora (o aviso si no está configurado). */
    private fun showWeatherGlanceNow() {
        maybeFetchWeather()
        val temp = RingSettings.weatherTemp(this)
        val code = RingSettings.weatherCode(this)
        if (RingSettings.glanceWeather(this) && temp.isFinite() && code >= 0) {
            triggerGlance(WeatherNow.kindForCode(code), "${temp.roundToInt()}°")
        } else {
            Toast.makeText(this, R.string.qa_weather_off, Toast.LENGTH_SHORT).show()
        }
    }

    /** Abre la app favorita (o aviso si falta elegirla). */
    private fun openFavApp() {
        val pkg = RingSettings.favApp(this)
        val launch = pkg.takeIf { it.isNotEmpty() }
            ?.let { packageManager.getLaunchIntentForPackage(it) }
        if (launch == null) {
            Toast.makeText(this, R.string.qa_app_pick, Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
        }.onFailure {
            Toast.makeText(this, R.string.qa_app_pick, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Conmuta No Molestes (interruptFilter ALL↔PRIORITY). Requiere la
     * política de notificaciones: si falta, se abre su pantalla de permiso.
     */
    private fun toggleDndNow() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            Toast.makeText(this, R.string.qa_dnd_perm, Toast.LENGTH_SHORT).show()
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return
        }
        // F115: el filtro se gestiona en NotificationManager (no en Policy)
        val cur = nm.currentInterruptionFilter
        val dndOn = cur != android.app.NotificationManager.INTERRUPTION_FILTER_ALL
        val target = if (dndOn) {
            android.app.NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
        }
        runCatching { nm.setInterruptionFilter(target) }
        Toast.makeText(
            this,
            if (dndOn) R.string.qa_dnd_off else R.string.qa_dnd_on,
            Toast.LENGTH_SHORT
        ).show()
    }

    /** Abre la cámara del sistema (atajo rápido). */
    private fun openCameraApp() {
        val i = Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(i) }
            .onFailure {
                Toast.makeText(this, R.string.qa_camera_off, Toast.LENGTH_SHORT).show()
            }
    }

    /** Icono de la app favorita para la burbuja 📱 (null si no hay). */
    private fun favAppIcon(): android.graphics.Bitmap? {
        val pkg = RingSettings.favApp(this)
        if (pkg.isEmpty()) return null
        return runCatching {
            packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
        }.getOrNull()
    }

    private fun hideQuickActions() {
        ringView?.hideQuickActionsDots()
        // F107: si no está la brújula grande abierta, se apaga el sensor
        if (ringView?.compassShowing() != true) {
            mainHandler.removeCallbacks(compassSensorStop)
            mainHandler.postDelayed(compassSensorStop, 500L)
        }
    }

    // ---------- F63: vista previa de mensajes (opcional, apagada por defecto) ----------

    private var msgBox: View? = null
    private var msgBoxParams: WindowManager.LayoutParams? = null
    private val msgBoxAutoClose = Runnable { hideMessageBox() }

    /** Llegó un mensaje de una app permitida con la vista previa activada. */
    private fun onMessagePosted(pkg: String) {
        val view = ringView ?: return
        if (view.isAmbientShrunk) return   // F78: encogido en horizontal → no molestar
        if (!RingSettings.msgPreviewEnabled(this)) return
        if (!windowAttached) return                 // ring oculto → no animar
        if (view.mediaActive || view.quickActionsShowing()) return  // no interrumpir
        val latest = MessageStore.latest ?: return
        // F74: color de la app + badge de la burbuja
        view.setMessageAppColor(appColorFor(pkg))
        if (view.messageShowing()) {
            view.setMessageCount(MessageStore.count)
            view.setMessageIcon(latest.icon)         // F63b
            return
        }
        // Si no hay punto libre, solo se pierde la animación (el icono del
        // centro de todas formas se muestra con showNotificationIcon).
        view.setMessageIcon(latest.icon)             // F63b
        view.showMessageDot(MessageStore.count)
        updateMsgTouchCatcher()                      // F89: cesto al instante
    }

    /** F74: color de marca conocido por la app emisora (null = acento tema).
     *  F117: si no está en la lista se extrae el color dominante de SU ICONO. */
    private fun appColorFor(pkg: String): Int? {
        when (pkg) {
            "com.whatsapp", "com.whatsapp.w4b" -> return Color.rgb(37, 211, 102)   // verde WA
            "org.telegram.messenger" -> return Color.rgb(41, 185, 244)             // azul TG
            "com.google.android.apps.messaging" -> return Color.rgb(52, 120, 246)  // Messages
            "com.samsung.android.messaging" -> return Color.rgb(46, 124, 246)      // Samsung
        }
        if (appColorCache.containsKey(pkg)) return appColorCache[pkg]
        val icon = runCatching {
            packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
        }.getOrNull()
        val c = icon?.let { dominantColor(it) }
        appColorCache[pkg] = c
        return c
    }

    /** F117: color dominante del icono — muestrea, descarta casi-negros y
     *  casi-grises, y devuelve el bucket más frecuente (cuantizado a16). */
    private fun dominantColor(bmp: android.graphics.Bitmap): Int? {
        val buckets = HashMap<Int, Int>()
        val w = bmp.width
        val h = bmp.height
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val p = bmp.getPixel(x, y)
                if (((p ushr 24) and 0xFF) > 200) {
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    val mx = maxOf(r, g, b)
                    val mn = minOf(r, g, b)
                    if (mx > 70 && (mx - mn) > 40) {   // ni negro ni gris
                        val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                        buckets[key] = (buckets[key] ?: 0) + 1
                    }
                }
                x += 3
            }
            y += 3
        }
        if (buckets.isEmpty()) return null
        val key = buckets.maxByOrNull { it.value }?.key ?: return null
        val r = ((key shr 8) and 0xF) * 17
        val g = ((key shr 4) and 0xF) * 17
        val b = (key and 0xF) * 17
        return Color.rgb(r, g, b)
    }

    /** F117: caché de colores extraídos (pkg → color o null). */
    private val appColorCache = HashMap<String, Int?>()

    /** Tocar la burbuja 💬: marca como vista y abre la tarjeta con el texto. */
    private fun showMessageBox() {
        val ring = ringView ?: return
        if (msgBox != null) {
            android.util.Log.d("AuroraDbg", "F108 card SKIP (ya abierta)")
            return
        }
        val first = MessageStore.latest
        if (first == null) {
            android.util.Log.d(
                "AuroraDbg", "F108 card SKIP (sin hilos: count=${MessageStore.count})"
            )
            return
        }
        android.util.Log.d(
            "AuroraDbg",
            "F108 card OPEN hilos=${MessageStore.threads.size} " +
                "reply=${MessageStore.hasReply(first)}"
        )
        MessageStore.markSeen()
        ring.setMessageCount(0)

        val accent = UiAccent.get(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = msgCardBackground(accent)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        // F74: con varios remitentes primero la lista; si solo queda uno, detalle
        if (MessageStore.threads.size > 1) buildMsgList(root, accent)
        else buildMsgDetail(root, first, accent, fromList = false)
        addMsgBoxWindow(root, ring)
    }

    /** F74: fondo de la tarjeta (mismo estilo que F63). */
    private fun msgCardBackground(accent: Int): GradientDrawable = GradientDrawable().apply {
        setColor(Color.rgb(18, 24, 34))
        cornerRadius = dp(18).toFloat()
        setStroke(
            dp(1),
            Color.argb(140, Color.red(accent), Color.green(accent), Color.blue(accent))
        )
    }

    /** F74: reconstruye el contenido de la tarjeta en caliente. */
    private fun rebuildMsgBox(accent: Int, build: (LinearLayout) -> Unit) {
        val box = msgBox as? LinearLayout ?: return
        // Retira foco/teclado de una posible respuesta abierta
        msgBoxParams?.let { p ->
            p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            runCatching { windowManager.updateViewLayout(box, p) }
        }
        runCatching {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(box.windowToken, 0)
        }
        box.removeAllViews()
        build(box)
        runCatching { windowManager.updateViewLayout(box, msgBoxParams) }
    }

    /** F74: lista de los últimos hilos (varios remitentes a la vez). */
    private fun buildMsgList(root: LinearLayout, accent: Int) {
        root.removeAllViews()
        root.addView(TextView(this).apply {
            text = getString(R.string.msg_card_list)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(accent)
            setPadding(0, 0, 0, dp(6))
        })
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        for (msg in MessageStore.threads) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, dp(8))
                setOnClickListener {
                    rebuildMsgBox(accent) { box ->
                        buildMsgDetail(box, msg, accent, fromList = true)
                    }
                }
            }
            msg.icon?.let { bmp ->
                row.addView(ImageView(this).apply {
                    setImageBitmap(bmp)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }, LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(10) })
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginEnd = dp(8) }
            }
            col.addView(TextView(this).apply {
                text = msg.title
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
            })
            col.addView(TextView(this).apply {
                text = msg.text
                textSize = 11.5f
                setTextColor(RingTheme.TEXT_SECONDARY)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            row.addView(col)
            row.addView(TextView(this).apply {
                text = fmt.format(Date(msg.time))
                textSize = 11f
                setTextColor(RingTheme.TEXT_SECONDARY)
            })
            root.addView(row)
            root.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
                )
                setBackgroundColor(Color.argb(40, 130, 145, 165))
            })
        }
        root.addView(msgCloseBtn())
    }

    /** F74: botón ✕ de cierre (compartido por lista y detalle). */
    private fun msgCloseBtn(): Button = Button(this).apply {
        text = "✕"
        textSize = 14f
        contentDescription = getString(R.string.msg_card_close)
        background = GradientDrawable().apply {
            setColor(Color.rgb(38, 48, 62))
            cornerRadius = dp(12).toFloat()
        }
        setTextColor(Color.WHITE)
        setOnClickListener { hideMessageBox() }
    }

    /** F74: detalle de un hilo — cabecera, texto, respuesta y acciones. */
    private fun buildMsgDetail(
        root: LinearLayout, msg: MessageStore.Msg, accent: Int, fromList: Boolean,
    ) {
        root.removeAllViews()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        if (fromList) {
            header.addView(TextView(this).apply {
                text = "‹"
                textSize = 22f
                setTextColor(accent)
                setPadding(0, 0, dp(10), 0)
                setOnClickListener {
                    rebuildMsgBox(accent) { box -> buildMsgList(box, accent) }
                }
            })
        }
        msg.icon?.let { bmp ->
            header.addView(ImageView(this).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }, LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(8) })
        }
        header.addView(TextView(this).apply {
            text = msg.appLabel
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(accent)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(TextView(this).apply {
            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.time))
            textSize = 12f
            setTextColor(RingTheme.TEXT_SECONDARY)
        })
        root.addView(header)
        root.addView(TextView(this).apply {
            text = msg.title
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(6), 0, dp(2))
        })
        root.addView(TextView(this).apply {
            text = msg.text
            textSize = 13.5f
            setTextColor(RingTheme.TEXT_PRIMARY)
            maxLines = 6
            ellipsize = android.text.TextUtils.TruncateAt.END
            setLineSpacing(dp(2).toFloat(), 1f)
        })
        // Fila de respuesta (oculta hasta pulsar «Responder»)
        val editRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
            visibility = View.GONE
        }
        val input = EditText(this).apply {
            hint = getString(R.string.msg_card_hint)
            setTextColor(Color.WHITE)
            setHintTextColor(RingTheme.TEXT_SECONDARY)
            background = GradientDrawable().apply {
                setColor(Color.rgb(26, 32, 40))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            maxLines = 3
        }
        val sendBtn = Button(this).apply {
            text = getString(R.string.msg_card_send)
            textSize = 12f
            background = GradientDrawable().apply {
                setColor(accent)
                cornerRadius = dp(12).toFloat()
            }
            setTextColor(Color.BLACK)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                val reply = input.text.toString().trim()
                if (reply.isNotEmpty()) {
                    // F108a: sendReply avisa si el envío falló (p. ej. la
                    // notificación de origen ya fue cancelada por la app).
                    if (sendReply(msg, reply)) {
                        Toast.makeText(
                            this@RingOverlayService, R.string.msg_sent_toast,
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            this@RingOverlayService, R.string.msg_reply_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    MessageStore.removeThread(msg.key)
                    afterThreadChange(accent)
                }
            }
        }
        editRow.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        editRow.addView(sendBtn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(8) })
        root.addView(editRow)
        // Fila principal: Responder (si la app lo permite) · Abrir · ✕
        val notif = msg.notification
        val hasReply = MessageStore.hasReply(msg)
        val hasOpen = notif?.contentIntent != null ||
            packageManager.getLaunchIntentForPackage(msg.pkg) != null
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        if (hasReply) {
            btnRow.addView(Button(this).apply {
                text = getString(R.string.msg_card_reply)
                textSize = 13f
                background = GradientDrawable().apply {
                    setColor(accent)
                    cornerRadius = dp(12).toFloat()
                }
                setTextColor(Color.BLACK)
                setOnClickListener {
                    editRow.visibility = View.VISIBLE
                    // La ventana necesita foco para el teclado
                    msgBoxParams?.let { p ->
                        p.flags = p.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                        runCatching { windowManager.updateViewLayout(msgBox, p) }
                    }
                    input.requestFocus()
                    // F108a: el foco de la ventana se concede en el siguiente
                    // passe de layout — pedir el teclado al instante fallaba en
                    // silencio. Se pide tras el layout y, por si acaso, otra
                    // vez a los250 ms.
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                    input.post { imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT) }
                    input.postDelayed({
                        if (editRow.visibility == View.VISIBLE) {
                            imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
                        }
                    }, 250L)
                }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            })
        }
        if (hasOpen) {
            btnRow.addView(Button(this).apply {
                text = getString(R.string.msg_card_open)
                textSize = 13f
                background = GradientDrawable().apply {
                    setColor(Color.rgb(38, 48, 62))
                    cornerRadius = dp(12).toFloat()
                }
                setTextColor(Color.WHITE)
                setOnClickListener {
                    openMessageApp(msg)
                    hideMessageBox()
                }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            })
        }
        btnRow.addView(msgCloseBtn(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(btnRow)
        // F74: acciones extra — Leído · Copiar · Silenciar
        val actRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        fun actBtn(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            textSize = 11.5f
            background = GradientDrawable().apply {
                setColor(Color.rgb(38, 48, 62))
                cornerRadius = dp(10).toFloat()
            }
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { onClick() }
        }
        fun actLp() = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { marginEnd = dp(6) }
        actRow.addView(actBtn(getString(R.string.msg_card_read)) {
            RingEvents.onCancelNotification?.invoke(msg.key)
            MessageStore.removeThread(msg.key)
            Toast.makeText(this, R.string.msg_read_toast, Toast.LENGTH_SHORT).show()
            afterThreadChange(accent)
        }, actLp())
        actRow.addView(actBtn(getString(R.string.msg_card_copy)) {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("aurora", msg.text))
            Toast.makeText(this, R.string.msg_copied, Toast.LENGTH_SHORT).show()
        }, actLp())
        // F117: copia de código OTP/2FA con UN toque (solo en memoria —
        // el código nunca se guarda en disco ni sale del teléfono).
        // Límites SOLO contra dígitos: "es123456" debe casar (con \b no lo
        // hacía porque letra+dígito no tiene borde de palabra). OJO: el
        // grupo de captura (…) es obligatorio — sin él get(1) lanza
        // IndexOutOfBoundsException (crash encontrado en pruebas).
        val otpCode = Regex("(?<!\\d)(\\d{4,8})(?!\\d)").find(msg.text)
            ?.groupValues?.get(1)
        if (otpCode != null) {
            actRow.addView(actBtn(getString(R.string.msg_card_code)) {
                val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("otp", otpCode))
                Toast.makeText(this, R.string.msg_code_copied, Toast.LENGTH_SHORT).show()
            }, actLp())
        }
        actRow.addView(actBtn(getString(R.string.msg_card_mute)) {
            MessageStore.mute(msg.pkg)
            RingEvents.onCancelNotification?.invoke(msg.key)
            MessageStore.removeThread(msg.key)
            Toast.makeText(this, R.string.msg_muted, Toast.LENGTH_SHORT).show()
            afterThreadChange(accent)
        })
        root.addView(actRow)
    }

    /** F74: tras leer/silenciar un hilo: vuelve a la lista o se cierra. */
    private fun afterThreadChange(accent: Int) {
        if (MessageStore.threads.isEmpty()) {
            MessageStore.count = 0
            hideMessageBox()
        } else {
            rebuildMsgBox(accent) { box -> buildMsgList(box, accent) }
        }
    }

    /** Monta la ventana de la tarjeta (F63) con el contenido ya construido. */
    // ---------- F112: cesto a pantalla completa mientras la tarjeta está abierta ----------
    // La tarjeta es una ventana pequeña con FLAG_NOT_TOUCH_MODAL: los toques
    // fuera de ella pasan a la app de debajo y la tarjeta se quedaba abierta.
    // Se añade un velo TRANSPARENTE a pantalla completo POR DEBAJO (se añade
    // antes que la tarjeta, que queda encima): tocar cualquier otra parte de
    // la pantalla cierra la tarjeta. El velo no roba el foco (teclado OK).
    private var msgScrimView: View? = null

    private fun addMsgScrim() {
        if (msgScrimView != null) return
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "AuroraMsgScrim"   // identificable en dumpsys
        }
        val v = View(this)
        v.setOnClickListener { hideMessageBox() }
        val add = runCatching { windowManager.addView(v, p) }
        if (add.isFailure) {
            android.util.Log.e("AuroraDbg", "CARD scrim FAIL", add.exceptionOrNull())
        } else {
            msgScrimView = v
            android.util.Log.d("AuroraDbg", "F112 scrim add OK")
        }
    }

    private fun removeMsgScrim() {
        val v = msgScrimView ?: return
        msgScrimView = null
        runCatching { windowManager.removeView(v) }
    }

    private fun addMsgBoxWindow(root: LinearLayout, ring: RingView) {
        addMsgScrim()   // F112: velo debajo (la tarjeta se añade después → encima)
        val params = WindowManager.LayoutParams(
            dp(310), ViewGroup.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(10)
            y = (ringParams?.y ?: dp(10)) + ring.ringSizePx.toInt() +
                ring.mediaExtraPx().toInt() + ring.pctExtraPx().toInt() + dp(8)
        }
        val addRes = runCatching { windowManager.addView(root, params) }
        if (addRes.isFailure) android.util.Log.e("AuroraDbg", "CARD addView FAIL", addRes.exceptionOrNull())
        else android.util.Log.d("AuroraDbg", "F108 card ventana add OK")
        msgBox = root
        msgBoxParams = params
        // F63c: al abrir la tarjeta, la burbuja 💬 se pliega (la tarjeta la
        // sustituye); los parámetros ya se calcularon con su slot incluido,
        // así que la tarjeta nace justo donde estaba la burbuja.
        ring.hideMessageDot(animated = true)
        mainHandler.postDelayed(msgBoxAutoClose, 60_000L)
    }

    private fun hideMessageBox() {
        mainHandler.removeCallbacks(msgBoxAutoClose)
        removeMsgScrim()   // F112: el velo vive mientras la tarjeta
        val box = msgBox
        val params = msgBoxParams
        msgBox = null
        msgBoxParams = null
        if (box != null) {
            // F63d: cada operación por separado — si una falla, las demás
            // siguen ejecutándose y la ventana SIEMPRE se retira.
            runCatching {
                if (params != null &&
                    params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0
                ) {
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    windowManager.updateViewLayout(box, params)
                }
            }
            runCatching {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(box.windowToken, 0)
            }
            runCatching { windowManager.removeView(box) }
        }
    }

    /** Respuesta inline: se rellena el RemoteInput de la acción de la app. */
    private fun sendReply(msg: MessageStore.Msg, text: String): Boolean {
        val action = msg.notification.actions
            ?.firstOrNull { !it.remoteInputs.isNullOrEmpty() }
        if (action == null) {
            android.util.Log.d("AuroraDbg", "F108 reply sin accion con RemoteInput")
            return false
        }
        val res = runCatching {
            val fillIn = Intent()
            val results = Bundle()
            for (ri in action.remoteInputs) results.putCharSequence(ri.resultKey, text)
            RemoteInput.addResultsToIntent(action.remoteInputs, fillIn, results)
            // F108a: igual que al abrir — el emisor (nosotros) debe otorgar
            // sus privilegios de arranque en segundo plano (Android 14+).
            action.actionIntent.send(this, 0, fillIn, null, null, null, balOptions())
        }
        android.util.Log.d(
            "AuroraDbg",
            "F108 reply ok=${res.isSuccess} err=${res.exceptionOrNull()?.message}"
        )
        return res.isSuccess
    }

    /**
     * F108a: `ActivityOptions` con el modo de arranque en segundo plano
     * otorgado. Sin esto, Android 14+ **bloquea en silencio** el envío de un
     * `PendingIntent` creado por otra app (no lanza excepción: el sistema
     * solo lo anota en Logcat), y por eso «Abrir» cerraba la tarjeta sin
     * hacer nada. `ALLOW_IF_VISIBLE` lo permite solo si nuestra app está
     * visible en pantalla (lo está: la tarjeta es una ventana overlay con
     * permiso `SYSTEM_ALERT_WINDOW`, excepción general de BAL).
     */
    private fun balOptions(): Bundle =
        android.app.ActivityOptions.makeBasic().apply {
            setPendingIntentBackgroundActivityStartMode(
                android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
            )
        }.toBundle()

    /** Abre el chat real (contentIntent) o, en su defecto, la app. */
    private fun openMessageApp(msg: MessageStore.Msg) {
        val contentIntent = msg.notification.contentIntent
        var abierto = false
        if (contentIntent != null) {
            abierto = runCatching {
                contentIntent.send(this, 0, null, null, null, null, balOptions())
            }.also {
                android.util.Log.d(
                    "AuroraDbg",
                    "F108 open send ok=${it.isSuccess} err=${it.exceptionOrNull()?.message}"
                )
            }.isSuccess
        }
        if (!abierto) {
            val launch = packageManager.getLaunchIntentForPackage(msg.pkg)
            val ok = launch != null && runCatching {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
            }.isSuccess
            android.util.Log.d("AuroraDbg", "F108 open fallback pkg=${msg.pkg} ok=$ok")
        }
        // F74: consume solo ese hilo (los demás siguen en la lista)
        MessageStore.removeThread(msg.key)
        if (MessageStore.threads.isEmpty()) MessageStore.count = 0
    }

    private fun mediaController(): MediaController? =
        trackedControllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: trackedControllers.firstOrNull()

    private fun toggleMedia() {
        val ctrl = mediaController()
        runCatching {
            if (ctrl?.playbackState?.state == PlaybackState.STATE_PLAYING) {
                ctrl.transportControls?.pause()
            } else {
                ctrl?.transportControls?.play()
            }
        }
    }

    // ---------- F55: brújula (sensor de rotación mientras se muestra) ----------
    private var compassSensor: android.hardware.SensorManager? = null
    private var compassListener: android.hardware.SensorEventListener? = null

    private val compassSensorStop = Runnable { stopCompassSensor() }

    /** Muestra la brújula en pantalla (duración configurable, 8 s por defecto)
     *  y escucha el sensor solo ese rato. */
    private fun showCompass() {
        val view = ringView ?: return
        val dur = RingSettings.compassDurationMs(this)
        view.showCompass(dur)
        startCompassSensor()
        mainHandler.removeCallbacks(compassSensorStop)
        mainHandler.postDelayed(compassSensorStop, dur + 500L)
    }

    private fun startCompassSensor() {
        if (compassListener != null) return
        val sm = compassSensor
            ?: (getSystemService(android.hardware.SensorManager::class.java) as? android.hardware.SensorManager)
                ?.also { compassSensor = it }
            ?: return
        val sensor = sm.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR) ?: return
        val l = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(event: android.hardware.SensorEvent) {
                val rot = FloatArray(16)
                android.hardware.SensorManager.getRotationMatrixFromVector(rot, event.values)
                val orient = FloatArray(3)
                android.hardware.SensorManager.getOrientation(rot, orient)
                var deg = Math.toDegrees(orient[0].toDouble()).toFloat()
                if (deg < 0f) deg += 360f
                ringView?.setCompassHeading(deg)
            }

            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
        }
        sm.registerListener(l, sensor, android.hardware.SensorManager.SENSOR_DELAY_UI)
        compassListener = l
    }

    private fun stopCompassSensor() {
        compassListener?.let { l -> compassSensor?.unregisterListener(l) }
        compassListener = null
    }

    private fun toggleTorch() {
        runCatching {
            val cm = getSystemService(android.hardware.camera2.CameraManager::class.java)
            val id = cm.cameraIdList.firstOrNull() ?: return
            torchOn = !torchOn
            cm.setTorchMode(id, torchOn)
            // F124: el widget maestro refleja la linterna en vivo.
            if (WidgetCommon.torchOn != torchOn) {
                WidgetCommon.torchOn = torchOn
                runCatching { WidgetCommon.updateAll(this) }
            }
            // F120: brillo configurable (Android 13+; el HW anuncia el máximo)
            val lvl = RingSettings.torchLevel(this)
            if (torchOn && lvl > 0 && android.os.Build.VERSION.SDK_INT >= 33) {
                runCatching { cm.turnOnTorchWithStrengthLevel(id, lvl) }
            }
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                val max = runCatching {
                    cm.getCameraCharacteristics(id).get(
                        android.hardware.camera2.CameraCharacteristics
                            .FLASH_INFO_STRENGTH_MAXIMUM_LEVEL
                    ) ?: 1
                }.getOrDefault(1)
                val now = runCatching { cm.getTorchStrengthLevel(id) }.getOrDefault(-1)
                android.util.Log.d(
                    "AuroraDbg",
                    "F120 torch on=$torchOn max=$max nivel=$now (pref=$lvl)"
                )
            } else {
                android.util.Log.d("AuroraDbg", "F120 torch on=$torchOn (Android<13)")
            }
        }.onFailure {
            mainHandler.post {
                // R2 (Lote B): si lo que falta es el permiso, se pide AL
                // ACTIVAR (se abre Ajustes con el diálogo de cámara en marcha)
                if (ContextCompat.checkSelfPermission(
                        this, android.Manifest.permission.CAMERA
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    runCatching {
                        startActivity(Intent(this, MainActivity::class.java).apply {
                            putExtra("ask", "camera")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    }
                }
                Toast.makeText(
                    this,
                    getString(R.string.torch_no_perm_toast),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /**
     * F118: acción del deslizamiento sobre el ring.
     * ↑↓ = volumen de música (sin permiso) · ←→ = pista siguiente/anterior
     * (la misma sesión multimedia que usan los controles del ring).
     */
    private fun swipeAction(dir: String) {
        when (dir) {
            "up", "down" -> runCatching {
                val am = getSystemService(android.media.AudioManager::class.java)
                am.adjustStreamVolume(
                    android.media.AudioManager.STREAM_MUSIC,
                    if (dir == "up") 1 else -1,
                    0   // sin sonido de UI
                )
                android.util.Log.d(
                    "AuroraDbg",
                    "F118 swipe $dir → volumen " +
                        am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) + "/" +
                        am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                )
            }
            "left", "right" -> runCatching {
                val c = mediaController()
                if (dir == "right") c?.transportControls?.skipToNext()
                else c?.transportControls?.skipToPrevious()
                android.util.Log.d(
                    "AuroraDbg", "F118 swipe $dir → pista (sesión=${c != null})"
                )
            }
        }
    }

    // ---------- F119: llamadas en el ring ----------
    /** Estado actual de la llamada (IDLE = sin llamada). */
    private var callStateNow = TelephonyManager.CALL_STATE_IDLE

    /** Nombre del llamador — vive SOLO en memoria (viene de la notificación
     *  del marcador, EXTRA_NAME; nunca se guarda en disco, REQ-007). */
    private var callName: String? = null

    /** F133: PendingIntent de Contestar / Rechazar de la notificación del
     *  marcador — también SOLO en memoria (REQ-007). */
    private var callAnswerIntent: android.app.PendingIntent? = null
    private var callDeclineIntent: android.app.PendingIntent? = null

    /** F119: estado de llamada → píldora en el ring (entrante / en curso). */
    private fun applyCallState(state: Int) {
        val v = ringView ?: return
        callStateNow = state
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                android.util.Log.d(
                    "AuroraDbg", "F119 llamada ENTRANTE nombre=${callName ?: "-"} " +
                        "answer=${callAnswerIntent != null} decline=${callDeclineIntent != null}"
                )
                v.showCall(
                    ringing = true, name = callName,
                    hasAnswer = callAnswerIntent != null,
                    hasDecline = callDeclineIntent != null
                )
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                android.util.Log.d(
                    "AuroraDbg", "F119 llamada EN CURSO nombre=${callName ?: "-"}"
                )
                // F133: en curso no hay acciones (contestar ya no aplica)
                v.showCall(
                    ringing = false, name = callName,
                    hasAnswer = false, hasDecline = false
                )
            }
            else -> {
                android.util.Log.d("AuroraDbg", "F119 llamada terminada")
                v.hideCall()
                callName = null
                callAnswerIntent = null      // F133
                callDeclineIntent = null     // F133
            }
        }
    }

    /** F133: envía la acción de la notificación (contestar / rechazar).
     *  El usuario pide CONTESTAR desde la píldora: si hay acción y falla, NO
     *  se abre la app de teléfono (solo se loguea); el fallback a ACTION_DIAL
     *  queda reservado para el caso de no tener ninguna acción. */
    private fun sendCallAction(answer: Boolean) {
        val pi = if (answer) callAnswerIntent else callDeclineIntent
        var err: String? = null
        val ok = pi != null && runCatching { pi.send() }
            .onFailure { err = it.toString() }
            .isSuccess
        android.util.Log.d(
            "AuroraDbg", "F133 call action answer=$answer ok=$ok" +
                (if (err != null) " err=$err" else "")
        )
        if (!ok && pi == null) {
            runCatching {
                startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    // ---------- F122: batería y calor ----------
    private var batteryTempC = 0f
    private var tempLogged = false
    private var heatAlertedAt = 0L
    private var heatMode = false

    /**
     * F122: con la temperatura de la batería — aviso (≥40 °C, una vez cada
     *30 min con histeresis) y **modo calor** (≥42 °C): se ahorra el repintado
     * del destello de notificación mientras dure. Sin permisos.
     */
    private fun onBatteryTemp(c: Float) {
        batteryTempC = c
        if (!tempLogged) {
            tempLogged = true
            android.util.Log.d("AuroraDbg", "F122 temp inicial=" + c + "°C")
        }
        val now = SystemClock.uptimeMillis()
        if (c >= 40f && !heatMode && now - heatAlertedAt > 30 * 60_000L) {
            heatAlertedAt = now
            android.util.Log.d("AuroraDbg", "F122 aviso de calor temp=" + c + "°C")
            triggerGlance("temp", String.format("%.0f °C", c))
        }
        val hot = c >= 42f
        if (hot != heatMode) {
            heatMode = hot
            android.util.Log.d("AuroraDbg", "F122 modo calor=" + hot + " temp=" + c + "°C")
        }
    }

    // ---------- F121: aviso de accesos (cámara/micro/ubicación de otras apps) ----------
    // AppOps da el paquete exacto; en algunos OEM registra pero no dispara,
    // así que se apoyan además en dos callbacks de sistema que SÍ funcionan
    // en todos los dispositivos (cámara por disponibilidad y micrófono por
    // configuración de grabación). Sin permisos nuevos.
    private val privacyAppOps = LinkedHashSet<String>()      // con atribución
    private val privacyFallback = LinkedHashSet<String>()    // sin atribución
    private var appOpsWatcher: android.app.AppOpsManager.OnOpActiveChangedListener? = null
    private var cameraWatcher: android.hardware.camera2.CameraManager.AvailabilityCallback? = null
    private var recWatcher: android.media.AudioManager.AudioRecordingCallback? = null
    private val camBusy = HashSet<String>()
    private var recConfigs = 0

    private fun privacyKey(op: String): String = when (op) {
        android.app.AppOpsManager.OPSTR_CAMERA -> "camera"
        android.app.AppOpsManager.OPSTR_RECORD_AUDIO -> "mic"
        else -> "loc"
    }

    private fun privacyEmojiFor(key: String): String = when (key) {
        "camera" -> "📷"
        "mic" -> "🎤"
        else -> "📍"
    }

    /** F121: el badge muestra la fuente activa más reciente (o nada). */
    private fun refreshPrivacyBadge() {
        val key = privacyAppOps.lastOrNull() ?: privacyFallback.lastOrNull()
        ringView?.setPrivacyBadge(key?.let { privacyEmojiFor(it) })
    }

    private fun appOpsEvent(op: String, pkg: String, active: Boolean) {
        if (pkg == packageName) return   // lo nuestro (p. ej. la linterna) no avisa
        val key = privacyKey(op)
        if (active) {
            privacyAppOps.remove(key)
            privacyAppOps.add(key)   // la más reciente, al final
            android.util.Log.d("AuroraDbg", "F121 $key ACTIVA por $pkg")
        } else {
            privacyAppOps.remove(key)
            android.util.Log.d("AuroraDbg", "F121 $key libre ($pkg)")
        }
        refreshPrivacyBadge()
    }

    /** F121: registra los tres detectores. */
    private fun startPrivacyWatch() {
        if (!RingSettings.privacyAlertEnabled(this)) {
            android.util.Log.d("AuroraDbg", "F121 aviso de accesos APAGADO (ajuste)")
            return
        }
        // 1) AppOps: atribución exacta (funciona en el Pixel; en MIUI/ColorOS
        //    a veces registra y nunca dispara → por eso están los de abajo)
        runCatching {
            val aom = getSystemService(android.app.AppOpsManager::class.java)
            val watcher = object : android.app.AppOpsManager.OnOpActiveChangedListener {
                override fun onOpActiveChanged(
                    op: String, uid: Int, packageName: String, active: Boolean
                ) {
                    mainHandler.post { appOpsEvent(op, packageName, active) }
                }
            }
            aom.startWatchingActive(
                arrayOf(
                    android.app.AppOpsManager.OPSTR_CAMERA,
                    android.app.AppOpsManager.OPSTR_RECORD_AUDIO,
                    android.app.AppOpsManager.OPSTR_FINE_LOCATION,
                    android.app.AppOpsManager.OPSTR_COARSE_LOCATION
                ),
                mainExecutor, watcher
            )
            appOpsWatcher = watcher
            android.util.Log.d("AuroraDbg", "F121 appops: startWatchingActive OK")
        }.onFailure {
            android.util.Log.d(
                "AuroraDbg", "F121 appops: startWatchingActive FAIL ${it.javaClass.simpleName}"
            )
        }
        // 2) Cámara por disponibilidad (se dispara cuando cualquier app abre
        //    la cámara; es el mismo aviso que usa el indicador del sistema)
        runCatching {
            val cm = getSystemService(android.hardware.camera2.CameraManager::class.java)
            val watcher = object : android.hardware.camera2.CameraManager.AvailabilityCallback() {
                override fun onCameraUnavailable(cameraId: String) {
                    mainHandler.post {
                        val first = camBusy.isEmpty()
                        camBusy.add(cameraId)
                        if (first) {
                            if (torchOn) {
                                android.util.Log.d(
                                    "AuroraDbg", "F121 cámara ocupada IGNORADA (nuestra linterna)"
                                )
                            } else {
                                android.util.Log.d("AuroraDbg", "F121 cámara OCUPADA ($cameraId)")
                                privacyFallback.remove("camera")
                                privacyFallback.add("camera")
                                refreshPrivacyBadge()
                            }
                        }
                    }
                }

                override fun onCameraAvailable(cameraId: String) {
                    mainHandler.post {
                        camBusy.remove(cameraId)
                        if (camBusy.isEmpty()) {
                            android.util.Log.d("AuroraDbg", "F121 cámara libre")
                            privacyFallback.remove("camera")
                            refreshPrivacyBadge()
                        }
                    }
                }
            }
            cm.registerAvailabilityCallback(mainExecutor, watcher)
            cameraWatcher = watcher
        }.onFailure {
            android.util.Log.d(
                "AuroraDbg", "F121 cámara: callback FAIL ${it.javaClass.simpleName}"
            )
        }
        // 3) Micrófono por configuración de grabación (OS-level)
        runCatching {
            val aud = getSystemService(android.media.AudioManager::class.java)
            val watcher = object : android.media.AudioManager.AudioRecordingCallback() {
                override fun onRecordingConfigChanged(
                    configs: List<android.media.AudioRecordingConfiguration>
                ) {
                    mainHandler.post {
                        val n = configs.size
                        if (n != recConfigs) {
                            recConfigs = n
                            android.util.Log.d("AuroraDbg", "F121 micrófono configs=$n")
                            if (n > 0) {
                                privacyFallback.remove("mic")
                                privacyFallback.add("mic")
                            } else {
                                privacyFallback.remove("mic")
                            }
                            refreshPrivacyBadge()
                        }
                    }
                }
            }
            aud.registerAudioRecordingCallback(watcher, mainHandler)
            recWatcher = watcher
            // semilla: lo que ya esté grabando al arrancar
            val seed = aud.activeRecordingConfigurations.size
            if (seed > 0 && recConfigs == 0) {
                recConfigs = seed
                privacyFallback.add("mic")
                android.util.Log.d("AuroraDbg", "F121 micrófono activo al arrancar configs=$seed")
                refreshPrivacyBadge()
            }
        }.onFailure {
            android.util.Log.d(
                "AuroraDbg", "F121 mic: callback FAIL ${it.javaClass.simpleName}"
            )
        }
    }

    /** F121 (depuración): sondear `isOpActive` de las apps con permiso —
     *  `--es opcheck1`. Sirve para ver si hay atribución por sondeo. */
    private fun debugOpScan() {
        val aom = getSystemService(android.app.AppOpsManager::class.java)
        val specs = listOf(
            android.app.AppOpsManager.OPSTR_CAMERA to android.Manifest.permission.CAMERA,
            android.app.AppOpsManager.OPSTR_RECORD_AUDIO to android.Manifest.permission.RECORD_AUDIO,
            android.app.AppOpsManager.OPSTR_FINE_LOCATION
                to android.Manifest.permission.ACCESS_FINE_LOCATION
        )
        var escaneadas = 0
        var fallos = 0
        for ((op, perm) in specs) {
            val pkgs = runCatching {
                packageManager.getInstalledPackages(0).filter {
                    it.packageName != packageName &&
                        packageManager.checkPermission(perm, it.packageName) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                }
            }.getOrDefault(emptyList())
            for (p in pkgs) {
                escaneadas++
                val uid = p.applicationInfo?.uid ?: continue
                val activa = runCatching { aom.isOpActive(op, uid, p.packageName) }
                    .onFailure { fallos++ }
                    .getOrDefault(false)
                if (activa) {
                    android.util.Log.d("AuroraDbg", "F121 opcheck ACTIVA $op ${p.packageName}")
                }
            }
        }
        android.util.Log.d(
            "AuroraDbg", "F121 opcheck escaneadas=$escaneadas fallos=$fallos"
        )
    }

    /** F121: desregistra todo y limpia el badge. */
    private fun stopPrivacyWatch() {
        appOpsWatcher?.let { w ->
            runCatching {
                getSystemService(android.app.AppOpsManager::class.java).stopWatchingActive(w)
            }
        }
        appOpsWatcher = null
        cameraWatcher?.let { w ->
            runCatching {
                getSystemService(android.hardware.camera2.CameraManager::class.java)
                    .unregisterAvailabilityCallback(w)
            }
        }
        cameraWatcher = null
        recWatcher?.let { w ->
            runCatching {
                getSystemService(android.media.AudioManager::class.java)
                    .unregisterAudioRecordingCallback(w)
            }
        }
        recWatcher = null
        camBusy.clear()
        recConfigs = 0
        privacyAppOps.clear()
        privacyFallback.clear()
        ringView?.setPrivacyBadge(null)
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
        // F113: en apps de la lista NO se pinta nada (estricto) — ni siquiera
        // el destello del icono: el ring está retirado y no debe reaparecer.
        if (shouldHide(currentForegroundPkg)) return
        val icon = runCatching {
            packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
        }.getOrNull() ?: return
        notifIcon = icon
        // F117: el halo del destello lleva el COLOR de la app (extraído de
        // su icono si no está en la lista de marcas conocidas)
        val pulseColor = appColorFor(pkg)
        if (heatMode) {
            // F122: en modo calor se ahorra el repintado del destello
            android.util.Log.d("AuroraDbg", "F122 destello omitido (modo calor)")
        } else {
            android.util.Log.d(
                "AuroraDbg",
                "F117 pulse pkg=$pkg color=" +
                    (pulseColor?.let { String.format("#%06X", it and 0xFFFFFF) } ?: "tema")
            )
            ringView?.pulseNotification(color = pulseColor)   // F50: destello sutil en el arco
        }
        mainHandler.removeCallbacks(clearNotifRunnable)
        mainHandler.postDelayed(clearNotifRunnable, 4000)
        publish()
    }

    /**
     * F102 — batería de accesorios Bluetooth: destello «Aurufonos · 80%»
     * cuando el sistema avisa de un cambio de nivel **y ahora también al
     * conectar** (ACL_CONNECTED — el destello real que faltaba). Todo local
     * (broadcast del propio sistema); sin BLUETOOTH_CONNECT concedido no se
     * lee nada.
     */
    private fun handleBluetoothIntent(intent: Intent) {
        if (!RingSettings.glanceBt(this)) return
        if (ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.BLUETOOTH_CONNECT
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val action = intent.action ?: return
        val level = intent.getIntExtra(
            "android.bluetooth.device.extra.BATTERY_LEVEL", -1
        )
        val device = intent.getParcelableExtra<android.bluetooth.BluetoothDevice>(
            "android.bluetooth.device.extra.DEVICE"
        )
        when (action) {
            // Cambio de nivel del accesorio (nivel en el propio broadcast)
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                if (level < 0) return
                val name = nameOf(device)
                android.util.Log.d("AuroraDbg", "F102 bt battery: $name $level%")
                flashBt(name, level)
            }
            // Conexión: el accesorio acaba de enchufarse/emparejarse — el
            // broadcast NO trae batería, se intenta leerla del dispositivo
            // (getBatteryLevel no es API pública → reflección con reserva).
            "android.bluetooth.device.action.ACL_CONNECTED" -> {
                val name = nameOf(device)
                val lvl = if (level >= 0) level else batteryOf(device)
                android.util.Log.d("AuroraDbg", "F102 bt connect: $name lvl=$lvl")
                flashBt(name, lvl)
            }
        }
    }

    /** Nombre visible del accesorio (o «Bluetooth» genérico). */
    private fun nameOf(device: android.bluetooth.BluetoothDevice?): String =
        runCatching { device?.name }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: getString(R.string.bt_device_generic)

    /**
     * Batería del accesorio al conectar: `getBatteryLevel()` existe pero no
     * es API pública (no está en android.jar) → se llama por reflección y,
     * si el sistema la bloquea o no la soporta, devuelve -1 (solo nombre).
     */
    private fun batteryOf(device: android.bluetooth.BluetoothDevice?): Int =
        runCatching {
            val m = device?.javaClass?.getMethod("getBatteryLevel")
            (m?.invoke(device) as? Int) ?: -1
        }.getOrDefault(-1)

    /** Destello F102 «Nombre · 80%» (o solo el nombre sin nivel). */
    private fun flashBt(name: String, level: Int) {
        val txt = if (level in 0..100) "$name · $level%" else name
        android.util.Log.d("AuroraDbg", "F102 bt flash: $txt")
        triggerGlance("bt", txt)
    }

    // ---------- F109: pasos del día (sensor TYPE_STEP_COUNTER) ----------

    private var stepListener: android.hardware.SensorEventListener? = null

    /** Pasos de HOY (contador del sensor − base del día, en memoria). */
    @Volatile
    private var stepsToday: Int = 0

    private fun startStepSensor() {
        if (stepListener != null) return
        val sm = runCatching {
            getSystemService(android.hardware.SensorManager::class.java)
        }.getOrNull() as? android.hardware.SensorManager ?: return
        val sensor = sm.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER)
        if (sensor == null) {
            android.util.Log.d("AuroraDbg", "F109 sin sensor de pasos")
            return
        }
        val l = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(event: android.hardware.SensorEvent) {
                stepsToday = RingSettings.applyStepCounter(
                    this@RingOverlayService, event.values[0].toInt()
                )
            }

            override fun onAccuracyChanged(
                sensor: android.hardware.Sensor?, accuracy: Int
            ) {}
        }
        val ok = runCatching {
            sm.registerListener(l, sensor, android.hardware.SensorManager.SENSOR_DELAY_NORMAL)
        }.getOrDefault(false)
        if (ok) {
            stepListener = l
            android.util.Log.d("AuroraDbg", "F109 step sensor registered")
        } else {
            // Sin ACTIVITY_RECOGNITION el registro falla en silencio — se
            // reintenta al conceder el permiso (onSettingsChanged).
            android.util.Log.d("AuroraDbg", "F109 register=false (¿ACTIVITY_RECOGNITION?)")
        }
    }

    private fun stopStepSensor() {
        val l = stepListener ?: return
        stepListener = null
        runCatching {
            val sm = getSystemService(android.hardware.SensorManager::class.java)
                as? android.hardware.SensorManager
            sm?.unregisterListener(l)
        }
    }

    private fun buildStatus() = RingStatus(
        batteryPct = batteryPct,
        charging = charging,
        onWifi = onWifi,
        networkLabel = networkLabel,
        signalLevel = signalLevel,
        musicPlaying = musicPlaying,
        notificationIcon = notifIcon,
        countdownRemainingMs = if (countdownEndAt > SystemClock.uptimeMillis())
            countdownEndAt - SystemClock.uptimeMillis() else 0L,
        downloadIcon = dlIcon,         // F105
        downloadText = dlText,         // F105
    )

    private fun publish() {
        val status = buildStatus()
        // F71: se eliminan los destellos de porcentaje al conectar/desconectar
        // el cargador, al llegar al100%% y con batería baja — el único % es el
        // del modo Porcentaje (F64-F70). El resto de vistazos siguen iguales.
        ringView?.let { it.post { it.update(status) } }
    }

    // ---------- F30: modo vistazo (destellos breves) ----------

    // F78: condición única + nada de vistazos/burbujas mientras está encogido
    private fun glanceAllowedHere(): Boolean =
        windowAttached &&
            !shouldHide(currentForegroundPkg) &&
            ringView?.isAmbientShrunk != true

    private fun triggerGlance(kind: String, text: String, progress: Float = -1f) {
        if (!glanceAllowedHere()) return
        val view = ringView ?: return
        if (view.isGlanceActive()) return
        lastGlanceAt = SystemClock.uptimeMillis()
        android.util.Log.d("AuroraDbg", "F30 glance kind=$kind text=$text p=$progress")
        view.showGlance(kind, text, progress = progress)
    }

    private fun maybeTriggerScheduledGlance() {
        val clockOn = RingSettings.glanceClock(this)
        val weatherOn = RingSettings.glanceWeather(this)
        val stepsOn = RingSettings.glanceSteps(this)      // F109
        val storeOn = RingSettings.glanceStorage(this)    // F110
        // F109/F110: rotación sobre la lista de vistazos ACTIVADOS — si solo
        // hay uno encendido se repite en cada intervalo.
        val activos = buildList {
            if (clockOn) add("clock")
            if (weatherOn) add("weather")
            if (stepsOn) add("steps")
            if (storeOn) add("storage")
        }
        if (activos.isEmpty()) return
        val now = SystemClock.uptimeMillis()
        val baseMs = RingSettings.glanceIntervalMin(this).toLong() * 60_000L
        // F100: ultra ahorro → el vistazo como mínimo cada2 h
        val intervalMs = if (RingSettings.ultraSaverActive(this)) {
            maxOf(baseMs, 120L * 60_000L)
        } else baseMs
        if (now - lastGlanceAt < intervalMs) return
        lastGlanceAt = now // se reintenta en el siguiente intervalo si no toca mostrar
        if (!glanceAllowedHere()) return
        val rot = glanceRotation++
        when (activos[rot % activos.size]) {
            "weather" -> {
                maybeFetchWeather()
                val temp = RingSettings.weatherTemp(this)
                val code = RingSettings.weatherCode(this)
                if (temp.isFinite() && code >= 0) {
                    triggerGlance(WeatherNow.kindForCode(code), "${temp.roundToInt()}°")
                } else showClockGlance(rot)   // sin datos → la hora (como antes)
            }
            "steps" -> showStepsGlance()      // F109
            "storage" -> showStorageGlance()  // F110
            else -> showClockGlance(rot)
        }
    }

    /** Hora (o la próxima alarma alternando) — F30, lógica original. */
    private fun showClockGlance(rot: Int) {
        if (!RingSettings.glanceClock(this)) return
        val alarmAt = nextAlarmMillis()
        val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault())
        if (alarmAt > 0 && rot % 2 == 0) {
            triggerGlance("alarm", hhmm.format(Date(alarmAt)))
        } else {
            triggerGlance("clock", hhmm.format(Date(System.currentTimeMillis())))
        }
    }

    /** F109: pasos de hoy sobre la meta (F112 configurable) + arco de progreso. */
    private fun showStepsGlance() {
        if (!RingSettings.glanceSteps(this)) return
        val steps = stepsToday
        val goal = RingSettings.stepsGoal(this)
        // Locale de la APP (no el del sistema): la app puede estar en español
        // con el sistema en inglés — el separador debe coincidir con la UI.
        val loc = resources.configuration.locales[0]
        val txt = String.format(loc, "%,d/%,d", steps, goal)
        triggerGlance("steps", txt, steps.toFloat() / goal)
    }

    /** F110: % libre de almacenamiento + % de RAM libre. */
    private fun showStorageGlance() {
        if (!RingSettings.glanceStorage(this)) return
        val free = storageFreePct()
        val ram = ramFreePct()
        if (free < 0 || ram < 0) return
        triggerGlance("storage", "$free% · RAM $ram%")
    }

    /** % de espacio libre en /data (StatFs — sin permisos). */
    private fun storageFreePct(): Int = runCatching {
        val st = android.os.StatFs(android.os.Environment.getDataDirectory().path)
        ((st.freeBytes.toDouble() * 100.0) / st.totalBytes.toDouble()).roundToInt()
    }.getOrDefault(-1)

    /** % de RAM libre (ActivityManager.MemoryInfo — sin permisos). */
    private fun ramFreePct(): Int = runCatching {
        val mi = android.app.ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager)
            .getMemoryInfo(mi)
        ((mi.availMem.toDouble() * 100.0) / mi.totalMem.toDouble()).roundToInt()
    }.getOrDefault(-1)

    /** Próxima alarma vía broadcast pegajoso NEXT_ALARM (literales: sin constantes ocultas). */
    private fun nextAlarmMillis(): Long = runCatching {
        val intent = registerReceiver(null, IntentFilter("android.app.action.NEXT_ALARM"))
        intent?.getLongExtra("alarm_time", 0L) ?: 0L
    }.getOrDefault(0L)

    private fun maybeFetchWeather() {
        if (!RingSettings.glanceWeather(this)) return
        val stale = SystemClock.uptimeMillis() - RingSettings.weatherFetchedAt(this) > 50 * 60_000L ||
            RingSettings.weatherCode(this) < 0
        if (!stale) return
        val loc = WeatherNow.lastLocation(this) ?: return
        WeatherNow.fetch(loc.first, loc.second) { temp, code ->
            RingSettings.setWeatherCache(this, temp, code, SystemClock.uptimeMillis())
        }
    }

    /** F107f/g: popup para elegir el tiempo (burbuja ⏱) — informa si ya hay
     *  cuenta atrás en marcha y lo que queda, para ofrecer «Añadir». */
    private fun openTimerPopup() {
        val now = SystemClock.uptimeMillis()
        val running = countdownEndAt > now
        val remaining = (countdownEndAt - now).coerceAtLeast(0L)
        runCatching {
            startActivity(
                Intent(this, TimerPopupActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(TimerPopupActivity.EXTRA_RUNNING, running)
                    .putExtra(TimerPopupActivity.EXTRA_REMAINING, remaining)
            )
        }
    }

    private fun startCountdown(minutes: Int) {
        countdownEndAt = SystemClock.uptimeMillis() + minutes * 60_000L
        mainHandler.removeCallbacks(countdownRunnable)
        mainHandler.post(countdownRunnable)
        publish()
    }

    /**
     * F107 — Suma minutos a la cuenta atrás en marcha (chips +1/+5/+10 del
     * ring). Si no hay ninguna, la inicia con esos minutos. A diferencia de
     * [startCountdown] NO reinicia: sigue contando desde lo que queda.
     */
    private fun addCountdownMinutes(minutes: Int) {
        val now = SystemClock.uptimeMillis()
        if (countdownEndAt <= now) {
            startCountdown(minutes)
            return
        }
        countdownEndAt += minutes * 60_000L
        mainHandler.removeCallbacks(countdownRunnable)
        mainHandler.post(countdownRunnable)
        publish()
    }

    // ---------- Notificación del servicio en primer plano ----------

    private fun buildNotification(text: String) = run {
        val manager = getSystemService(NotificationManager::class.java)
        // R2 (Lote C): los canales ya creados NO actualizan la insignia, así
        // que se migra a un canal nuevo (con la insignia apagada) y se retira
        // el antiguo. Solo se crea/borra cuando hace falta.
        runCatching { manager.deleteNotificationChannel("aurora_ring_service") }
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)   // R2 (Lote C): sin insignia para la app
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ring)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            // R2 (Lote C): la notificación del servicio es lo más discreta
            // posible — sin insignia, sin prioridad, invisible en la pantalla
            // de bloqueo y clasificada como servicio (nunca duplica ni avisa).
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(android.app.Notification.CATEGORY_SERVICE)
            .setVisibility(android.app.Notification.VISIBILITY_SECRET)
            .build()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        // R2 (Lote C): id de canal migrado (el anterior no actualizaba la
        // insignia); el viejo se borra en buildNotification().
        private const val CHANNEL_ID = "aurora_ring_service2"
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
