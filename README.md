# FrameSafe 4.0 — Android App

Native Android (**Kotlin + Jetpack Compose**) companion edition of **FrameSafe 4.0** (`com.cnpstar.framesafe`), designed for 9:16 vertical-video safe-zone checking on TikTok, Instagram Reels, and YouTube Shorts with zero broad media permissions.

## Companion Web Studio & Living Registry
- **Web / PWA Studio (12 platforms, SRT/VTT Lab, Temporal & Audio Scan, 4K/NLE/Video Export, Batch Audit):** https://github.com/cnpstar/framesafe
- **Canonical Safe-Zone Registry Feed (`v2026.12.2`):** `https://raw.githubusercontent.com/cnpstar/framesafe/main/public/profiles/safe-zone-registry.json`

This repository contains **only** the pure native Android / Gradle project (no web build files).

## Download APK Directly
Every push to `main` automatically runs unit tests, builds `FrameSafe-4.0-debug.apk`, and publishes it to the rolling GitHub Release:
- **Latest APK Release:** https://github.com/cnpstar/framesafe-android/releases/tag/android-latest

## Key Features
- Live edge & chrome editor (`FrameEdgeEditorOverlay`), undo/redo & custom presets
- Screenshot auto-calibrator (`ScreenshotCalibrator`)
- Remote living registry sync (`RemoteProfileSyncRepository`) with cached offline fallback
- `DeviceVariant` (`STANDARD_9_16`, `IPHONE_19_5_9`, `ANDROID_20_9`, `EXPANDED_CAPTION`, `CLEAN_MODE`) & RTL layout flip
- SRT subtitle parser (`SrtSubtitleParser`) & one-tap `autoFixBoxToSafeZone`
- Bilingual EN / TR UI (`values/strings.xml`, `values-tr/strings.xml`)

## Build & Test Locally (Android Studio / CLI)
```bash
chmod +x gradlew
./gradlew testDebugUnitTest --no-daemon
./gradlew assembleDebug --no-daemon
```
The compiled APK is output at `app/build/outputs/apk/debug/app-debug.apk`.

## Google Play Personal Library & Play Console
- To list FrameSafe in Google Play **"Your personal library"** via Google AI Studio, start an **Android** project in Google AI Studio Build mode (Android projects are separate from Web deployments). Note that Google Play's private personal library is rolling out gradually by region and account eligibility.
- For public Play Store publishing, generate a release upload keystore, pass `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` to Gradle, and run `./gradlew bundleRelease`. Store listing copy is ready in [`store_listing/`](store_listing/).
