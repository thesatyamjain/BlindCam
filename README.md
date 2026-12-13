# BlindCam

A native Android application built in Kotlin that records video continuously while simulating a completely powered-off screen (**Blind Mode**) with tactile and hardware controls.

---

## Technical Specifications

| Parameter | Value |
|---|---|
| **Target SDK** | 34 (Android 14) |
| **Min SDK** | 26 (Android 8.0 Oreo) |
| **Language** | Kotlin 2.0.21 (JVM 17) |
| **UI Toolkit** | Jetpack Compose (Material 3 with pitch-black `#000000` AMOLED theme) |
| **Camera Stack** | CameraX 1.3.4 (`camera-video`, `camera-lifecycle`, `camera-camera2`) |
| **Architecture** | Foreground Service (`LifecycleService`) + Coroutines + StateFlow |
| **Output Destination** | Public `MediaStore` collection: `Movies/BlindCam/` |

---

## Core Features & Architecture

### 1. Foreground Recording Service (`BlindRecordingService`)
- Extends `androidx.lifecycle.LifecycleService` so CameraX `ProcessCameraProvider` binds directly to the service lifecycle without needing an active `Preview` or Activity surface.
- Declared with `android:foregroundServiceType="camera|microphone"` for full Android 14 compliance.
- Low-priority persistent notification (`BlindCam is active - Tap to manage`) with an embedded **Stop** action button.

### 2. Blind Mode (OLED Blackout Surface)
- Fullscreen blackout view (`#000000`) consuming all touch inputs. On OLED panels, true black pixels emit zero backlight power.
- Forces hardware screen brightness to lowest value (`window.attributes.screenBrightness = 0.01f`).
- Hides status and navigation bars using `WindowInsetsControllerCompat.hide(systemBars())` with transient swipe behavior.
- Keeps screen on via `FLAG_KEEP_SCREEN_ON` to prevent aggressive OS sleep timeouts from suspending camera hardware buffers.
- **Discrete Exit Mechanism**: Rapid double-tap or 1.5s long-press anywhere on the blackout surface to return to the dashboard.

### 3. Tactile / Non-Visual Feedback (`HapticController`)
Vibrator feedback confirms all operations without requiring the screen to be visible:
- **1 short pulse** (80ms): Recording started / Blind Mode engaged.
- **2 distinct pulses** (80ms on, 100ms off, 80ms on): Recording stopped.
- **1 heavy buzz** (450ms at maximum amplitude): Low storage alert (< 200MB) or camera binding error.

### 4. Hardware Volume Key Overrides
- When inside the app (in dashboard or Blind Mode), pressing `VOLUME_UP` or `VOLUME_DOWN` intercepts the event in `BlindCamActivity.onKeyDown()` and toggles recording.
- Consuming the key event prevents Android from showing the system volume slider HUD, ensuring the screen remains completely dark.

### 5. Storage Sentinel (`StorageUtil`)
- Continuously monitors storage via `StatFs`.
- Rejects recording startup if free space is `< 200MB`.
- Auto-stops ongoing recordings if available space drops below the 200MB threshold, triggering the heavy error buzz.

### 6. Battery Optimization Exemption
- Integrates `PowerManager.isIgnoringBatteryOptimizations` check.
- Presents a discrete dashboard banner directing the user to exclude BlindCam from aggressive OEM background killers (MIUI, EMUI, ColorOS, Samsung OneUI).

---

## Project Structure

```
BlindCam/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/blindcam/
│       │   │   ├── BlindCamActivity.kt
│       │   │   ├── BlindCamApp.kt
│       │   │   ├── haptic/
│       │   │   │   └── HapticController.kt
│       │   │   ├── service/
│       │   │   │   ├── BlindRecordingService.kt
│       │   │   │   └── RecordingState.kt
│       │   │   ├── ui/
│       │   │   │   ├── BlindCamDashboard.kt
│       │   │   │   ├── BlindModeOverlay.kt
│       │   │   │   └── theme/
│       │   │   │       ├── Color.kt
│       │   │   │       ├── Theme.kt
│       │   │   │       └── Type.kt
│       │   │   └── util/
│       │   │       └── StorageUtil.kt
│   │       └── res/
│   │           ├── drawable/
│   │           │   └── ic_stat_camera.xml
│   │           ├── drawable-nodpi/
│   │           │   └── ic_launcher_foreground.png
│   │           ├── mipmap-anydpi-v26/
│   │           │   ├── ic_launcher.xml
│   │           │   └── ic_launcher_round.xml
│   │           ├── mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/
│   │           │   ├── ic_launcher.png
│   │           │   └── ic_launcher_round.png
│   │           └── values/
│   │               ├── colors.xml
│   │               ├── strings.xml
│   │               └── themes.xml
│   └── test/
│       └── java/com/blindcam/
│           ├── RecordingStateTest.kt
│           └── StorageUtilTest.kt
├── .github/
│   └── workflows/
│       └── android-ci.yml
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── LICENSE
└── .gitignore
```

---

## Build & Installation

### Compile & Build Release APK (R8 Minified)
```powershell
.\gradlew.bat assembleRelease
```
The output APK will be generated at:
`app/build/outputs/apk/release/app-release.apk`

### Compile & Build Debug APK
```powershell
.\gradlew.bat assembleDebug
```
The output APK will be generated at:
`app/build/outputs/apk/debug/app-debug.apk`

### Run Unit Tests
```powershell
.\gradlew.bat test
```

### Install onto Device via ADB
```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
