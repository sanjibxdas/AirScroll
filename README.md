<p align="center">
  <img src="assets/airscroll_logo.png" width="140" alt="AirScroll Logo" />
</p>

<h1 align="center">AirScroll</h1>

<p align="center">
  Turn air hand gestures into real touch scrolling on Android 13–15+ — 100% on-device, private, and offline.
</p>

<p align="center">
  <a href="https://github.com/sanjibxdas/AirScroll/releases/latest">
    <img src="https://img.shields.io/badge/Download-Latest%20APK-00E5FF?style=for-the-badge&logo=android&logoColor=061018" alt="Download APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-13%E2%80%9315%2B-8B5CF6?style=for-the-badge" alt="Android 13-15+" />
  <img src="https://img.shields.io/badge/MediaPipe-On--Device-10B981?style=for-the-badge" alt="MediaPipe On-Device" />
</p>

---

## What It Does

AirScroll runs quietly in the background (notification controls only, no floating overlay) using your phone's camera and Android's Accessibility gesture API to turn natural hand motions into real screen swipes and taps. Works with either your **left or right hand**.

### Supported Air Gestures

| Gesture | Hand Motion | Screen Action |
| :--- | :--- | :--- |
| **Next Reel** | Touch thumb + index tip into a ring, move **up** | Real swipe up |
| **Previous Reel** | Form ring, move **down** | Real swipe down |
| **Stories / Carousels** | Form ring, slide **left** or **right** | Real horizontal swipe |
| **Play / Pause** | Show an **open palm** and hold briefly | Single tap |
| **Like** | Show a **peace sign (✌️)** and hold briefly | Double tap |

Every gesture fires immediately once recognized and latches until you release the ring/pose so one motion never skips two reels. Optional gestures can be toggled off individually in **Tune**.

---

## Key Features

- **100% Offline & Private** — Runs Google's MediaPipe Hand Landmarker locally on GPU (with automatic CPU fallback). Zero video or frames are ever recorded or uploaded.
- **Hidden Background Mode** — Runs as an Android foreground camera service with **Pause/Resume** and **Stop** actions right in your notification shade (no floating overlays).
- **Per-App Battery Filter** — Automatically pauses the camera outside your selected apps (Instagram, YouTube, TikTok, Reddit, Snapchat, X, or any installed app).
- **Quick Settings Tile** — Add the **AirScroll** tile to your notification shade for one-tap toggling.
- **Live Camera Calibration Screen** — Visualize the 21-point hand skeleton, ring pinch vector, hold ring, FPS, and handedness before using it in other apps.
- **Fine-Tuned Controls** — Adjust front/rear camera, pinch sensitivity, swipe distance, touch swipe duration, cooldown delay, and haptic vibration feedback.

---

## Installing the APK (Android 13–15+)

1. Download the latest `AirScroll-v*-release.apk` (or `-debug.apk`) from [**Releases**](https://github.com/sanjibxdas/AirScroll/releases/latest).
2. Install the APK on your phone.
3. Open **AirScroll**, grant **Camera** and **Notifications**.
4. Unlock Android's sideloaded Accessibility protection:
   - Open **App Info** (AirScroll provides a button right on the Home screen) → tap **⋮** (top right) → **Allow restricted settings**.
5. Open **Accessibility** → **AirScroll Touch Control** → turn **ON**.
6. Tap **START** (and optionally add the **AirScroll** tile to Quick Settings).

---

## Building Locally & CI Signing

### Local build
```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

### Optional persistent release signing on GitHub Actions
By default, GitHub Actions signs `release` APKs with a debug fallback key so every published release APK installs cleanly out of the box. To sign with your own keystore for seamless in-place updates, add these repository secrets under **Settings → Secrets and variables → Actions**:

- `RELEASE_KEYSTORE_BASE64` — base64-encoded `.jks` keystore file
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

### Publishing a new release
Push a version tag (`v1.0.1`, etc.) or manually run **Build AirScroll APKs & Release** in the **Actions** tab with `publish_release` enabled.

---

## Tech Stack

- **Kotlin** + **Jetpack Compose** (Material 3, dark sleek neon UI)
- **CameraX** (`ImageAnalysis` RGBA_8888, up to 30 FPS)
- **MediaPipe Tasks Vision** (`HandLandmarker`, `LIVE_STREAM` mode, bundled `hand_landmarker.task` float16 model)
- **Android AccessibilityService** (`dispatchGesture` + `TYPE_WINDOW_STATE_CHANGED` app filter)
- **Jetpack DataStore** (settings persistence)
- **GitHub Actions** (unit tests, Debug + Release APK builds, GitHub Releases)
