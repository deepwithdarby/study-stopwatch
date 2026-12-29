package com.study.stopwatch

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class FloatingStopwatchService : Service() {

    companion object {
        const val ACTION_SHOW = "com.study.stopwatch.ACTION_SHOW"
        const val ACTION_TOGGLE = "com.study.stopwatch.ACTION_TOGGLE"
        const val ACTION_STOP = "com.study.stopwatch.ACTION_STOP"

        private const val CHANNEL_ID = "floating_stopwatch_channel"
        private const val NOTIFICATION_ID = 1001
    }

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var tvTimer: TextView? = null
    private var btnToggle: ImageButton? = null

    private val handler = Handler(Looper.getMainLooper())
    private val stateListener: () -> Unit = {
        handler.post {
            updateOverlayUi()
            updateNotification()
        }
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            updateOverlayUi()
            if (StopwatchState.isRunning) {
                handler.postDelayed(this, 250L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        StopwatchState.init(this)
        createNotificationChannel()
        StopwatchState.addListener(stateListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                StopwatchState.toggle()
                startForegroundWithType(buildNotification())
                restartTicker()
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundWithType(buildNotification())
        showOverlayIfNeeded()
        updateOverlayUi()
        restartTicker()
        return START_STICKY
    }

    private fun startForegroundWithType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun showOverlayIfNeeded() {
        if (overlayView != null) return

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = LayoutInflater.from(this).inflate(R.layout.layout_floating_stopwatch, null)
        overlayView = view
        tvTimer = view.findViewById(R.id.tv_floating_time)
        btnToggle = view.findViewById(R.id.btn_floating_toggle)
        val btnClose = view.findViewById<ImageButton>(R.id.btn_floating_close)

        val overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 220
        }
        layoutParams = params

        btnToggle?.setOnClickListener {
            StopwatchState.toggle()
            restartTicker()
        }

        btnClose.setOnClickListener {
            stopSelf()
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false

        val dragListener = View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchStartX
                    val dy = event.rawY - touchStartY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        params.x = (initialX + dx.toInt()).coerceAtLeast(0)
                        params.y = (initialY + dy.toInt()).coerceAtLeast(0)
                        try {
                            windowManager?.updateViewLayout(view, params)
                        } catch (_: IllegalArgumentException) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        startActivity(openIntent)
                    }
                    true
                }
                else -> false
            }
        }

        view.setOnTouchListener(dragListener)
        tvTimer?.setOnTouchListener(dragListener)

        try {
            windowManager?.addView(view, params)
            StopwatchState.setOverlayVisible(true)
        } catch (_: Exception) {
            overlayView = null
            StopwatchState.setOverlayVisible(false)
            stopSelf()
        }
    }

    private fun restartTicker() {
        handler.removeCallbacks(tickRunnable)
        if (StopwatchState.isRunning) {
            handler.post(tickRunnable)
        }
    }

    private fun updateOverlayUi() {
        tvTimer?.text = StopwatchState.formatCompact(StopwatchState.getElapsedMs())
        val iconRes = if (StopwatchState.isRunning) R.drawable.ic_pause else R.drawable.ic_play
        btnToggle?.setImageResource(iconRes)
        btnToggle?.contentDescription = getString(
            if (StopwatchState.isRunning) R.string.pause else R.string.start
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, FloatingStopwatchService::class.java).apply {
            action = ACTION_TOGGLE
        }
        val togglePending = PendingIntent.getService(
            this,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingStopwatchService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (StopwatchState.isRunning) {
            getString(R.string.notification_running)
        } else {
            getString(R.string.notification_paused)
        }
        val toggleLabel = getString(
            if (StopwatchState.isRunning) R.string.pause else R.string.start
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(statusText)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                if (StopwatchState.isRunning) R.drawable.ic_pause else R.drawable.ic_play,
                toggleLabel,
                togglePending
            )
            .addAction(R.drawable.ic_close, getString(R.string.hide_overlay_short), stopPending)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        StopwatchState.removeListener(stateListener)
        overlayView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        StopwatchState.setOverlayVisible(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
