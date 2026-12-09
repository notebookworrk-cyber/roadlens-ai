# Model assets

`vehicle_seg.onnx` is a YOLOv8n-seg COCO instance-segmentation export from
Ultralytics, downloaded from the `mobilint/YOLOv8n-seg` Hugging Face repository.

## Model interface

- Input: `images` - `[1, 3, 640, 640]`, NCHW, float32, RGB, 0..1.
- Output 0: `[1, 116, 8400]` - 4 box values, 80 class scores, 32 mask coefficients.
- Output 1: `[1, 32, 160, 160]` - mask prototypes.
- COCO class ids used: 2 car, 3 motorcycle, 5 bus, 7 truck.

The parser derives class count, mask dimensions and prototype size from the
tensor shapes, so a compatible export with a different resolution still works.

## Licence

The weights are Ultralytics YOLOv8n-seg, licensed AGPL-3.0 (or a commercial
Ultralytics licence). Distributing an application that includes these weights
has AGPL obligations. Replace them with permissively licensed weights if that
is not acceptable. See `docs/ATTRIBUTION.md` and `docs/MODEL_SELECTION.md`.
