# Model assets

RoadLens AI does not ship pretrained model weights in this repository. Place a
compatible model here at build time:

```
app/src/main/assets/models/vehicle_seg.tflite
```

## Expected model interface

The current loader supports a YOLOv8/YOLO11-style instance segmentation model
exported to LiteRT/TFLite:

- Input: `[1, H, W, 3]`, NHWC, `FLOAT32` (0..1 normalised) or `UINT8`.
- Output 0: `[1, 4 + numClasses + 32, anchors]` (box, class scores, mask coefficients).
- Output 1: `[1, 32, 160, 160]` (mask prototypes).
- COCO class ids are mapped as: 2 car, 3 motorcycle, 5 bus, 7 truck. Custom
  models with extra vehicle classes require updating `YoloSegConfig` in
  `TfliteVehicleSegmenter.kt`.

If the file is missing, the app reports "Model not installed" and performs no
detection. It never displays simulated detections.

## Licence

Choose a model whose licence is compatible with your distribution. Ultralytics
YOLO weights are AGPL-3.0 (or a commercial licence); Apache-2.0 alternatives
exist. Record the model name, version, source and licence in
`docs/MODEL_SELECTION.md` and `docs/ATTRIBUTION.md` when you add weights.
