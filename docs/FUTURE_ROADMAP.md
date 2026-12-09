# Future improvement roadmap

## Near term

1. Install the debug APK on a physical phone and run the device acceptance matrix; record real FPS, latency and RAM.
2. Replace the AGPL YOLOv8n-seg weights with permissively licensed or Indian-traffic fine-tuned weights.
3. Add instrumentation and screenshot tests for the seven screens.
5. Buffer the best frame per track for snapshots (instead of the last frame).
6. Recycle/pool bitmaps in the camera and overlay paths.

## Product

7. Annotated MP4 export (MediaCodec + MediaMuxer).
8. Background video processing with WorkManager and a visible notification.
9. Plate detection with a trained, licence-compatible model; perspective correction.
10. Optional vehicle make/model recognition only when confidence is supportable.
11. Vehicle explorer filters and per-vehicle timeline.
12. Accessibility pass (content descriptions, large text, contrast).

## Engineering

13. Replace the shared analyzer with per-screen instances and close lifecycle resources.
14. Room database if session volume grows.
15. ONNX Runtime Mobile backend for models that are not available as TFLite.
16. INT8/FP16 quantisation comparison with measured accuracy loss.
17. CI workflow: engine tests, Android lint, assembleDebug.
18. Encrypted storage for snapshots and exported data.

## Research

19. Compare RTMDet-Ins and YOLO-seg on Indian footage under a permissive licence.
20. Evaluate Tesseract vs ML Kit for Indian plate fonts.
21. Thermal and battery profiling on mid-range hardware.
