# ROADLENS AI — Technical Decisions

**Project:** ROADLENS AI — real-time mobile vehicle intelligence (Android)
**Owner:** CLOCKWORK (orchestrator) · **Date:** 2026-12-09 · **Status:** Phase 01–02 complete, Phases 03–10 not started
**Target test device:** Vivo T2x 5G (MediaTek Dimensity 6020, 6 GB RAM, Mali-G57 MC2, Android 13)
**Dev machine:** HP Pavilion laptop, Windows, i7-6500U, 8 GB RAM

Every decision below is dated and sourced. Where a figure is an estimate it is labelled as such.

## D1 — App stack: Kotlin + Jetpack Compose + CameraX
- **Decision:** Native Android, Kotlin, Jetpack Compose UI, CameraX for camera.
- **Why:** Best access to camera, GPU delegate and LiteRT Kotlin APIs; no compelling reason found for Flutter (would add a second runtime and JNI complexity for the CV pipeline).
- **Source:** team judgement on the mission brief; revisit only if a concrete Flutter advantage appears.

## D2 — Inference runtime: LiteRT (primary), ONNX Runtime Mobile (fallback)
- **Decision:** LiteRT (formerly TFLite), `CompiledModel` Kotlin API, GPU delegate with CPU fallback.
- **Why:** Only runtime with an official, documented Ultralytics export path (`format="litert"`, FP32/w8a32/INT8) and published phone latencies; Apache-2.0; MediaTek NPU path fits the T2x's Dimensity 6020.
- **Fallback:** ONNX Runtime Mobile (MIT — re-verify in-repo before publishing) for the PaddleOCR upgrade path. Do not carry two runtimes in v1.
- **Source:** https://docs.ultralytics.com/integrations/litert

## D3 — Detection + segmentation: YOLO11n-seg, LiteRT w8a32, imgsz=416
- **Decision:** `yolo11n-seg`, exported to `.tflite` with `w8a32` quantisation, input size 416 px.
- **Evidence:** COCO val2017 mAPbox 38.9, mAPmask 32.0; 2.9 M params; 9.8 GFLOPs; CPU ONNX 65.9 ± 1.1 ms — beats YOLOv8n-seg on both box (+2.2) and mask (+1.5) mAP with fewer params and ~31% faster CPU time. Source: https://docs.ultralytics.com/models/yolo11
- **Size:** FP32 .pt ≈ 11.6 MB (arithmetic estimate: params × 4 bytes); INT8 `.tflite` ≈ 3 MB (estimate by analogy to published YOLO26n LiteRT sizes: FP32 10.0 MB → w8a32 2.9 MB). Ultralytics does not publish `.tflite` sizes — **measure after export**.
- **FPS on T2x: ESTIMATE 8–15 FPS** at 416 px with GPU delegate; 3–6 FPS CPU-only at 640 px. No source publishes YOLO11n-seg FPS on a Dimensity 6020. **First on-device measurement is the top validation task.**
- **Known gap:** COCO has no `auto-rickshaw` class. Phase 1: map autos to car/motorcycle or ignore; Phase 2: fine-tune with an auto class.

## D4 — Tracking: ByteTrack, hand-ported Kotlin
- **Decision:** ByteTrack (tracking-by-detection, IoU + Kalman, two-round high/low-score matching), ported to Kotlin (~200–300 lines). No separate model file.
- **Evidence:** MOT17 80.3 MOTA / 77.3 IDF1 / 63.1 HOTA (V100 GPU, detector included — not a phone figure). Licence MIT (verified on repo). Source: https://arxiv.org/abs/2110.06864, https://github.com/ifzhang/ByteTrack
- **Cost:** ESTIMATE <1 ms/frame for ≤10 tracks on phone CPU. Fallback if ID switches are bad: OC-SORT.

## D5 — Plate detection: second-stage YOLO11n (detection-only), fine-tuned on Indian plates
- **Decision:** Fine-tune YOLO11n (one class `plate`) on Indian plate images; run only on tracked-vehicle crops, every Nth frame.
- **Why:** Same LiteRT pipeline as D3; a research-era detector (WPOD-NET, licence unverified) is strictly harder to ship. No published Indian-plate mAP exists for a stock model — **UNKNOWN, must train and measure**.
- **Data rule:** verify the licence of every plate dataset before training on it.

## D6 — Plate OCR: ML Kit Text Recognition v2 (primary), PaddleOCR PP-OCRv6-tiny (upgrade path)
- **Decision:** ML Kit Text Recognition v2, bundled Latin (`com.google.mlkit:text-recognition:16.0.1`), on OpenCV-prepared plate crops (upscale 2–3×, CLAHE, perspective correction), with regex validation and temporal voting (same reading on ≥2 frames before locking).
- **Evidence:** No published Indian-plate accuracy for ML Kit — **UNKNOWN, must measure on a 100-plate test set**. Nearest published evidence: YOLOv8 + EasyOCR ANPR 87.3% on Devanagari–Latin mixed Indian plates (cloud/T4 system, not on-device). Source: https://irjiet.com/article_file/IRJIET1050851780017649.pdf
- **Upgrade trigger:** if ML Kit exact-match on the test set is < ~85%, swap to PP-OCRv6-tiny via ONNX Runtime Mobile (det 1.88 MB + rec 4.53 MB, Apache-2.0) and re-measure. EasyOCR is rejected for v1 on-device (weights ~93.7 MiB, ~1 GB resident RAM — does not fit a 6 GB phone); keep it as a laptop-side reference scorer. Tesseract is fallback only (slower, no scene-text detector).

## D7 — Colour: no ML model — mask sampling + HSV/k-means, OpenCV
- **Decision:** Erode the segmentation mask, exclude windows/tyres/shadows/plate via HSV gates, take median HSV or k-means (k=2–3) centre, map to a ~10-colour palette, majority-vote across the track.
- **Why:** Deterministic, negligible cost, same OpenCV dependency the plate prep already uses. Honest limit: silver vs white vs light grey are frequently confused — report confidence and a runner-up colour when close.

## D8 — Privacy architecture: on-device by default, local-only storage
- **Decision:** All inference local; no frame, plate text or location leaves the device without explicit per-action consent. Camera only in the foreground on the Live screen after Start, with a visible indicator. No plate-to-identity linking, no cross-session vehicle profiles, tracking IDs are session-scoped and discarded. Sessions stored locally (Room/SQLite) with delete-one / delete-all / auto-expire (suggested 30 days). Export only to a user-chosen location.
- **Detail:** `docs/SECURITY_AND_PRIVACY_REPORT.md`.

## D9 — Build route: Android Studio on the Pavilion laptop (primary); GitHub Actions CI (fallback)
- **Decision:** This VM cannot build Android (see D10). The realistic route is installing Android Studio + SDK on Lucky's HP Pavilion laptop. GitHub Actions (free for public repos) is the fallback for producing APKs without a local SDK.
- **Why:** The laptop is the dev machine; CI also gives reproducible builds. Do not attempt a full SDK install on this VM in this phase — it is not the machine that will carry the project.

## D10 — Discovery result: no Android toolchain on this VM (verified 2026-12-09)
- **Verified present:** Ubuntu 24.04.5 LTS, 4 vCPU, 7.8 GB RAM, 137 GB free disk, Python 3.12.3 + NumPy 1.26.4, Git 2.43, Node 24.22.1, internet access (Hugging Face, Google reachable).
- **Verified missing:** Java/JDK (none), Android SDK (no `~/Android/Sdk`, no `/opt/android*`, no `ANDROID_HOME`), Gradle, adb, OpenCV, ONNX Runtime.
- **Constraint noted:** VM RAM was ~92% used at check time (~620 MB free) — heavy local model work on this VM needs care; prefer Colab/WSL2 for exports.

## D11 — Model export host: WSL2 or Google Colab, not native Windows
- **Decision:** LiteRT export is not supported on Windows (Ultralytics docs: "LiteRT export only supported on Linux x86 and macOS"). Export `.tflite` files via WSL2 on the laptop or Google Colab, then copy to the project.
- **Source:** https://docs.ultralytics.com/integrations/litert (Limitations)

## D12 — Licence: keep ROADLENS open-source (AGPL-3.0)
- **Decision:** Ultralytics YOLO code and weights are AGPL-3.0 (stated on the YOLO11 docs page). A closed-source or commercial ROADLENS would need a paid Enterprise licence. Simplest safe route for a learning project: publish the whole repo open-source under AGPL-3.0.
- **Everything else in the stack is permissive or free:** ByteTrack MIT, LiteRT Apache-2.0, OpenCV Apache-2.0, PaddleOCR Apache-2.0, Tesseract/EasyOCR Apache-2.0, ONNX Runtime MIT (re-verify). ML Kit is the one proprietary piece (Google Terms, free) — the PaddleOCR swap removes it if a 100% open stack is ever wanted.
- **Note:** this is research, not legal advice. Re-review before any commercial use.

## D13 — Performance modes: Performance / Balanced / Accuracy
- **Decision:** Three user-selectable modes varying input resolution (320 / 416 / 640), detection stride (every 2nd–3rd frame with ByteTrack interpolation) and delegate (GPU vs CPU). Display real measured FPS and latency only — never fabricated numbers. If a feature is too demanding for the device, offer a lower-resolution option.

## D14 — Build route: GitHub Actions CI (decided 2026-12-09, supersedes D9's laptop-primary)
- **Decision:** Lucky chose the GitHub Actions CI build route (T01). The repo's `.github/workflows/android.yml` builds a debug APK on every push to `main` (JDK 17 Temurin, Gradle 8.11.1, `gradle assembleDebug`, APK uploaded as an artifact). No Android SDK is installed on this VM or required on the laptop; the laptop is no longer the build machine.
- **LiteRT pin (verified 2026-12-09):** `com.google.ai.edge.litert:litert:2.3.0` + `litert-gpu:2.3.0`, per Google's LiteRT Android quickstart (latest 2.3.2 exists, 2.3.0 is the documented quickstart version). 2.x line: `CompiledModel` API, minSdk 23, GPU accelerator bundled via `litert-gpu` (the 1.4.x `litert-gpu-api` split is gone). `minSdk` is set to 26 in `app/build.gradle.kts` (above the LiteRT 23 floor, modern CameraX/ML Kit surface).
- **Source:** https://developers.google.com/edge/litert/android (read 2026-12-09); workflow file in-repo.
