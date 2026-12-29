package com.study.stopwatch

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

class MainActivity : AppCompatActivity() {

    private lateinit var tvTimer: TextView
    private lateinit var tvDailyTotal: TextView
    private lateinit var tvStatus: TextView
    private lateinit var btnStartPause: MaterialButton
    private lateinit var btnReset: MaterialButton
    private lateinit var btnToggleOverlay: MaterialButton
    private lateinit var cardPermission: MaterialCardView
    private lateinit var btnGrantPermission: MaterialButton

    private val handler = Handler(Looper.getMainLooper())
    private val stateListener: () -> Unit = {
        runOnUiThread {
            updateUi()
            restartTicker()
        }
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            updateTimerText()
            if (StopwatchState.isRunning) {
                handler.postDelayed(this, 250L)
            }
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            // Start overlay regardless; notification permission only affects status bar visibility
            startOverlayService()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StopwatchState.init(this)
        setContentView(R.layout.activity_main)

        tvTimer = findViewById(R.id.tv_timer)
        tvDailyTotal = findViewById(R.id.tv_daily_total)
        tvStatus = findViewById(R.id.tv_status)
        btnStartPause = findViewById(R.id.btn_start_pause)
        btnReset = findViewById(R.id.btn_reset)
        btnToggleOverlay = findViewById(R.id.btn_toggle_overlay)
        cardPermission = findViewById(R.id.card_permission)
        btnGrantPermission = findViewById(R.id.btn_grant_permission)

        btnStartPause.setOnClickListener {
            StopwatchState.toggle()
        }

        btnReset.setOnClickListener {
            StopwatchState.reset()
        }

        btnToggleOverlay.setOnClickListener {
            if (StopwatchState.isOverlayShowing) {
                stopOverlayService()
            } else {
                requestOverlayAndStart()
            }
        }

        btnGrantPermission.setOnClickListener {
            openOverlayPermissionSettings()
        }
    }

    override fun onStart() {
        super.onStart()
        StopwatchState.addListener(stateListener)
        updateUi()
        restartTicker()
    }

    override fun onStop() {
        super.onStop()
        StopwatchState.removeListener(stateListener)
        handler.removeCallbacks(tickRunnable)
    }

    private fun requestOverlayAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.grant_overlay_toast, Toast.LENGTH_LONG).show()
            openOverlayPermissionSettings()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }

        startOverlayService()
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun startOverlayService() {
        val intent = Intent(this, FloatingStopwatchService::class.java).apply {
            action = FloatingStopwatchService.ACTION_SHOW
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopOverlayService() {
        val intent = Intent(this, FloatingStopwatchService::class.java).apply {
            action = FloatingStopwatchService.ACTION_STOP
        }
        startService(intent)
    }

    private fun restartTicker() {
        handler.removeCallbacks(tickRunnable)
        if (StopwatchState.isRunning) {
            handler.post(tickRunnable)
        }
    }

    private fun updateTimerText() {
        tvTimer.text = StopwatchState.formatFull(StopwatchState.getElapsedMs())
        tvDailyTotal.text = getString(
            R.string.daily_total_format,
            StopwatchState.formatDailySummary(StopwatchState.getDailyTotalMs())
        )
    }

    private fun updateUi() {
        updateTimerText()

        val hasOverlayPermission = Settings.canDrawOverlays(this)
        cardPermission.visibility = if (hasOverlayPermission) View.GONE else View.VISIBLE

        if (StopwatchState.isRunning) {
            btnStartPause.setText(R.string.pause)
            btnStartPause.setIconResource(R.drawable.ic_pause)
            btnStartPause.setBackgroundColor(ContextCompat.getColor(this, R.color.accent_amber))
            tvStatus.setText(R.string.status_running)
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_emerald))
        } else {
            btnStartPause.setText(R.string.start)
            btnStartPause.setIconResource(R.drawable.ic_play)
            btnStartPause.setBackgroundColor(ContextCompat.getColor(this, R.color.accent_indigo))
            tvStatus.setText(R.string.status_paused)
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }

        if (StopwatchState.isOverlayShowing) {
            btnToggleOverlay.setText(R.string.hide_floating)
            btnToggleOverlay.setIconResource(R.drawable.ic_close)
        } else {
            btnToggleOverlay.setText(R.string.show_floating)
            btnToggleOverlay.setIconResource(R.drawable.ic_layers)
        }
    }
}
