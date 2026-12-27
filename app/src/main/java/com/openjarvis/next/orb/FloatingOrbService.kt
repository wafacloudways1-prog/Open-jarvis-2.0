package com.openjarvis.next.orb

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.openjarvis.next.JarvisApplication
import com.openjarvis.next.MainActivity
import com.openjarvis.next.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Foreground service hosting the draggable electric-blue holographic AI orb overlay.
 *
 * Interactions:
 * - Tap orb: toggle floating quick command panel (mic, open app, pause mic, emergency stop, hide)
 * - Hold orb (~480ms): immediately trigger voice input (respects microphone pause & permission)
 * - Drag orb: move anywhere on screen, snaps to nearest horizontal edge if enabled
 *
 * Android honesty note: This service never secretly records audio; the foreground notification
 * and orb badge visibly indicate microphone status and offer instant Pause / Stop controls.
 */
class FloatingOrbService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var windowManager: WindowManager
    private var orbView: HolographicOrbView? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var panelView: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var panelStatusText: TextView? = null
    private var panelPauseBtn: Button? = null
    private var snapToEdge = true
    private var currentOrbSizePx = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForegroundWithType()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        JarvisRuntimeState.setOrbRunning(true)
        setupOrbOverlay()
        observeState()

        val app = application as JarvisApplication
        scope.launch {
            app.repository.logEvent("SYSTEM", "Floating holographic orb started", status = "OK")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as JarvisApplication
        when (intent?.action) {
            ACTION_STOP_ORB -> {
                scope.launch {
                    app.repository.logEvent("SYSTEM", "Floating orb hidden by user", status = "INFO")
                }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_EMERGENCY_STOP -> {
                app.agent.emergencyStop("Orb Emergency Stop")
                updateNotification()
            }
            ACTION_TOGGLE_PAUSE_MIC -> {
                scope.launch {
                    app.settingsStore.update { it.copy(micPaused = !it.micPaused) }
                }
            }
            ACTION_START_LISTENING -> {
                app.voiceEngine.startSingleListen()
            }
        }
        return START_STICKY
    }

    private fun startForegroundWithType() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hasMic = (application as JarvisApplication).permissionManager.hasMicrophone()
            val fgsType = if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            runCatching {
                startForeground(NOTIFICATION_ID, notification, fgsType)
            }.onFailure {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.orb_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.orb_channel_description)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getBroadcast(
            this, 1,
            Intent(this, OrbActionReceiver::class.java).setAction(ACTION_EMERGENCY_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseIntent = PendingIntent.getBroadcast(
            this, 2,
            Intent(this, OrbActionReceiver::class.java).setAction(ACTION_TOGGLE_PAUSE_MIC),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hideIntent = PendingIntent.getBroadcast(
            this, 3,
            Intent(this, OrbActionReceiver::class.java).setAction(ACTION_STOP_ORB),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stateLabel = JarvisRuntimeState.orbState.value.label
        val micLabel = if (JarvisRuntimeState.micActive.value) "Mic Active" else "Mic Idle"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("OPEN JARVIS 2.0 • $stateLabel")
            .setContentText("$micLabel • Tap to open command dashboard")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Pause Mic", pauseIntent)
            .addAction(0, "STOP", stopIntent)
            .addAction(0, "Hide", hideIntent)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupOrbOverlay() {
        val app = application as JarvisApplication
        currentOrbSizePx = dpToPx(66f)
        val view = HolographicOrbView(this)
        orbView = view

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            currentOrbSizePx,
            currentOrbSizePx,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dpToPx(16f)
            y = dpToPx(240f)
        }
        orbParams = params

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            if (!moved) {
                longPressTriggered = true
                hapticTick()
                removeQuickPanel()
                app.voiceEngine.startSingleListen()
            }
        }

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    longPressTriggered = false
                    handler.postDelayed(longPressRunnable, 480L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) {
                        moved = true
                        handler.removeCallbacks(longPressRunnable)
                        removeQuickPanel()
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { windowManager.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (!moved && !longPressTriggered) {
                        toggleQuickPanel()
                    } else if (moved) {
                        if (snapToEdge) {
                            animateSnapToEdge(view, params)
                        } else {
                            scope.launch { app.settingsStore.saveOrbPosition(params.x, params.y) }
                        }
                    }
                    true
                }
                else -> false
            }
        }

        runCatching { windowManager.addView(view, params) }
    }

    private fun animateSnapToEdge(view: View, params: WindowManager.LayoutParams) {
        val app = application as JarvisApplication
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val margin = dpToPx(8f)
        val targetX = if (params.x + currentOrbSizePx / 2 < screenWidth / 2) {
            margin
        } else {
            screenWidth - currentOrbSizePx - margin
        }

        ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 190L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            start()
        }
        scope.launch { app.settingsStore.saveOrbPosition(targetX, params.y) }
    }

    private fun toggleQuickPanel() {
        if (panelView != null) {
            removeQuickPanel()
        } else {
            showQuickPanel()
        }
    }

    private fun showQuickPanel() {
        val app = application as JarvisApplication
        val orbP = orbParams ?: return
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(14f), dpToPx(12f), dpToPx(14f), dpToPx(12f))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE071226"))
                cornerRadius = dpToPx(18f).toFloat()
                setStroke(dpToPx(1.5f), Color.parseColor("#AA00E5FF"))
            }
        }

        val title = TextView(this).apply {
            text = "OPEN JARVIS 2.0"
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            paint.isFakeBoldText = true
        }
        container.addView(title)

        val statusTv = TextView(this).apply {
            text = JarvisRuntimeState.statusMessage.value
            setTextColor(Color.parseColor("#CFE6FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dpToPx(4f), 0, dpToPx(8f))
        }
        panelStatusText = statusTv
        container.addView(statusTv)

        fun makeBtn(label: String, bgHex: String, textHex: String = "#EBF4FF", onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(Color.parseColor(textHex))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(bgHex))
                    cornerRadius = dpToPx(10f).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dpToPx(38f)
                ).apply { bottomMargin = dpToPx(6f) }
                setOnClickListener { onClick() }
            }
        }

        container.addView(makeBtn("Speak Command", "#0066EE") {
            removeQuickPanel()
            app.voiceEngine.startSingleListen()
        })
        container.addView(makeBtn("Open Command Panel", "#122B54") {
            removeQuickPanel()
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        })
        val pauseBtn = makeBtn("Pause Mic", "#1B2C47") {
            scope.launch {
                app.settingsStore.update { it.copy(micPaused = !it.micPaused) }
            }
        }
        panelPauseBtn = pauseBtn
        container.addView(pauseBtn)

        container.addView(makeBtn("EMERGENCY STOP", "#B8143A") {
            app.agent.emergencyStop("Quick Panel Stop")
            removeQuickPanel()
        })

        container.addView(makeBtn("Hide Orb", "#101B2E", "#9CB4D4") {
            removeQuickPanel()
            stopSelf()
        })

        val params = WindowManager.LayoutParams(
            dpToPx(208f),
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val screenW = resources.displayMetrics.widthPixels
            x = if (orbP.x < screenW / 2) {
                (orbP.x + currentOrbSizePx + dpToPx(8f)).coerceAtMost(screenW - dpToPx(220f))
            } else {
                (orbP.x - dpToPx(216f)).coerceAtLeast(dpToPx(8f))
            }
            y = orbP.y.coerceAtLeast(dpToPx(64f))
        }
        panelView = container
        panelParams = params
        runCatching { windowManager.addView(container, params) }
    }

    private fun removeQuickPanel() {
        panelView?.let { runCatching { windowManager.removeView(it) } }
        panelView = null
        panelParams = null
        panelStatusText = null
        panelPauseBtn = null
    }

    private fun observeState() {
        val app = application as JarvisApplication

        scope.launch {
            app.settingsStore.settingsFlow.collectLatest { s ->
                snapToEdge = s.orbSnapToEdge
                val newSize = dpToPx(s.orbSizeDp)
                if (newSize != currentOrbSizePx && orbView != null && orbParams != null) {
                    currentOrbSizePx = newSize
                    orbParams!!.width = newSize
                    orbParams!!.height = newSize
                    runCatching { windowManager.updateViewLayout(orbView, orbParams) }
                }
                orbView?.alpha = s.orbOpacity
                orbView?.glowIntensity = s.orbGlowIntensity
                panelPauseBtn?.text = if (s.micPaused) "Resume Mic" else "Pause Mic"
                if (s.micPaused && JarvisRuntimeState.orbState.value == OrbState.IDLE) {
                    JarvisRuntimeState.setOrbState(OrbState.PAUSED, "Mic Paused")
                } else if (!s.micPaused && JarvisRuntimeState.orbState.value == OrbState.PAUSED) {
                    JarvisRuntimeState.setOrbState(OrbState.IDLE, "Ready")
                }
            }
        }
        scope.launch {
            JarvisRuntimeState.orbState.collectLatest { st ->
                orbView?.orbState = st
                updateNotification()
            }
        }
        scope.launch {
            JarvisRuntimeState.micActive.collectLatest { active ->
                orbView?.micActive = active
                updateNotification()
            }
        }
        scope.launch {
            JarvisRuntimeState.audioLevel.collectLatest { level ->
                orbView?.audioLevel = level
            }
        }
        scope.launch {
            JarvisRuntimeState.statusMessage.collectLatest { msg ->
                panelStatusText?.text = msg
            }
        }
    }

    private fun hapticTick() {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(35)
        }
    }

    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        removeQuickPanel()
        orbView?.let { runCatching { windowManager.removeView(it) } }
        orbView = null
        JarvisRuntimeState.setOrbRunning(false)
        scope.cancel()
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_orb_channel"
        private const val NOTIFICATION_ID = 2001

        const val ACTION_STOP_ORB = "com.openjarvis.next.ACTION_STOP_ORB"
        const val ACTION_EMERGENCY_STOP = "com.openjarvis.next.ACTION_EMERGENCY_STOP"
        const val ACTION_TOGGLE_PAUSE_MIC = "com.openjarvis.next.ACTION_TOGGLE_PAUSE_MIC"
        const val ACTION_START_LISTENING = "com.openjarvis.next.ACTION_START_LISTENING"

        fun start(context: Context) {
            val intent = Intent(context, FloatingOrbService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingOrbService::class.java).apply {
                action = ACTION_STOP_ORB
            }
            context.startService(intent)
        }
    }
}
