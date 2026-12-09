# Development status

Last updated: 2026-12-09

Status vocabulary: NOT STARTED, IN PROGRESS, BLOCKED, REVIEW, COMPLETED.
A task is COMPLETED only with evidence.

## Evidence key

- **E1:** `:core:engine:test` - 30 JVM tests passed (Gradle, JDK 21), including real YOLOv8n-seg ONNX inference.
- **E2:** source review of the Android application tree.
- **E3:** `:app:assembleDebug` succeeded; `app-debug.apk` produced (287 MB debug, all ABIs, ONNX Runtime + bundled model). `:app:lintDebug`: 0 errors, 49 warnings.
- **E4:** on-device measurement - unavailable, no Android device in the environment.
- **E5:** real inference on `bus.jpg` - Bus, 0.802 confidence, 117x75 mask, 5598 mask pixels.

## Phase tracker

| Phase | Task | Status | Evidence / blocker |
|---|---|---|---|
| P0 | Toolchain: JDK 21, Gradle 8.11.1, Android SDK 35 | COMPLETED | Installed under D:\roadlens-tools |
| P0 | Project skeleton, version catalog, modules | COMPLETED | `settings.gradle.kts`, `gradle/libs.versions.toml` |
| P1 | Pure-Kotlin engine (geometry, masks) | COMPLETED | E1 |
| P1 | YOLO segmentation post-processing | COMPLETED | E1 (`YoloSegPostProcessorTest`) |
| P1 | ByteTrack-style tracker | COMPLETED | E1 (`ByteTrackerTest`, `HungarianTest`) |
| P1 | Indian plate validation | COMPLETED | E1 (`IndianPlateValidatorTest`) |
| P1 | Colour analysis | COMPLETED | E1 (`VehicleColorAnalyzerTest`) |
| P1 | Structured description | COMPLETED | E1 (`VehicleDescriberTest`) |
| P2 | ONNX Runtime inference wrapper | REVIEW | E2; real model inference verified on JVM (E5), Android wrapper needs a device |
| P2 | Model weights integration | COMPLETED | E5: YOLOv8n-seg ONNX bundled and run |
| P3 | CameraX live pipeline | REVIEW | E2; requires device |
| P3 | Video import pipeline | REVIEW | E2; requires device |
| P4 | Plate OCR (ML Kit) + OpenCV proposal | REVIEW | E2; requires device |
| P5 | Vehicle analysis (colour, plate, description) | REVIEW | E2 |
| P6 | Seven Compose screens | REVIEW | E2 |
| P6 | Session history + JSON export | REVIEW | E2 |
| P7 | Settings (modes, sensitivity, overlays, storage) | REVIEW | E2 |
| P8 | Three performance modes | REVIEW | Wired to processing width and video sampling; JVM benchmark recorded (E1), no Android measurements (E4) |
| P8 | Performance measurements (FPS, latency, memory) | BLOCKED | No Android device; JVM engine benchmark exists |
| P9 | Device test matrix (day/night/occlusion/plates/...) | BLOCKED | No Android device |
| P9 | Android build verification | COMPLETED | E3: assembleDebug + lintDebug succeeded |
| P10 | APK release | BLOCKED | Debug APK assembled (E3) but not runtime-tested; release build/QA needs a device |
| P10 | Security and privacy report | COMPLETED | `docs/SECURITY_AND_PRIVACY_REPORT.md` |
| P10 | Testing and performance reports | IN PROGRESS | Verified engine results recorded; device sections blocked |

## What is verified

- 30 engine tests covering Hungarian assignment, ByteTrack ID retention and
  occlusion recovery, YOLO segmentation parsing and letterbox mapping, Indian
  plate formats, colour estimation and mask metrics.
- Real YOLOv8n-seg ONNX inference on `bus.jpg`: Bus at 0.802 confidence with a
  117x75 mask.
- The Android app assembles with the bundled model and ONNX Runtime:
  `:app:assembleDebug` produced `app/build/outputs/apk/debug/app-debug.apk`.
  Android lint reports 0 errors.
- The packaged APK requests only `android.permission.CAMERA` (verified with
  `aapt dump permissions`), plus the self-defined AndroidX dynamic-receiver
  permission. No `INTERNET` permission is present.
- JVM engine benchmark: colour analysis 73.24 ms on a 640x480 masked frame,
  tracker 1.361 ms/frame for 20 vehicles, Hungarian 0.516 ms at 50x50
  (development machine, not a phone).

## What is not verified

- The Android app has not run on a device. Camera, OCR, the ONNX Runtime
  Android wrapper, Compose screens and video processing are implemented but
  not runtime-tested.
- No FPS, latency, memory or thermal figures are claimed for Android.

## Next actions

1. Fix Android compile errors until `:app:assembleDebug` succeeds.
2. Obtain a licence-compatible YOLO-seg `.tflite` model and a test video.
3. Run on a physical device and fill the test matrix.
4. Implement annotated MP4 export.
