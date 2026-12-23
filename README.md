<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/banner-dark.jpg" />
    <source media="(prefers-color-scheme: light)" srcset="assets/banner-light.jpg" />
    <img src="assets/banner-dark.jpg" alt="AirScroll — hands-free air-gesture scrolling for Android powered by on-device MediaPipe hand tracking" width="100%" />
  </picture>
</p>

<h1 align="center">AirScroll</h1>

<p align="center">
  <strong>Scroll Instagram Reels, YouTube Shorts, and TikTok with a pinch in mid-air.</strong><br />
  100% offline &nbsp;·&nbsp; 28 MB ARM64 APK &nbsp;·&nbsp; Zero floating overlays &nbsp;·&nbsp; Android 13–15+ (Go Edition tuned)
</p>

<p align="center">
  <a href="https://github.com/sanjibxdas/AirScroll/releases/latest">
    <img src="https://img.shields.io/github/v/release/sanjibxdas/AirScroll?style=for-the-badge&color=00E5FF&labelColor=0D1117&label=Release" alt="Latest AirScroll release" />
  </a>
  <a href="https://github.com/sanjibxdas/AirScroll/actions/workflows/android-apk.yml">
    <img src="https://img.shields.io/github/actions/workflow/status/sanjibxdas/AirScroll/android-apk.yml?style=for-the-badge&labelColor=0D1117&label=Build" alt="GitHub Actions CI build status" />
  </a>
  <a href="https://github.com/sanjibxdas/AirScroll/releases">
    <img src="https://img.shields.io/github/downloads/sanjibxdas/AirScroll/total?style=for-the-badge&color=8B5CF6&labelColor=0D1117&label=Downloads" alt="Total APK downloads" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-10B981?style=for-the-badge&labelColor=0D1117" alt="MIT License" />
  </a>
</p>

<p align="center">
  <a href="https://github.com/sanjibxdas/AirScroll/releases/latest"><strong>⬇ Download APK</strong></a>
  &nbsp;·&nbsp;
  <a href="#air-gestures">Gestures</a>
  &nbsp;·&nbsp;
  <a href="#install-in-60-seconds">Install</a>
  &nbsp;·&nbsp;
  <a href="#how-it-works">How It Works</a>
  &nbsp;·&nbsp;
  <a href="#highlights--faq">FAQ</a>
</p>

---

## Why AirScroll?

Hands covered in food, resting on the bed, or just tired of thumb-scrolling? AirScroll runs quietly in the background using your phone's camera and Android Accessibility to turn natural finger motions into real touch swipes — **no cloud, no account, and no screen-cluttering bubbles**.

- **Private by architecture** — Google MediaPipe runs strictly on-device. No frames or video are ever stored or uploaded.
- **Built for real budget phones** — Tuned specifically for **ARM64** and **Android 15 Go Edition** (tested on **Poco C71 / Unisoc T7250**), with automatic CPU XNNPACK selection, a `192×256` upright pipeline, and zero-copy `SurfaceView` preview.
- **Calm, zero-mistake controls** — Single-swipe latching, a `1.2s` post-swipe grace period, and strict upright finger-alignment checks prevent accidental pauses when your hand relaxes or hangs downward.

---

## Air Gestures

Works seamlessly with either your **left or right hand**. Every swipe fires immediately once you cross the threshold and **latches** until you open your ring, so one flick never skips two reels.

| Action | Hand Gesture | Touch Dispatched | Anti-Mistake Guard |
| :--- | :--- | :--- | :--- |
| **Next Reel** | Touch thumb + index tip into a **ring**, move **up** | Fast `125 ms` swipe up (`82% → 16%`) | Latches until ring opens + cooldown |
| **Previous Reel** | Form **ring**, move **down** | Fast `125 ms` swipe down (`18% → 84%`) | Can be toggled off in **Tune** |
| **Stories / Carousels** | Form **ring**, slide **left** or **right** | Horizontal fling (`86% ↔ 14%`) | Axis-locked so diagonals don't misfire |
| **Play / Pause** | Hold **all 4 fingers upright, straight & aligned** | Single tap at center | Ignores bent, splayed, low, or downward hands (`700 ms` hold) |
| **Like** | Hold an **upright peace sign (✌️)** | Double tap at center | Requires curled ring/pinky (`500 ms` hold) |

> [!TIP]
> Open the **Camera** tab inside AirScroll first to see the live 21-point hand skeleton, pinch ring progress, swipe vector, and FPS in dry-run mode — gestures shown there won't hijack your screen.

---

## Install in 60 Seconds

1. Download **`AirScroll-v*-release.apk`** (~28 MB, ARM64) from [**Latest Release**](https://github.com/sanjibxdas/AirScroll/releases/latest).
2. Install the APK and open **AirScroll**.
3. Grant **Camera** and **Notification** permissions when prompted.
4. Enable **AirScroll Touch Control** under Android **Accessibility** settings.
5. Tap **START** — or add the **AirScroll** tile to Quick Settings for one-tap toggling.

> [!IMPORTANT]
> **Android 13–15+ sideloaded APK step:** Android disables Accessibility toggles for apps installed outside the Play Store until unlocked. Tap **App Info** on AirScroll's Home screen → tap **⋮** (top right) → **Allow restricted settings**, then return to **Accessibility** and toggle **AirScroll Touch Control** ON.

> [!NOTE]
> **Upgrading from `v1.0.0` / `v1.0.1`:** Earlier CI builds used an ephemeral debug key, so uninstall `v1.0.1` **once** before installing `v1.0.3`. Starting with **`v1.0.3`**, every release APK is signed with a **permanent release keystore** and uses deterministic `versionCode` values (`10003+`), so all future updates install right over your existing app.

---

## How It Works

```mermaid
flowchart LR
    A["CameraX (320x240 RGBA)"] --> B["Upright Matrix + Mirror (192x256)"]
    B --> C["MediaPipe HandLandmarker (On-Device)"]
    C --> D["GestureRecognizer (Ring / Aligned Palm)"]
    D --> E["AccessibilityService (125ms Fling / Tap)"]
```

- **Hidden Background Mode:** Runs as a `foregroundServiceType="camera"` service with **Pause/Resume** and **Stop** controls right in your notification shade (zero floating overlay permissions required).
- **Per-App Battery Filter:** Reads `TYPE_WINDOW_STATE_CHANGED` inside Accessibility to auto-pause the camera outside apps you select (defaults: Instagram, YouTube, TikTok, Reddit, Snapchat).
- **No Camera Contention:** Opening the **Camera** live calibration tab cleanly hands off the camera from the background service and resumes it when you leave.

---

## Highlights & FAQ

<details>
<summary><strong>📱 Android 15 Go Edition & ARM64 Optimizations</strong></summary>

<br />

Detected automatically by `DeviceProfile` on low-RAM / Go Edition and Unisoc devices (including **Poco C71 / Unisoc T7250 / Mali-G57 MP1**):

| Optimization | Benefit |
| :--- | :--- |
| **ARM64-only native libs** | Drops unused `armeabi-v7a` binaries (~28 MB release APK, 16 KB page-aligned). |
| **CPU (XNNPACK) default on Go/Unisoc** | Avoids Mali GLES shader crashes and lowers memory footprint; **Auto / CPU / GPU** selectable in **Tune**. |
| **`192×256` upright pre-rotation** | Matches MediaPipe's `192×192` palm detector closely and keeps skeleton landmarks pixel-aligned with `PreviewView`. |
| **Tracking-lock thresholds** | Lower presence/tracking thresholds (`0.32` / `0.30`) stay in single-network crop tracking instead of re-running palm detection every frame. |
| **Big-core thread priority** | Boosts inference thread (`THREAD_PRIORITY_MORE_FAVORABLE`) to target Cortex-A75 cores. |
| **Zero-copy preview + zero-alloc buffers** | Uses hardware `SurfaceView` (`ImplementationMode.PERFORMANCE`) and reused `Bitmap` / row scratch buffers to prevent GC pauses on 3 GB RAM. |

</details>

<details>
<summary><strong>❓ FAQ & Troubleshooting</strong></summary>

<br />

**Does AirScroll record video or send anything over the internet?**  
No. The `hand_landmarker.task` FP16 model is bundled right inside the APK and executes locally. Video frames are analyzed in memory and discarded immediately.

**Why did my video accidentally pause before, and how is it fixed?**  
In `v1.0.3+`, Play/Pause rejects any hand that is tilted, hanging upside-down, resting near the bottom edge, bent, or splayed. It only triggers when all four fingers are upright, straight, aligned parallel (`≤ ~17°` spread), and held for `700 ms` — plus a `1.2s` post-swipe grace period ignores fingers opening right after scrolling.

**My phone says "App not installed as package conflicts with an existing package".**  
That only happens when moving from `v1.0.0`/`v1.0.1` (ephemeral debug key) to `v1.0.3+` (permanent release key). Uninstall the old version once, install `v1.0.3`, and future updates will install cleanly in place.

**What if the app ever crashes?**  
Starting in `v1.0.1+`, AirScroll writes uncaught stack traces locally and displays a **Copy Log** card on the Home screen on next launch so you can report issues without ADB.

**Can I use GPU acceleration instead of CPU?**  
Yes — switch **Performance Engine** in **Tune** from **Auto** to **GPU**. If your GPU driver rejects initialization, AirScroll falls back to CPU automatically.

</details>

<details>
<summary><strong>🛠 Building Locally & CI Signing</strong></summary>

<br />

**Prerequisites:** JDK 17+, Android SDK 35 (build-tools `35.0.0`).

```bash
git clone https://github.com/sanjibxdas/AirScroll.git
cd AirScroll
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

**Automated GitHub Releases:** Pushing a tag (`v1.0.4`, etc.) or dispatching **Build AirScroll APKs & Release** from the **Actions** tab runs unit tests, builds both APKs, and publishes a release.

- `versionCode` is computed semantically from the tag (`MAJOR * 10000 + MINOR * 100 + PATCH`, e.g., `v1.0.3` → `10003`).
- Release signing uses repository secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) so published APKs share a permanent certificate. Keep those secrets backed up and intact so updates never break.

</details>

<details>
<summary><strong>🧰 Tech Stack</strong></summary>

<br />

- **Language & UI:** Kotlin 2.1, Jetpack Compose (Material 3, dark neon design)
- **Camera & ML:** CameraX (`ImageAnalysis`, `RGBA_8888`), MediaPipe Tasks Vision (`HandLandmarker`, `LIVE_STREAM`, bundled FP16 model)
- **System Integration:** `AccessibilityService` (`dispatchGesture`), `LifecycleService` (`FOREGROUND_SERVICE_TYPE_CAMERA`), `TileService`, `VibratorManager`
- **Persistence & Testing:** Jetpack DataStore Preferences, JUnit 4 (gesture state machine + frame rotation transform tests)
- **CI/CD:** GitHub Actions (unit tests, R8-shrunk signed release APK, automated GitHub Releases)

</details>

---

## Contributing

1. **Fork** the repo and create a feature branch (`git checkout -b feat/your-idea`).
2. Keep gesture logic pure Kotlin inside `gesture/` or `tracking/FrameTransform.kt` so it stays unit-testable.
3. Run `./gradlew testDebugUnitTest` and verify all tests pass.
4. Open a pull request describing the change (include phone model & Android version for tracking/device tweaks).

## License

Distributed under the [**MIT License**](LICENSE). Copyright © 2026 sanjibxdas.
