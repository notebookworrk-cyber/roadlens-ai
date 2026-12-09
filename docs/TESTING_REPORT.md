# Testing report

Updated: 2026-12-09

This report separates what was actually run from what still needs hardware.

## Verified: engine unit tests (JVM)

Command:

```powershell
gradle :core:engine:test
```

Result: **BUILD SUCCESSFUL - 30 tests passed** (Gradle 8.11.1, JDK 21,
kotlinx.coroutines 1.9.0, JUnit 4, ONNX Runtime 1.20.0).

| Suite | Tests | What it proves |
|---|---|---|
| `HungarianTest` | 3 | Optimal assignment; empty input; IoU matching rejects non-overlap |
| `ByteTrackerTest` | 4 | Stable IDs across frames; ID retention through occlusion; new ID for a new vehicle; lost-track expiry |
| `YoloSegPostProcessorTest` | 2 | Parses a segmentation head, builds a cropped mask; undoes letterbox padding for non-square images |
| `IndianPlateValidatorTest` | 8 | Standard, Delhi-style, BH series, unknown state, incomplete plate, empty, special-issue |
| `VehicleColorAnalyzerTest` | 5 | Blue vs dark window, white, black, red with shadow, empty mask |
| `MaskTest` | 4 | Area, bbox, centroid, IoU, empty mask, crop |
| `VehicleDescriberTest` | 2 | No unsupported make/model claim; invalid plate is not guessed |
| `EngineBenchmarkTest` | 1 | Throughput smoke test that reports measured timings |
| `RealModelInferenceTest` | 1 | Real YOLOv8n-seg ONNX inference on `bus.jpg` |

Test doubles are confined to unit tests; no simulated detector output ships in
the app.

## Real model inference (verified on JVM)

`RealModelInferenceTest` runs the bundled YOLOv8n-seg ONNX model through ONNX
Runtime on `bus.jpg`:

```
MODEL inputs=[input] outputs=[output, onnx::Shape_356]
OUTPUT shape=[1, 116, 8400]
OUTPUT shape=[1, 32, 160, 160]
DETECTION Bus score=0.802 box=Box(left=13.12, top=230.51, right=800.66, bottom=739.54) mask=117x75 maskArea=5598
PASSED
```

This proves the model, preprocessing, post-processing and per-instance mask
generation on real pixels. It does not prove the Android runtime wrapper, which
requires a device.

## Android build (verified)

```powershell
gradle :app:assembleDebug :app:lintDebug
```

Result: **BUILD SUCCESSFUL**. `app/build/outputs/apk/debug/app-debug.apk`
(287,096,532 bytes, debug, all four ABIs, ONNX Runtime + bundled model).
Android lint: **0 errors, 49 warnings** (mostly dependency-update notices).

Manifest verification with `aapt dump permissions`:

```
package: com.roadlens.ai
uses-permission: name='android.permission.CAMERA'
permission: com.roadlens.ai.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
uses-permission: name='com.roadlens.ai.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
```

No `INTERNET`, no `ACCESS_NETWORK_STATE`, no storage or media permissions.
An earlier build showed that transitive libraries injected `INTERNET` and
`ACCESS_NETWORK_STATE`; they are now explicitly removed in the manifest and
the packaged APK was re-verified. Media-read permissions were removed as well,
because the document picker grants per-file access without them.

## Device acceptance matrix

No Android device or emulator is available in this environment. Every row is
**BLOCKED**; none may be marked passed from estimates.

| # | Scenario | Status | Metric to record |
|---|---|---|---|
| 1 | Daylight footage | BLOCKED | Detections, mask quality, FPS, latency |
| 2 | Night footage | BLOCKED | Same |
| 3 | Crowded traffic | BLOCKED | ID switches, missed tracks |
| 4 | Different vehicle colours | BLOCKED | Colour accuracy vs human label |
| 5 | Partially hidden vehicles | BLOCKED | Track survival |
| 6 | Moving camera | BLOCKED | Track stability |
| 7 | Stationary vehicles | BLOCKED | False positives |
| 8 | Blurred footage | BLOCKED | Detection drop-off |
| 9 | Different Indian plate layouts | BLOCKED | Exact-match OCR rate, unverified rate |
| 10 | Low-quality video | BLOCKED | Robustness |
| 11 | Interrupted processing | BLOCKED | No corrupted session files |
| 12 | Low-memory conditions | BLOCKED | OOM rate, recovery |

## Metric definitions (for when a device is available)

- **Detection quality:** precision/recall against hand-labelled frames.
- **Segmentation quality:** mask IoU against hand-labelled masks.
- **Tracking consistency:** ID switches and MOTA on a labelled clip.
- **OCR accuracy:** exact plate match after validation; unverified results counted separately.
- **Colour quality:** agreement with a human label, reported with the confidence band.
- **Latency/FPS:** measured end-to-end from the in-app counters (real timestamps, not estimates).
- **Memory:** Android Studio profiler / `dumpsys meminfo` peak during a 5-minute run.

## Known test gaps

- No labelled Indian traffic dataset.
- No model weights.
- No device/emulator.
- No instrumentation or screenshot tests.
