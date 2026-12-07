package com.tvclock.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class RemoteDismissAccessibilityService : AccessibilityService() {

    override fun onKeyEvent(event: KeyEvent): Boolean {
        // 1. Если напоминание НЕ горит — вообще ничего не перехватываем
        if (!OverlayClockService.isAlertActive) {
            return false
        }

        // 2. Срабатывает ТОЛЬКО на выбранную в основном меню кнопку пульта
        // Обычные стрелки D-pad, OK, Громкость, короткий Back не затрагиваются
        val matchesConfiguredDismissKey = event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_PROG_RED

        if (matchesConfiguredDismissKey) {
            val dismissIntent = Intent(this, OverlayClockService::class.java).apply {
                action = OverlayClockService.ACTION_DISMISS_ALERT
            }
            startService(dismissIntent)
            // Возвращаем true только для самой кнопки сброса в момент активного напоминания
            return true
        }

        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Не отслеживаем содержимое других приложений
    }

    override fun onInterrupt() {}
}
