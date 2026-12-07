package com.tvclock.overlay

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OverlayClockService : Service() {

    companion object {
        const val ACTION_REFRESH = "com.tvclock.overlay.ACTION_REFRESH"
        const val ACTION_DISMISS_ALERT = "com.tvclock.overlay.ACTION_DISMISS_ALERT"
        const val ACTION_TEST_ALERT = "com.tvclock.overlay.ACTION_TEST_ALERT"
        private const val CHANNEL_ID = "tv_clock_overlay_channel"
        private const val NOTIF_ID = 1001

        @Volatile
        var isAlertActive: Boolean = false
            private set

        @Volatile
        var instance: OverlayClockService? = null
            private set
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: PrefsManager
    private var overlayView: View? = null
    private var clockText: TextView? = null
    private var dateText: TextView? = null
    private var donutBadge: LinearLayout? = null
    private var donutImage: ImageView? = null
    private var alertLabel: TextView? = null
    private var timerContainer: LinearLayout? = null
    private var timerRemainingText: TextView? = null
    private var timerProgressBar: ProgressBar? = null
    private var pulseAnimator: ObjectAnimator? = null

    private val handler = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            updateClockAndAlerts()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = PrefsManager(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForeground(NOTIF_ID, buildSilentNotification())
        attachOverlayIfPermitted()
        handler.post(tickRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REFRESH -> {
                applyAppearanceSettings()
                updateClockAndAlerts()
            }
            ACTION_DISMISS_ALERT -> dismissActiveVisualAlerts()
            ACTION_TEST_ALERT -> showVisualAlert("Тест напоминания")
        }
        return START_STICKY
    }

    private fun attachOverlayIfPermitted() {
        if (!Settings.canDrawOverlays(this) || overlayView != null) return

        val view = LayoutInflater.from(this).inflate(R.layout.overlay_clock, null)
        clockText = view.findViewById(R.id.tv_overlay_clock)
        dateText = view.findViewById(R.id.tv_overlay_date)
        donutBadge = view.findViewById(R.id.donut_alert_container)
        donutImage = view.findViewById(R.id.iv_homer_donut)
        alertLabel = view.findViewById(R.id.tv_alert_label)
        timerContainer = view.findViewById(R.id.timer_progress_container)
        timerRemainingText = view.findViewById(R.id.tv_timer_remaining)
        timerProgressBar = view.findViewById(R.id.pb_timer_progress)

        // КЛЮЧЕВЫЕ ФЛАГИ: оверлей никогда не получает фокус пульта и не блокирует касания/клики
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = prefs.edgePaddingPx
            y = prefs.edgePaddingPx
        }

        overlayView = view
        windowManager.addView(view, params)
        applyAppearanceSettings()
    }

    private fun applyAppearanceSettings() {
        val view = overlayView ?: return
        val enabled = prefs.overlayEnabled
        view.visibility = if (enabled) View.VISIBLE else View.GONE
        view.alpha = prefs.opacityPercent / 100f
        clockText?.textSize = prefs.fontSizeSp.toFloat()
        dateText?.visibility = if (prefs.showDate) View.VISIBLE else View.GONE

        val density = resources.displayMetrics.density
        val donutPx = (prefs.donutSizeDp * density).toInt()
        donutImage?.layoutParams = donutImage?.layoutParams?.apply {
            width = donutPx
            height = donutPx
        }

        val bgDrawable = (view.background?.mutate() as? GradientDrawable) ?: GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#CC0B0E14"))
            setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#33FFFFFF"))
        }
        bgDrawable.cornerRadius = prefs.cornerRadiusDp * density
        view.background = bgDrawable

        val lp = view.layoutParams as? WindowManager.LayoutParams ?: return
        lp.x = prefs.edgePaddingPx
        lp.y = prefs.edgePaddingPx
        windowManager.updateViewLayout(view, lp)
    }

    private fun updateClockAndAlerts() {
        val now = Date()
        val pattern = when {
            prefs.use24Hour && prefs.showSeconds -> "HH:mm:ss"
            prefs.use24Hour && !prefs.showSeconds -> "HH:mm"
            !prefs.use24Hour && prefs.showSeconds -> "hh:mm:ss a"
            else -> "hh:mm a"
        }
        clockText?.text = SimpleDateFormat(pattern, Locale("ru")).format(now)
        dateText?.text = SimpleDateFormat("EE, d MMM", Locale("ru")).format(now)

        // Тихая проверка таймеров, будильников и напоминаний (без звука!)
        val newlyFiredTitle = prefs.tickAlerts(now)
        if (newlyFiredTitle != null) {
            showVisualAlert(newlyFiredTitle)
        } else if (!prefs.hasAnyTriggeredAlert() && isAlertActive) {
            hideVisualAlert()
        }

        // Обновление визуального прогресс-бара ближайшего активного таймера
        val activeTimer = prefs.getNearestRunningTimer()
        if (activeTimer != null) {
            timerContainer?.visibility = View.VISIBLE
            val mins = activeTimer.remainingSec / 60
            val secs = activeTimer.remainingSec % 60
            timerRemainingText?.text = String.format(Locale.US, "%02d:%02d", mins, secs)
            val pct = ((activeTimer.remainingSec * 100f) / activeTimer.durationSec.coerceAtLeast(1)).toInt()
            timerProgressBar?.progress = pct.coerceIn(0, 100)
        } else {
            timerContainer?.visibility = View.GONE
        }
    }

    fun showVisualAlert(title: String) {
        isAlertActive = true
        donutBadge?.visibility = View.VISIBLE
        alertLabel?.text = title
        if (pulseAnimator == null && donutImage != null) {
            pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
                donutImage,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.12f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.12f, 1f)
            ).apply {
                duration = 1400L
                repeatCount = ObjectAnimator.INFINITE
                start()
            }
        }
    }

    fun dismissActiveVisualAlerts() {
        prefs.dismissTriggeredAlerts()
        hideVisualAlert()
    }

    private fun hideVisualAlert() {
        isAlertActive = false
        pulseAnimator?.cancel()
        pulseAnimator = null
        donutBadge?.visibility = View.GONE
    }

    private fun buildSilentNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Часы поверх приложений",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                setSound(null, null)
                enableVibration(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("TV Часы активны")
            .setContentText("Отображение времени в правом верхнем углу")
            .setSmallIcon(R.drawable.ic_homer_donut)
            .setSilent(true)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tickRunnable)
        pulseAnimator?.cancel()
        overlayView?.let { windowManager.removeView(it) }
        overlayView = null
        instance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
