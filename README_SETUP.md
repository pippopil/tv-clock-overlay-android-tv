# TV Clock Overlay для Android TV

Приложение выводит постоянные часы поверх всех приложений в правом верхнем углу экрана (`SYSTEM_ALERT_WINDOW`), запускается автоматически при включении телевизора (`BOOT_COMPLETED`), не перехватывает фокус и навигацию пульта в других приложениях, а при срабатывании таймера, будильника или напоминания бесшумно зажигает иконку Гомера с пончиком рядом с часами.

## Сборка и релиз через GitHub (без установки Android Studio)
В проекте уже настроен workflow `.github/workflows/build-release.yml`:
1. Создайте новый репозиторий на GitHub и загрузите туда содержимое распакованного архива:
   ```bash
   git init -b main
   git add .
   git commit -m "Initial Android TV Clock Overlay"
   git remote add origin https://github.com/<ВАШ_ЛОГИН>/<РЕПОЗИТОРИЙ>.git
   git push -u origin main
   ```
2. Перейдите во вкладку **Actions** в репозитории GitHub — сборка `Build and Release Android TV APK` запустится автоматически (занимает ~2 минуты).
3. После завершения откройте раздел **Releases** справа на главной странице репозитория и скачайте готовый файл `TvClockOverlay-AndroidTV.apk`.

## Установка на Android TV (через ADB)
```bash
adb connect <IP_ВАШЕГО_ТВ>:5555
adb install -r TvClockOverlay-AndroidTV.apk

# Разрешение отображения поверх всех окон (для некоторых прошивок Android TV скрыто в UI):
adb shell appops set com.tvclock.overlay SYSTEM_ALERT_WINDOW allow

# Включение службы пассивного сброса с пульта:
adb shell settings put secure enabled_accessibility_services com.tvclock.overlay/com.tvclock.overlay.RemoteDismissAccessibilityService
```

## Настройка
Все настройки (таймер, будильник, напоминания, внешний вид, кнопка сброса с пульта) доступны **только внутри основного меню приложения «TV Часы»**, поэтому случайные нажатия кнопок на пульте во время просмотра фильмов или YouTube никак не влияют на настройки.
