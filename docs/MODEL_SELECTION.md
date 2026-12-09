# Model selection and research report

Status: candidate evaluation. No benchmark numbers are claimed as verified on
the target device. Values marked "verify" must be measured before a model is
selected for release.

## Requirements

1. Per-instance segmentation of vehicles (not just boxes).
2. Real-time or near-real-time on mid-range Android hardware.
3. Small download and RAM footprint.
4. Licence compatible with the chosen distribution model.
5. Offline operation.

## Vehicle detection and instance segmentation

| Candidate | Size / accuracy | Licence | Android path | Advantages | Limitations |
|---|---|---|---|---|---|
| YOLOv8n-seg / YOLO11n-seg (Ultralytics) | Nano class; COCO benchmarks are vendor-reported - verify | AGPL-3.0 or commercial | Export to TFLite; LiteRT | Best tooling, single model gives boxes + masks, easy to parse | AGPL is a real distribution constraint; exports must be validated |
| RTMDet-Ins (OpenMMLab) | Tiny/small variants; benchmarks in model zoo - verify | Apache-2.0 | ONNX -> TFLite/ONNX Runtime | Permissive licence, strong mask head | Conversion and post-processing are more work |
| Mask R-CNN MobileNetV2 (TF Model Garden) | Larger/slower - verify | Apache-2.0 | Native TFLite | Ready-made TFLite, permissive | Slower on mobile, heavier memory |
| MediaPipe Image Segmenter (DeepLab) | Lightweight | Apache-2.0 | MediaPipe/LiteRT | Fast, easy | Semantic, not per-instance - does not meet the requirement |
| MobileSAM | Promptable segmenter | Apache-2.0 | ONNX/TFLite | Good masks | Needs prompts; not a vehicle detector |

**Decision for v0.1:** a model-agnostic YOLO-seg interface. YOLOv8n-seg ONNX weights are bundled and were verified on the JVM (Bus, 0.802 confidence, 117x75 mask). **Caveat:** the weights are AGPL-3.0. If the app must ship under a permissive licence, RTMDet-Ins or a Mask R-CNN export is the fallback; swapping weights requires only replacing the asset.

## Tracking

| Candidate | Licence | Notes |
|---|---|---|
| ByteTrack | MIT | Two-stage association; chosen. Implemented in Kotlin. |
| SORT | MIT | Simpler; weaker through occlusion |
| DeepSORT | GPL-3.0 | Re-identification adds a heavy embedding model; not needed for session tracks |

## OCR and number plates

| Candidate | Licence | Notes |
|---|---|---|
| ML Kit Text Recognition | Proprietary binary, free | On device; no confidence exposed. Chosen for v0.1. |
| Tesseract4Android | Apache-2.0 | Offline, tunable, larger and weaker on scene text |
| PaddleOCR | Apache-2.0 | Strong, but heavy for this hardware |

**Plate detection:** no licence-compatible Indian plate detector was available
offline. v0.1 uses an OpenCV region proposer plus format validation; a small
trained detector on an open plate dataset is the planned upgrade.

**Indian format validation** is deterministic and unit tested: state codes,
RTO range, standard series and Bharat (BH) series. Missing characters are never
inferred.

## Runtime

| Candidate | Licence | Notes |
|---|---|---|
| ONNX Runtime (Android + JVM) | MIT | Chosen; same model verified on both targets |
| LiteRT / TensorFlow Lite | Apache-2.0 | Superseded; no export toolchain was available |

## Supporting libraries

| Library | Licence | Use |
|---|---|---|
| OpenCV | Apache-2.0 | Image processing, plate proposal, mask utilities |
| Jetpack Compose / AndroidX | Apache-2.0 | UI |
| CameraX | Apache-2.0 | Camera input |
| kotlinx.serialization | Apache-2.0 | Local session JSON |
| DataStore | Apache-2.0 | Settings |

## Selection criteria that still need evidence

- Mask mAP on Indian traffic footage (no dataset available yet).
- Inference latency on a mid-range device.
- APK size and peak RAM with the chosen weights.
- Quantisation loss (FP32 vs FP16 vs INT8).

Until those are measured, no model is declared "best". The app architecture
accepts any compatible YOLO-seg `.tflite` export.
