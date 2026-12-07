package com.tvclock.overlay

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TvAlert(
    val id: String,
    val type: String, // "timer" | "alarm" | "reminder"
    val title: String,
    var enabled: Boolean,
    val durationSec: Int = 0,
    var remainingSec: Int = 0,
    val targetHHMM: String = "",
    val repeatDaily: Boolean = false,
    var triggered: Boolean = false,
    var lastMinuteKey: String = ""
)

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("tv_clock_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    var overlayEnabled: Boolean
        get() = prefs.getBoolean("overlay_enabled", true)
        set(value) = prefs.edit().putBoolean("overlay_enabled", value).apply()

    var autostartOnBoot: Boolean
        get() = prefs.getBoolean("autostart_boot", true)
        set(value) = prefs.edit().putBoolean("autostart_boot", value).apply()

    var use24Hour: Boolean
        get() = prefs.getBoolean("use_24h", true)
        set(value) = prefs.edit().putBoolean("use_24h", value).apply()

    var showSeconds: Boolean
        get() = prefs.getBoolean("show_seconds", false)
        set(value) = prefs.edit().putBoolean("show_seconds", value).apply()

    var showDate: Boolean
        get() = prefs.getBoolean("show_date", true)
        set(value) = prefs.edit().putBoolean("show_date", value).apply()

    var opacityPercent: Int
        get() = prefs.getInt("opacity_pct", 85)
        set(value) = prefs.edit().putInt("opacity_pct", value.coerceIn(40, 100)).apply()

    var fontSizeSp: Int
        get() = prefs.getInt("font_size_sp", 28)
        set(value) = prefs.edit().putInt("font_size_sp", value.coerceIn(18, 48)).apply()

    var donutSizeDp: Int
        get() = prefs.getInt("donut_size_dp", 40)
        set(value) = prefs.edit().putInt("donut_size_dp", value.coerceIn(24, 72)).apply()

    var cornerRadiusDp: Int
        get() = prefs.getInt("corner_radius_dp", 12)
        set(value) = prefs.edit().putInt("corner_radius_dp", value.coerceIn(0, 28)).apply()

    var edgePaddingPx: Int
        get() = prefs.getInt("edge_padding_px", 28)
        set(value) = prefs.edit().putInt("edge_padding_px", value).apply()

    fun getAlerts(): MutableList<TvAlert> {
        val raw = prefs.getString("alerts_json", null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<TvAlert>>() {}.type
        return gson.fromJson(raw, type) ?: mutableListOf()
    }

    fun saveAlerts(list: List<TvAlert>) {
        prefs.edit().putString("alerts_json", gson.toJson(list)).apply()
    }

    fun tickAlerts(now: Date): String? {
        val list = getAlerts()
        if (list.isEmpty()) return null
        val hhmm = SimpleDateFormat("HH:mm", Locale.US).format(now)
        val minuteKey = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(now)
        var newlyFiredTitle: String? = null
        var changed = false

        for (item in list) {
            if (!item.enabled) continue
            if (item.type == "timer" && !item.triggered && item.remainingSec > 0) {
                item.remainingSec -= 1
                changed = true
                if (item.remainingSec <= 0) {
                    item.triggered = true
                    newlyFiredTitle = item.title
                }
            } else if ((item.type == "alarm" || item.type == "reminder") &&
                item.targetHHMM == hhmm &&
                item.lastMinuteKey != minuteKey &&
                !item.triggered
            ) {
                item.triggered = true
                item.lastMinuteKey = minuteKey
                newlyFiredTitle = item.title
                changed = true
            }
        }
        if (changed) saveAlerts(list)
        return newlyFiredTitle
    }

    fun hasAnyTriggeredAlert(): Boolean = getAlerts().any { it.triggered }

    fun getNearestRunningTimer(): TvAlert? = getAlerts()
        .filter { it.type == "timer" && it.enabled && !it.triggered && it.durationSec > 0 && it.remainingSec > 0 }
        .minByOrNull { it.remainingSec }

    fun dismissTriggeredAlerts() {
        val list = getAlerts()
        for (item in list) {
            if (!item.triggered) continue
            item.triggered = false
            when (item.type) {
                "timer" -> {
                    item.enabled = false
                    item.remainingSec = item.durationSec
                }
                "reminder" -> item.enabled = false
                "alarm" -> item.enabled = item.repeatDaily
            }
        }
        saveAlerts(list)
    }
}
