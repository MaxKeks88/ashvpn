# Сборка APK (Windows)

Запускать из этой папки:

```powershell
powershell -ExecutionPolicy Bypass -File .\build-apk.ps1
```

- `build-apk.ps1 -Task assembleOtherRelease` — release-сборка (нужен ключ).
- `build-apk.ps1 -Task assembleOtherDebug` — debug (по умолчанию), быстрее.

## Почему через джанкшен

Android Gradle Plugin отказывается собирать проект, если в пути есть кириллица
(«Мой диск»). Скрипт создаёт ASCII-ссылку:

```
C:\dev\sfa  →  C:\Users\HomePC\Мой диск\LinkPath\app\sfa
```

Файлы физически лежат в Google Drive, Gradle видит путь `C:\dev\sfa`.
Ничего копировать вручную не нужно.

## Куда попадает APK

`C:\dev\vpn-app-build\app\outputs\apk\other\debug\`

Build-каталоги вынесены из Drive через `C:\dev\vpn-app-build.gradle`,
чтобы синхронизация не захлёбывалась гигабайтами временных файлов.

## Требования (уже установлены)

- JDK 17
- Android SDK: platform 37.1, build-tools 37.0.0, NDK 28.0.13004108
- Go 1.27.4 (только для пересборки `libbox.aar`)

## Ядро

`app/libs/libbox.aar` и `libbox-legacy.aar` собраны из sing-box `testing`
через `go run ./cmd/internal/build_libbox -target android -platform android/arm64`.
Пересобирать нужно только при обновлении SFA/sing-box.
