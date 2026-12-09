# ROADLENS AI

On-device vehicle intelligence for Android: detect and segment vehicles,
track them across frames, read visible registration plates, estimate body
colour and produce structured vehicle descriptions.

All inference is local. The app declares no network permission.

## Project status

The pure-Kotlin engine is tested on the JVM (30 tests passing, including real
YOLOv8n-seg ONNX inference), and the Android application assembles to a debug
APK with `:app:assembleDebug` (lint: 0 errors).
The APK has not been run on a phone or emulator, so camera, OCR and on-device
inference behaviour are implemented but runtime-unverified. Claims in this
repository are limited to what was actually run - see
`docs/DEVELOPMENT_STATUS.md`.

## What is implemented

| Area | Implementation |
|---|---|
| Vehicle segmentation interface | ONNX Runtime YOLOv8n-seg inference; YOLO post-processing with per-instance masks |
| Tracking | ByteTrack-style two-stage association, Kalman boxes, Hungarian matching, trails, direction |
| Number plates | OpenCV plate-region proposal, on-device ML Kit OCR, Indian format validation (including BH series) |
| Colour | Mask-gated CIELAB k-means with outlier rejection |
| Descriptions | Structured, evidence-limited vehicle descriptions |
| UI | Home, Live Camera, Video Laboratory, Vehicle Explorer, Vehicle Details, History, Settings (Jetpack Compose) |
| Storage | Local JSON session store, PNG snapshots, DataStore settings; export through Android's document picker |
| Privacy | No network permission, no background camera, no plate-to-identity linkage, delete/export controls |

## Requirements

- JDK 17 or newer (developed with JDK 21)
- Android SDK: platform 35, build-tools 35.0.0
- Gradle 8.11.1 (or use your own Gradle 8.9+)
- Android device or emulator (API 26+) for running the app

## Build

```powershell
$env:JAVA_HOME = "<path-to-jdk17-or-newer>"
$env:GRADLE_USER_HOME = "D:\roadlens-tools\gradle-home"

# Pure-Kotlin engine tests (no Android SDK required)
gradle :core:engine:test

# Android debug APK
gradle :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
The Gradle wrapper is committed, so `.\gradlew.bat :app:assembleDebug` works
once `JAVA_HOME` and `local.properties` are set.

`local.properties` must point at your Android SDK:

```
sdk.dir=D:/path/to/android-sdk
```

## Model asset

A YOLOv8n-seg ONNX model is bundled at:

```
app/src/main/assets/models/vehicle_seg.onnx
```

It is an Ultralytics YOLOv8n-seg COCO export (AGPL-3.0 - see
`docs/ATTRIBUTION.md`). The interface is documented in
`app/src/main/assets/models/README.md`. If loading fails, the app reports
"Model not installed" and performs no detection. It never displays simulated
detections. Real inference on `bus.jpg` was verified on the JVM: Bus, 0.802
confidence, 117x75 mask.

## Architecture

```
CameraX / video file
        |
        v
OrtVehicleSegmenter  ->  YoloSegPostProcessor (masks, boxes, classes)
        |
        v
ByteTracker (Kalman + Hungarian, two-stage association)
        |
        +--> MaskSampling -> VehicleColorAnalyzer
        +--> OpenCvPlateLocator -> MlKitOcrEngine -> IndianPlateValidator
        |
        v
VehicleDescriber -> FrameAnalysis -> OverlayRenderer / SessionRepository
```

- `core/engine` - pure Kotlin/JVM, no Android dependencies. Contains geometry,
  masks, YOLO post-processing, tracking, plate validation, colour analysis and
  description. Fully unit tested.
- `app` - Android UI and platform integration (CameraX, LiteRT, OpenCV,
  ML Kit, DataStore, file storage).

## Privacy

- No `INTERNET` permission is declared.
- Camera runs only while the live screen is open and the user has started it.
- Plate text is validated for format only and is never linked to an owner,
  address or identity.
- Sessions and snapshots live in app-internal storage and can be deleted or
  exported by the user.

See `docs/SECURITY_AND_PRIVACY_REPORT.md`.

## Known limitations

See `docs/KNOWN_LIMITATIONS.md`. The most important ones: no pretrained model
is bundled, MP4 annotation export is not implemented, and on-device accuracy
and speed have not been measured because no Android device is available in the
development environment.

## Licence and attribution

Project licensing is undecided. Third-party components and their licences are
listed in `docs/ATTRIBUTION.md`. Model weights are user-supplied and carry
their own licences.
