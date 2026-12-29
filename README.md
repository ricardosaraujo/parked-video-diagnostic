# Parked Video Diagnostic

An honest, minimal **parked-video** diagnostic APK for Android Automotive OS
(AAOS) and any Android device. It is a video app and says so:

- `android:appCategory="video"` in the manifest
- `android.intent.category.CAR_LAUNCHER` launcher entry (plus normal `LAUNCHER`)
- **No** `distractionOptimized` meta-data — it must not be usable while driving,
  and a car system should block or suspend it when driving restrictions apply
- Playback never auto-starts or auto-resumes; it pauses in `onPause()` and on
  window-focus loss
- On-screen diagnostics: package, app category, `FEATURE_AUTOMOTIVE`,
  car UI mode, device, SDK level and display size

## Test video (legal)

Streams **Big Buck Bunny**, (c) Blender Foundation, licensed under
[Creative Commons Attribution 3.0](https://creativecommons.org/licenses/by/3.0/).
Nothing is bundled in the APK, so the app needs an internet connection.

## Get the APK

GitHub Actions builds a debug-signed APK on every push to `main`:

1. Open the **Actions** tab of this repository.
2. Open the latest successful **Build APK** run.
3. Download the `parked-video-diagnostic-apk` artifact (APK + badging +
   manifest dump + SHA-256).

Local build (Android SDK + JDK 17 required):

```bash
bash build.sh   # writes dist/parked-video-diagnostic-debug.apk
```

The build uses the SDK build tools directly (aapt2, javac, d8, zipalign,
apksigner) — no Gradle and no third-party dependencies. The APK is
debug-signed for sideload testing only; it is not a Play Store build.

## Notes and limits

- Package: `com.ricardosaraujo.parkedvideodiagnostic`, minSdk 26, targetSdk 35.
- Video is a parked-app category for AAOS. Android Auto (phone projection)
  does not support parked video apps, so do not expect this to appear there.
- Whether a given head unit lists or launches it depends on that OEM's
  parked-app / UX-restriction policy. This app does not try to bypass any
  driving restriction — that is the point of the diagnostic.
