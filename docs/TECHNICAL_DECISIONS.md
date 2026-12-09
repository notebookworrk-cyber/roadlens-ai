# Technical decisions

Each decision records the context, the choice and its consequences. Decisions
can be revisited, but not silently.

## TD-001 - Native Android (Kotlin + Compose) instead of Flutter

- **Context:** CameraX, LiteRT, OpenCV Android bindings, ML Kit and MediaMetadataRetriever are Android-native. Flutter would require platform channels for the whole inference path.
- **Decision:** Build a native Android app with Kotlin and Jetpack Compose.
- **Consequences:** Direct access to camera and inference APIs; no cross-platform reuse. Acceptable because the product is Android-first.

## TD-002 - Minimal module split

- **Context:** The build machine has 2 cores and 8 GB RAM, and every module adds Gradle overhead.
- **Decision:** Two modules: `:app` (Android) and `:core:engine` (pure Kotlin/JVM). The engine holds all algorithms that can be tested without Android.
- **Consequences:** Clean testability boundary without a seven-module build. Feature packages inside `:app` keep UI separation.

## TD-003 - Manual dependency injection

- **Context:** Hilt/KSP adds build time and annotation processing for a small app.
- **Decision:** An `AppContainer` created by the `Application`, with ViewModels constructed through the `viewModel { }` initializer.
- **Consequences:** Explicit graph, fast builds, no code generation. More constructor plumbing in screens.

## TD-004 - LiteRT/TFLite as the on-device runtime

- **Context:** Candidates were LiteRT, ONNX Runtime Mobile and MediaPipe.
- **Decision:** Use LiteRT (`org.tensorflow:tensorflow-lite`), with XNNPACK and the GPU delegate when available.
- **Consequences:** Broad Android support and simple `.tflite` deployment. ONNX Runtime remains a future option if a model is only available as ONNX.

## TD-005 - Model-agnostic YOLO segmentation post-processing

- **Context:** Pretrained model availability changes; the app must not be locked to one vendor.
- **Decision:** `YoloSegPostProcessor` parses the standard YOLOv8/YOLO11 segmentation head (`[4 + classes + 32, anchors]` plus `[32, 160, 160]` prototypes). Class ids are mapped explicitly.
- **Consequences:** Any compatible export can be dropped into `assets/models/`. Custom classes require a small mapping change. No weights are bundled, so inference quality is unverified until a model is supplied.

## TD-006 - ByteTrack-style tracking implemented in-house

- **Context:** ByteTrack is MIT-licensed, but a Kotlin/Android port still has to be integrated and maintained.
- **Decision:** Implement a two-stage IoU association tracker with an 8-dimensional Kalman box filter and Hungarian assignment. Tracks survive `maxTimeLost` frames of occlusion.
- **Consequences:** No external native dependency; behaviour is unit-testable. It is a ByteTrack-style implementation, not a byte-for-byte port.

## TD-007 - ML Kit text recognition for OCR

- **Context:** Candidates were ML Kit, Tesseract4Android and PaddleOCR.
- **Decision:** Use ML Kit Latin text recognition. It runs on device and is free.
- **Consequences:** Good general text accuracy with a proprietary binary dependency. ML Kit does not expose confidence values, so the UI reports "not provided by OCR engine" instead of inventing a percentage. Tesseract remains a swappable implementation behind `OcrEngine`.

## TD-008 - Classical plate proposal instead of a trained plate detector

- **Context:** No licence-compatible Indian plate detector was available offline, and training is impossible on this hardware.
- **Decision:** Use an OpenCV Sobel/morphology/contour proposer, run OCR on candidates, and rely on Indian format validation to reject noise.
- **Consequences:** Works without extra weights but is less robust than a trained detector. This is documented as a limitation and a future upgrade.

## TD-009 - JSON file store instead of Room

- **Context:** Session history is small, append-only data. Room would add KSP and a schema to maintain.
- **Decision:** Serialize sessions with kotlinx.serialization to app-internal JSON files; snapshots are PNG files; settings use DataStore.
- **Consequences:** Simple, inspectable, deletable. No queries or migrations. If the library grows large, Room should replace this.

## TD-010 - No network permission

- **Context:** Privacy is a core product requirement.
- **Decision:** The manifest declares only camera and media-read permissions. No `INTERNET`, no foreground service, no background camera.
- **Consequences:** The app cannot upload anything, intentionally. Export is user-driven through Android's document picker.

## TD-011 - Render analysed frames instead of overlaying a live PreviewView

- **Context:** Aligning a Compose/Canvas overlay with a PreviewView surface requires transform matching and is a common source of misplaced masks.
- **Decision:** Display the analysed frame bitmap (with overlays drawn in bitmap coordinates) as the "live" view.
- **Consequences:** Overlays align exactly, but the visible rate equals the processing rate (measured FPS is shown). A smoother preview with an aligned overlay is a future improvement.

## TD-012 - No annotated MP4 export in v0.1

- **Context:** MediaCodec + MediaMuxer encoding is a substantial separate pipeline.
- **Decision:** Export session JSON (and keep annotated preview/keyframes in the app). MP4 annotation export is on the roadmap.
- **Consequences:** No annotated video file yet; this is stated in the UI and documentation rather than implied.

## TD-013 - Session snapshots use the last analysed frame

- **Context:** The session summary is built after processing stops.
- **Decision:** Crop each tracked vehicle from the last available analysed frame and store a PNG.
- **Consequences:** Some vehicles may have left the scene and get no snapshot. A per-track best-frame buffer is future work.

## TD-014 - ONNX Runtime instead of LiteRT (supersedes TD-004)

- **Context:** No TFLite export toolchain was available, but a real YOLOv8n-seg ONNX export could be downloaded and verified. ONNX Runtime ships both a JVM artifact (for verification) and an Android artifact.
- **Decision:** Run YOLOv8n-seg through ONNX Runtime on Android (`onnxruntime-android`), and verify the same model on the JVM in an integration test.
- **Consequences:** Real inference was proven on the JVM (Bus, 0.802 confidence, 117x75 mask). The identical post-processor consumes the Android output. LiteRT is no longer used. ONNX Runtime adds native libraries, raising the APK to 287 MB debug.

## TD-015 - Bundle YOLOv8n-seg weights

- **Context:** The user wants the app usable on a phone, not just an inference scaffold.
- **Decision:** Bundle `vehicle_seg.onnx` (13.8 MB) from the `mobilint/YOLOv8n-seg` Hugging Face repository.
- **Consequences:** The app can detect vehicles without extra setup. The weights are AGPL-3.0, so distribution obligations must be resolved (see `docs/ATTRIBUTION.md`). Replacing them with permissive weights only requires swapping the asset.

