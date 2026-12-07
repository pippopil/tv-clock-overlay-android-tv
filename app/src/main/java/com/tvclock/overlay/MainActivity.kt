package com.tvclock.overlay

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = PrefsManager(this)

        val switchOverlay = findViewById<Switch>(R.id.switch_overlay)
        val switchAutostart = findViewById<Switch>(R.id.switch_autostart)
        val switch24h = findViewById<Switch>(R.id.switch_24h)
        val seekClockSize = findViewById<SeekBar>(R.id.seek_clock_size)
        val labelClockSize = findViewById<TextView>(R.id.tv_clock_size_value)
        val seekDonutSize = findViewById<SeekBar>(R.id.seek_donut_size)
        val labelDonutSize = findViewById<TextView>(R.id.tv_donut_size_value)
        val seekCornerRadius = findViewById<SeekBar>(R.id.seek_corner_radius)
        val labelCornerRadius = findViewById<TextView>(R.id.tv_corner_radius_value)
        val editTimerMinutes = findViewById<EditText>(R.id.et_timer_minutes)
        val editTitle = findViewById<EditText>(R.id.et_alert_title)

        switchOverlay.isChecked = prefs.overlayEnabled
        switchAutostart.isChecked = prefs.autostartOnBoot
        switch24h.isChecked = prefs.use24Hour

        seekClockSize.progress = (prefs.fontSizeSp - 18).coerceIn(0, 30)
        labelClockSize.text = "${prefs.fontSizeSp} sp"
        seekClockSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val sp = 18 + progress
                prefs.fontSizeSp = sp
                labelClockSize.text = "$sp sp"
                if (fromUser) refreshOverlayService()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        seekDonutSize.progress = (prefs.donutSizeDp - 24).coerceIn(0, 48)
        labelDonutSize.text = "${prefs.donutSizeDp} dp"
        seekDonutSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val dp = 24 + progress
                prefs.donutSizeDp = dp
                labelDonutSize.text = "$dp dp"
                if (fromUser) refreshOverlayService()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        seekCornerRadius.progress = prefs.cornerRadiusDp.coerceIn(0, 28)
        labelCornerRadius.text = "Скругление углов: ${prefs.cornerRadiusDp} dp"
        seekCornerRadius.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val dp = progress.coerceIn(0, 28)
                prefs.cornerRadiusDp = dp
                labelCornerRadius.text = "Скругление углов: $dp dp"
                if (fromUser) refreshOverlayService()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        switchOverlay.setOnCheckedChangeListener { _, checked ->
            prefs.overlayEnabled = checked
            refreshOverlayService()
        }
        switchAutostart.setOnCheckedChangeListener { _, checked ->
            prefs.autostartOnBoot = checked
        }
        switch24h.setOnCheckedChangeListener { _, checked ->
            prefs.use24Hour = checked
            refreshOverlayService()
        }

        findViewById<Button>(R.id.btn_grant_overlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                startOverlayService()
            }
        }

        findViewById<Button>(R.id.btn_grant_accessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btn_add_timer).setOnClickListener {
            val mins = editTimerMinutes.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 5
            val title = editTitle.text.toString().ifBlank { "Таймер ($mins мин)" }
            val list = prefs.getAlerts()
            list.add(
                TvAlert(
                    id = UUID.randomUUID().toString(),
                    type = "timer",
                    title = title,
                    enabled = true,
                    durationSec = mins * 60,
                    remainingSec = mins * 60
                )
            )
            prefs.saveAlerts(list)
            startOverlayService()
        }

        findViewById<Button>(R.id.btn_test_donut).setOnClickListener {
            val intent = Intent(this, OverlayClockService::class.java).apply {
                action = OverlayClockService.ACTION_TEST_ALERT
            }
            ContextCompat.startForegroundService(this, intent)
        }

        if (Settings.canDrawOverlays(this) && prefs.overlayEnabled) {
            startOverlayService()
        }
    }

    private fun startOverlayService() {
        val intent = Intent(this, OverlayClockService::class.java)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun refreshOverlayService() {
        val intent = Intent(this, OverlayClockService::class.java).apply {
            action = OverlayClockService.ACTION_REFRESH
        }
        ContextCompat.startForegroundService(this, intent)
    }
}
