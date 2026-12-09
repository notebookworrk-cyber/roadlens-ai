# Attribution and third-party licences

RoadLens AI source: project licence undecided.

## Runtime dependencies

| Component | Licence | Use |
|---|---|---|
| AndroidX / Jetpack Compose / Material 3 | Apache-2.0 | UI |
| CameraX | Apache-2.0 | Camera input |
| DataStore | Apache-2.0 | Settings |
| Kotlin / kotlinx.coroutines / kotlinx.serialization | Apache-2.0 | Language and local JSON |
| LiteRT / TensorFlow Lite | Apache-2.0 | On-device inference (superseded by ONNX Runtime) |
| ONNX Runtime | MIT | On-device inference (Android AAR) |
| TensorFlow Lite GPU delegate | Apache-2.0 | Optional acceleration |
| OpenCV | Apache-2.0 | Image processing |
| ML Kit Text Recognition | Proprietary binary, free to use | On-device OCR |
| MediaMetadataRetriever | Android platform | Video decoding |

## Test dependencies

| Component | Licence |
|---|---|
| JUnit 4 | Eclipse Public License 1.0 |
| Google Truth | Apache-2.0 |
| kotlinx-coroutines-test | Apache-2.0 |

## Model weights

`app/src/main/assets/models/vehicle_seg.onnx`:

- Model: YOLOv8n-seg (COCO instance segmentation)
- Source: `mobilint/YOLOv8n-seg` on Hugging Face
- Licence: AGPL-3.0 (Ultralytics) or a commercial Ultralytics licence
- Changes made: none; exported ONNX file used as-is

Ultralytics YOLO models are AGPL-3.0 or commercial. Distributing them inside an
app may require the app to be AGPL-compatible, or a commercial licence.
