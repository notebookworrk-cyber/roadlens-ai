# Performance report

Updated: 2026-12-09

## Measured

### JVM engine benchmark (development machine, not a phone)

Command: `gradle :core:engine:test --rerun-tasks`. Environment: Intel i7-6500U
(2 cores / 4 threads), 8 GB RAM, JDK 21, JVM 17 target.

| Workload | Result |
|---|---|
| Colour analysis, 640x480 masked frame (20k sample cap, k=3) | **73.24 ms/frame** |
| ByteTracker, 20 vehicles | **1.361 ms/frame** |
| Hungarian assignment, 50x50 cost matrix | **0.516 ms** |

These are honest but not representative of Android: the phone CPU is slower,
and ART/JIT differs from the desktop JVM. They identify colour analysis as the
dominant engine cost, which justifies its sampling cap and a future optimised
implementation.

### Build artifacts

- Debug APK: 287,096,532 bytes (all ABIs, ONNX Runtime native libraries and the
  13.8 MB model, no minification). Expected to shrink with ABI splits and R8.
- Engine unit test suite: 30 tests, including one real ONNX inference test.

## Instrumentation built into the app

- Live camera screen: measured FPS derived from real processing timestamps, per-frame latency from `SystemClock.elapsedRealtime`, vehicle count, analysed frame count.
- Video laboratory: progress, frames processed, last-frame latency, average latency written to the session record.
- Session records store total inference time and frames processed, so the history screen can show a measured average.

These numbers come from actual runs. On a device without the model, the app shows zero detections rather than invented ones.

## Performance modes

| Mode | Camera processing width | Video frame interval |
|---|---|---|
| Performance | 640 px | 1000 ms |
| Balanced | 960 px | 500 ms |
| Accuracy | 1280 px | 250 ms |

Downscaling happens before inference; video sampling is applied while decoding.
The inference model's own input size is fixed by the model file.

## Known hot spots (source-level analysis, not measured)

1. Per-frame `Bitmap` copies and ARGB buffers in the camera path.
2. Per-instance mask `Bitmap` creation in the overlay renderer.
3. `MediaMetadataRetriever.getFrameAtTime` decoding cost in the video lab.
4. Plate OCR is throttled (max 3 attempts per track, every 10 frames) because it is the most expensive stage.
5. k-means colour analysis runs on at most 8000 sampled masked pixels.

## Planned optimisations

- Bitmap/ByteBuffer pools and mask rendering without per-frame allocations.
- GPU delegate for the segmentation model where supported.
- Frame-skipping and adaptive resolution driven by measured latency.
- Background video processing via WorkManager with a foreground notification.

## Measurement plan

Required device: API 26+ Android phone, mid-range preferred. Record the device
model, Android version, model file hash, resolution, mode, FPS, p50/p95
latency, peak RAM and battery/thermal behaviour over five minutes. Results
must be labelled with the exact configuration.
