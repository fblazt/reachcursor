# ReachCursor

A lightweight, zero-bloat Android Accessibility Service for one-handed reachability—tap, long-press, and drag targets anywhere in the upper half of the screen from the bottom edge.

## Features

- **Edge-Triggered Pointer:** Swipe inward from configurable bottom-left or bottom-right edge strips (adjustable height & bottom offset, gesture-nav friendly).
- **Zero-Lag Tracker Follow:** The tracker pad and whisper-soft touch-dot pointer render in a single full-screen Canvas pass with zero per-frame `WindowManager` IPC, while the transparent touch target follows your thumb on lift.
- **Real-Time Hold & Drag (Android 16+):** Hold on the tracker to press and hold Quick Settings tiles, notifications, or top-anchored sliders in real time—with automatic fixed-duration long-press fallback on Android 14–15.
- **Top-Edge Shade Dwell:** Dwell at the top-left edge to open Notifications or top-right for Quick Settings, with configurable dwell delay (`150–1500 ms`).
- **Post-Lift Auto-Hide:** Auto-hide countdown only runs after your finger lifts off.
- **Native Material You:** Follows Android 14+ dynamic wallpaper/accent colors in Light & Dark modes across the app, overlays, and adaptive themed launcher icon.

## Privacy & Footprint

- `android:canRetrieveWindowContent="false"` — never reads on-screen text or view hierarchies.
- **Zero `INTERNET` permission** and **zero `SYSTEM_ALERT_WINDOW` permission** (only `VIBRATE` for haptics).
- Built in **Kotlin** with official **Jetpack Compose Material 3** for the UI and zero-dependency framework `Canvas` overlays for the Accessibility Service (~1.73 MB R8-minified release APK; `Log.v`/`d`/`i` stripped in release builds).

## Requirements

- **Android 14+ (API 34+)**
- **Android 16+ (API 36+)** for simultaneous real-time hold & drag (Android 14–15 uses fixed-duration long-press fallback automatically)

## Building & Testing

```bash
# Run unit tests
./gradlew test

# Build debug APK
./gradlew assembleDebug

# Build minified release APK (optionally signed via REACHCURSOR_KEYSTORE_* env vars)
./gradlew assembleRelease
```

### Sideloading on Android 14+

When installing outside an app store, Android restricts Accessibility Services by default:
1. Open **Settings → Apps → ReachCursor → ⋮ (top right) → Allow restricted settings**.
2. Open **Settings → Accessibility → ReachCursor One-Hand Pointer** and enable the service.
