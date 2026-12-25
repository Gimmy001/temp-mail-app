# TempMail (Android)

A clean, modern Android temporary email app built with **Kotlin**, **Jetpack Compose**, and **Material 3**, powered by the free public [Mail.tm](https://mail.tm) API (no API key required).

## Features

- **Automatic disposable email generation** using live domains from `https://api.mail.tm/domains`
- **Custom username & domain picker** when creating a new address, plus one-tap random generation
- **One-tap copy to clipboard** with visual confirmation and haptic feedback
- **Persistent active inbox** across app restarts, with automatic JWT token refresh on `401`
- **Pull-to-refresh & foreground auto-refresh** (polls every 15 seconds while the app is visible, toggleable)
- **HTML & Plain Text message reader**:
  - Sandboxed `WebView` with JavaScript and file access disabled
  - Responsive, dark-mode-aware email styling and external link opening in the default browser
  - Switch between HTML and selectable plain text anytime
- **Attachments**: view metadata and download/open attachments via `FileProvider`
- **Inbox management**: unread badges, auto mark-as-read on open, toggle read/unread, swipe-to-delete, and delete confirmation
- **Light & dark themes** with manual toggle persisted locally
- **CI/CD**: GitHub Actions workflow builds and uploads a debug `.apk` artifact on every push to `main`

## Architecture

```
app/src/main/java/com/tempmail/app/
├── TempMailApplication.kt       # Lightweight manual DI container (OkHttp, Retrofit, Storage)
├── MainActivity.kt              # Edge-to-edge Compose host
├── model/Models.kt              # Domain models
├── data/
│   ├── api/                     # Retrofit interface & kotlinx.serialization Hydra DTOs
│   ├── local/AccountStorage.kt  # SharedPreferences persistence
│   └── repository/              # TempMailRepository (account lifecycle, token refresh, CRUD)
├── util/                        # Credential generator, API 24+ formatters, HTML sanitizer
└── ui/
    ├── theme/                   # Material 3 slate/teal light & dark palettes
    ├── viewmodel/               # InboxViewModel & MessageDetailViewModel
    ├── components/              # AddressCard, CreateAddressDialog, MessageRow, HtmlEmailView
    └── screens/                 # InboxScreen & MessageDetailScreen
```

## Download Debug APK (GitHub Actions)

Every push to `main` triggers [`.github/workflows/build.yml`](.github/workflows/build.yml), which runs unit tests and builds `app-debug.apk`:

1. Open the **Actions** tab on GitHub.
2. Select the latest **Build Android Debug APK** workflow run.
3. Under **Artifacts**, download **app-debug-apk** and extract `app-debug.apk`.

## Build Locally

Requirements: JDK 17+ and Android SDK (API 35).

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Attribution

This app uses the free public REST API provided by [mail.tm](https://mail.tm).