# Known limitations

1. **Bundled model is COCO-only.** It detects car, motorcycle, bus and truck.
   Scooters, auto-rickshaws and vans are not separate classes; Indian-traffic
   fine-tuning is future work.
2. **No on-device validation.** The Android app has not run on a phone in this
   environment. Camera, OCR, delegates and UI behaviour are implemented but
   runtime-unverified.
3. **No annotated MP4 export.** Sessions export as JSON; annotated frames are
   previewed in the app.
4. **Plate detection is heuristic.** OpenCV region proposals plus OCR and
   format validation are weaker than a trained plate detector, especially at
   night or low resolution.
5. **OCR confidence is unavailable.** ML Kit does not expose it, so the app
   shows "not provided by OCR engine" rather than a fabricated percentage.
6. **No make/model recognition.** It is reported as unknown unless a dedicated
   model is added.
7. **Colour estimation is heuristic.** Strong reflections, tinted glass and
   unusual lighting can bias it; confidence is reported.
8. **Snapshots are taken from the last analysed frame.** Vehicles that left
   earlier may have no snapshot.
9. **Video is sampled.** Default every 500 ms (Balanced), so very short
   appearances can be missed.
10. **Single shared analyzer.** Live camera and video processing must not run at
    the same time.
11. **JSON-file storage.** No database queries or migrations; large libraries
    will get slow.
12. **No instrumentation tests.** Only JVM unit tests of the engine exist.
13. **AGPL model licence.** The bundled YOLOv8n-seg weights are AGPL-3.0; the
    app's distribution licence must be made AGPL-compatible or the weights
    replaced before shipping.
14. **Large debug APK.** 287 MB with all ABIs, ONNX Runtime and no
    minification; release builds need ABI splits and R8.
15. **No release signing or release build.** Only a debug APK exists.
