# ROADLENS AI — Model Selection Report (SCOUT)

**Date:** 2026-12-09 · **Target:** Vivo T2x 5G (Dimensity 6020, 6 GB RAM, Android 13) · **Budget:** free/open-source only
**Honesty rule:** every number carries its source. Where no primary source publishes a figure (notably FPS *on the T2x itself*, and Indian-plate accuracy for the recommended OCR), it is marked **ESTIMATE** or **UNKNOWN** — do not quote it as a benchmark.

## 0. Recommendation table

| Component | Recommended pick | Size | Licence | Benchmark + source | Expected on T2x |
|---|---|---|---|---|---|
| Vehicle detect + instance seg | **YOLO11n-seg** (`yolo11n-seg`, `imgsz=416`, `w8a32`) | ~11.6 MB FP32 (.pt, arithmetic estimate); ~3 MB INT8 `.tflite` (estimate by analogy to YOLO26n LiteRT docs: FP32 10.0 MB → w8a32 2.9 MB) | **AGPL-3.0** (code + weights) | COCO val2017: **mAPbox 38.9, mAPmask 32.0**; 2.9 M params; 9.8 GFLOPs; CPU ONNX 65.9 ± 1.1 ms — [Ultralytics YOLO11 docs](https://docs.ultralytics.com/models/yolo11) | **ESTIMATE 8–15 FPS** at 416 px w/ GPU delegate; 3–6 FPS CPU-only at 640 px. **Must measure on-device.** |
| Tracking | **ByteTrack** (hand-ported Kotlin, IoU + Kalman) | No model file (pure algorithm, ~KB of code) | **MIT** (verified on repo page) | MOT17: **80.3 MOTA, 77.3 IDF1, 63.1 HOTA**, 30 FPS on a V100 GPU (detector + tracker; GPU figure is *not* a phone figure) — [arXiv:2110.06864](https://arxiv.org/abs/2110.06864) / [GitHub](https://github.com/ifzhang/ByteTrack) | Tracker cost negligible vs detector; **ESTIMATE <1 ms/frame** for ≤10 tracks on CPU |
| Plate detector | **YOLO11n (detection-only) fine-tuned on Indian plates**, 2nd stage after vehicle crop | Same nano scale (~3 MB INT8 est.) | AGPL-3.0 (same trap as YOLO11n-seg) | No published Indian-plate mAP for a stock model — **UNKNOWN**; must train/measure | Runs only on tracked-vehicle crops, every Nth frame |
| Plate OCR | **ML Kit Text Recognition v2, bundled Latin** (`com.google.mlkit:text-recognition:16.0.1`) | A few MB in APK (Google publishes no exact figure — **UNKNOWN**) | Google ML Kit Terms (free, closed-source SDK) | **No published Indian-plate accuracy — UNKNOWN.** Nearest evidence: YOLOv8 + EasyOCR ANPR 87.3% on Devanagari–Latin mixed Indian plates (cloud/T4 system, *not* ML Kit, *not* on-device) — [IRJIET 2026](https://irjiet.com/article_file/IRJIET1050851780017649.pdf) | Fast on-device (147 ms median on a 1400×1420 receipt photo in a side-by-side test — [Dynamsoft](https://www.dynamsoft.com/codepool/making-an-android-ocr-application-with-tesseract.html)); plate crops are far smaller, so per-plate OCR should be well under that |
| Colour | **No ML model** — mask sampling + HSV histogram / k-means, OpenCV | — | Apache-2.0 (OpenCV) | n/a (deterministic algorithm) | Negligible |
| Inference runtime | **LiteRT (formerly TFLite)**, `CompiledModel` API, GPU delegate w/ CPU fallback | Runtime ~a few MB; Play-services variant smaller | Apache-2.0 | Phone latencies measured by Ultralytics for sibling YOLO26n-seg (640 px, w8a32): Pixel 10 CPU 53.1 ms / GPU 51.5 ms; Xiaomi 17 GPU 18.0 ms — [Ultralytics LiteRT docs](https://docs.ultralytics.com/integrations/litert) | See FPS estimate above |

## 1. Vehicle detection + instance segmentation

### 1.1 Head-to-head (COCO val2017, single-model single-scale, 640 px)

| Model | mAPbox 50–95 | mAPmask 50–95 | Params | FLOPs | Speed CPU ONNX | Source |
|---|---|---|---|---|---|---|
| **YOLO11n-seg** | **38.9** | **32.0** | 2.9 M | 9.8 GFLOPs* | **65.9 ± 1.1 ms** | [Ultralytics YOLO11 docs](https://docs.ultralytics.com/models/yolo11) |
| YOLOv8n-seg | 36.7 | 30.5 | 3.4 M | 12.6 GFLOPs | 96.1 ms | [Ultralytics YOLOv8 README](https://huggingface.co/Ultralytics/YOLOv8/blob/main/README.md) |

\*Docs table says 9.8 GFLOPs; the Hugging Face mirror says 10.4. Minor doc inconsistency — use 9.8 (official docs page, read 9 Dec 2026).

**Reading:** YOLO11n-seg beats YOLOv8n-seg on both box (+2.2) and mask (+1.5) mAP, with fewer parameters (2.9 M vs 3.4 M), ~22% fewer FLOPs, and ~31% faster CPU ONNX time. No accuracy reason to pick v8n-seg; the only reason would be familiarity / older tutorials.

### 1.2 File sizes — verified vs estimated
- Ultralytics **does not publish `.pt` or `.tflite` file sizes** in its model tables — only params/FLOPs.
- **Arithmetic estimates:** FP32 weights ≈ params × 4 bytes → YOLO11n-seg ≈ 11.6 MB; INT8 ≈ params × 1 byte → ≈ 2.9 MB.
- **Verified anchor:** Ultralytics LiteRT export page publishes measured `.tflite` sizes for sibling nano model YOLO26n (detection): FP32 **10.0 MB**, `w8a32` **2.9 MB**, static INT8 **3.1 MB** — [LiteRT export docs](https://docs.ultralytics.com/integrations/litert). YOLO11n-seg should land in the same ballpark; **measure after your own export**.
- **FP16:** no FP16 LiteRT export — `quantize=16` raises an error; the GPU delegate runs FP32 models in half precision by default (same page).

### 1.3 Alternatives considered
- **RT-DETR:** credible in general, **not recommended** — no nano-scale *segmentation* variant comparable to `*-seg`, transformer attention heavier on a mid-range phone CPU, no verified mobile-seg numbers found. Revisit only if detection-only accuracy becomes the bottleneck.
- **MobileNet-based segmentation (DeepLabV3+ MobileNet, MediaPipe):** viable for *semantic* segmentation, but they do not do *instance* segmentation out of the box — extra clustering/tracking logic needed to split touching vehicles. More work for a worse fit.
- **YOLO26n-seg:** newest Ultralytics family (NMS-free head; LiteRT docs written around it, with real phone latencies). **Not the primary pick yet:** seg accuracy table not verified in this pass, ecosystem/tutorials thinner. Keep as a stretch experiment *after* the YOLO11 pipeline works — the LiteRT export path is identical, so swapping is cheap.

### 1.4 FPS on the Vivo T2x — estimate with method
No source publishes YOLO11n-seg FPS on a Dimensity 6020. Do not claim one.
- Ultralytics' CPU ONNX figure (65.9 ms) is on a desktop/server CPU, not a phone.
- Closest *phone* anchor: YOLO26n-seg (same nano scale, 640 px, w8a32) measured by Ultralytics — Pixel 10 CPU 53.1 ms (~19 FPS), Xiaomi 17 GPU 18.0 ms (~55 FPS), Dimensity 9500 phone CPU 77.8 ms — [LiteRT docs, "Measured Performance"](https://docs.ultralytics.com/integrations/litert). Those are 2025–26 flagships with 3 nm chips and 12 GB RAM.
- The T2x's Dimensity 6020 (2× Cortex-A76 @ 2.2 GHz + 6× A55, Mali-G57 MC2) is several tiers below those. At 640 px it will be materially slower than the Pixel 10's 53 ms.
- **Mitigation:** export at `imgsz=416` (FLOPs scale ~quadratically: 416²/640² ≈ 0.42×) or 320 px, use `w8a32`, and use the GPU delegate. That is how the **8–15 FPS estimate** is reached. CPU-only at 640 px, expect single digits.
- **Action:** first on-device measurement (640 vs 416 vs 320, CPU vs GPU delegate) is the single most important validation. Run detection every 2nd–3rd frame and let ByteTrack interpolate — standard practice, halves the effective cost.

### 1.5 Gaps to record
1. **COCO has no `auto-rickshaw` class.** Phase 1: map autos to `car`/`motorcycle` or ignore; Phase 2: fine-tune with an auto class.
2. **Export host gotcha (verified):** LiteRT export fails on Windows and Linux ARM64 — *"LiteRT export only supported on Linux x86 and macOS."* Lucky's dev machine is Windows — **export via WSL2 or Google Colab**. ([LiteRT docs, Limitations](https://docs.ultralytics.com/integrations/litert))

### 1.6 Android compatibility
- **LiteRT:** first-class (`.tflite`, Kotlin `CompiledModel` API, GPU delegate). ✅
- **ONNX Runtime Mobile:** works (export `format=onnx`), but seg post-processing (NMS + 32 mask coefficients × prototypes) must be hand-written in Kotlin. ⚠️
- **NCNN:** works via `pnnx` conversion; fastest CPU claims, but C++/JNI integration. ⚠️

## 2. Multi-object tracking — ByteTrack

**How it works:** tracking-by-detection, no neural network of its own. Each frame it takes the detector's boxes with confidence scores and splits them into high-score and low-score sets. High-score boxes are matched to existing tracks first (Kalman-filter motion prediction + IoU/Hungarian matching); then low-score boxes — which other trackers throw away — get a second matching round against unmatched tracks, recovering occluded vehicles instead of dropping them and spawning a new ID. Unmatched tracks are kept alive briefly in case the vehicle reappears; unmatched detections start new tracks.

- **Benchmark:** MOT17 test — **80.3 MOTA, 77.3 IDF1, 63.1 HOTA**, 30 FPS on a single V100 GPU (includes the YOLOX detector — *not* a phone number). MOT20: 77.8 MOTA. Pedestrian benchmarks; vehicle tracking on road video is generally *easier*, but no published ByteTrack vehicle-only score exists — **UNKNOWN for vehicles specifically**.
- **Licence:** **MIT** — verified on the repo page.
- **CPU cost:** trivial next to the detector. **ESTIMATE <1 ms/frame** for ≤10 vehicles on a phone CPU. No separate model, no GPU needed.
- **Android implementation:** no official Kotlin ByteTrack exists. Options in order: (1) **Recommended: port it yourself in Kotlin (~200–300 lines)** — `Track` class, two-round matching, track birth/death counters; a pure-IoU version is ~100 lines and good enough for a first build. (2) Reference: original Python repo; Roboflow's `trackers` library (Apache-2.0) as a *specification*, Python only. (3) Prototyping only: `model.track(..., tracker="bytetrack.yaml")` in Python validates behaviour on test videos before porting.
- **Alternative:** **OC-SORT** (similar cost, slightly better under occlusion/non-linear motion). ByteTrack is the default; OC-SORT is the fallback if ID switches prove bad.

## 3. Indian number-plate detection + OCR (on-device)

### 3.1 Comparison

| Engine | Licence | Size | On-device? | Indian-plate accuracy evidence | Verdict |
|---|---|---|---|---|---|
| **ML Kit Text Recognition v2 (bundled Latin)** | Google ML Kit Terms — free, closed-source SDK | "A few MB" in APK (Google publishes no exact figure — **UNKNOWN**) | Yes, offline; API 21+; `com.google.mlkit:text-recognition:16.0.1` | **None published for Indian plates — UNKNOWN** | ✅ **Primary OCR.** Zero ML integration work (one Gradle dep), free, offline, fastest to ship. |
| **Tesseract 5 (tesseract4android)** | Apache-2.0 | `eng.traineddata` (fast) **~4 MB**; standard ~15 MB — [Dynamsoft](https://www.dynamsoft.com/codepool/making-an-android-ocr-application-with-tesseract.html) | Yes, offline, CPU | **None published — UNKNOWN** | Fallback only. No neural text *detector*; documented as struggling on photographs; slower in side-by-side (235 ms vs ML Kit 147 ms median). |
| **EasyOCR** | Apache-2.0 | Weights **~93.7 MiB**; PyTorch dep ~500 MB install; ~1 GB resident RAM/process — [CompanyView](https://companyview.io/software/easyocr) / [ImageToTable](https://imagetotable.ai/blog/tesseract-vs-easyocr-2026) | Technically yes, practically **no on a 6 GB phone** | Best *published* Indian evidence: YOLOv8 + EasyOCR ANPR **87.3%** on Devanagari–Latin mixed plates (cloud/T4) — [IRJIET 2026](https://irjiet.com/article_file/IRJIET1050851780017649.pdf); WPOD-Net + EasyOCR **93.01%** for detecting "IND" on HSRP plates (HSRP detection, not full plate reading) — [Grenze 2022](https://thegrenze.com/pages/servej.php?fn=519_1.pdf&name=A%20Novel%20Approach%20to%20Detect%20Indian%20High%20SecurityRegistration%20Plates&id=1240&association=GRENZE&journal=GIJET&year=2022&volume=8&issue=2) | ❌ **Not for v1 on-device.** Reference for achievable accuracy and laptop-side baseline. |
| **PaddleOCR (PP-OCRv6)** | Apache-2.0 (code + weights) | PP-OCRv6-small det **9.4 MiB** + rec **20.2 MiB** (ONNX); tiny tier det 1.88 MB + rec 4.53 MB — [Hugging Face](https://huggingface.co/42ailab/PaddleOCR-ONNX) | Yes via ONNX Runtime Mobile (hand-written det→rec pipeline in Kotlin) | General-text: PP-OCRv6-medium **86.2% detection H-mean, 83.2% recognition accuracy** (PaddleOCR in-house set) — [HF model card](https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_det_onnx/blob/main/README.md). **Indian-plate figure: UNKNOWN.** | ✅ **Upgrade path / open-source alternative.** Best accuracy-per-MB of the open options; tiny tier (~6 MB total) fits a phone. Cost: build the pipeline yourself. Do in v2 if ML Kit under-performs. |
| **WPOD-NET** (plate *detector*) | **UNKNOWN — licence not verified; check the repo before use** | Small CNN (~few MB; unverified) | Yes in principle (needs conversion) | 93.01% HSRP-detection *with* EasyOCR (2022 paper, narrow task, still images) | ❌ **Do not build v1 on it.** Research-era detector (2018), stale tooling; a fine-tuned YOLO11n plate detector is strictly easier to ship through the same LiteRT pipeline. |

### 3.2 Recommended pipeline (concrete)
1. **Plate-region detector:** fine-tune **YOLO11n (detection-only)** on Indian plate images — start from COCO weights, one class `plate`. Training data: own phone photos + public Indian-plate datasets (verify licence per dataset). Run **only on the tracked vehicle's box crop**, every Nth frame (e.g. every 5th frame, or when the vehicle is large/close).
2. **Crop prep (OpenCV, on-device):** crop with ~10% padding → upscale 2–3× → grayscale → CLAHE contrast → adaptive threshold / unsharp mask → perspective correction from the plate quad if skewed. Feed *that* to OCR, never the raw frame.
3. **OCR:** **ML Kit Text Recognition v2 (bundled Latin)** on the prepared crop. Keep per-word confidences.
4. **Validation (regex, no ML):** accept only strings matching Indian formats (§3.3); auto-correct common confusions *only* inside a valid pattern (`0`↔`O`, `1`↔`I` in letter positions, `5`↔`S`); require the same reading on ≥2 frames of the same track before locking the plate into the vehicle card (temporal voting — the cheapest accuracy win in the system).
5. **Fallback/upgrade:** if ML Kit accuracy on a 100-plate test set is < ~85% exact-match, swap step 3 for **PP-OCRv6-tiny via ONNX Runtime Mobile** and re-measure. Keep EasyOCR on the laptop as the offline reference scorer.

### 3.3 Indian plate formats to validate against
- **Standard private:** `SS DD SS NNNN` — 2-letter state code (e.g. `DL`, `MH`, `UP`), 2-digit RTO code, 1–2-letter series, 4-digit number. Letters **I and O are not used** (to avoid confusion with 1 and 0).
- **Bharat series (BH):** `YY BH #### XX` — 2-digit registration year, `BH`, 4-digit number, 2 letters (e.g. `26 BH 9876 AB`). Notified by MoRTH, G.S.R. 594(E), 26 Aug 2021 — [PIB](https://www.pib.gov.in/PressReleasePage.aspx?PRID=1749764&reg=3&lang=2).
- **Accept, don't reject:** commercial (yellow plate), EV (green plate), two-wheelers (often two-line plates — join lines), HSRP (`IND` + hologram; strip `IND`, don't read it as part of the number), older single-series-letter plates, RTO codes with letter suffixes.
- **Suggested regexes:** standard `^[A-Z]{2}\s?\d{1,2}\s?[A-Z]{1,2}\s?\d{4}$`; BH `^\d{2}\s?BH\s?\d{4}\s?[A-Z]{1,2}$`. Normalise by stripping spaces before storing; keep the spaced display form.

## 4. Vehicle colour estimation (short)

**No ML model needed.** Use the segmentation mask:
1. Erode the mask (~10–15%) to drop edge pixels (background bleed, plate, trim).
2. Exclude non-body pixels: windows/windshield (low saturation + high value, or very dark), tyres (near-black, bottom region), shadows (very low value), plate rectangle (known from §3). A simple HSV gate does this.
3. Sample remaining body pixels (a few hundred) — median HSV, or k-means (k=2–3), largest cluster centre.
4. Map to ~10 named colours (White, Silver/Grey, Black, Red, Blue, Yellow, Green, Brown/Beige, Orange, Maroon) by nearest distance in HSV space (hue weighted most; low-saturation → White/Silver/Black/Grey by value).
5. **Temporal smoothing:** majority vote across frames via the ByteTrack ID — colour reported is the vote over the track, not a single frame.
6. **Library:** OpenCV Android (`Imgproc`, `Core.kmeans`). Cost negligible (downscaled mask crop).
- **Honest limit:** silver vs white vs light grey are frequently confused under Indian daylight/dust — report confidence (cluster share) and show the runner-up when close.

## 5. Inference runtime for Android

| Runtime | Model format | GPU / accel | Kotlin ease | Licence | Verdict |
|---|---|---|---|---|---|
| **LiteRT (ex-TFLite)** | `.tflite` | GPU delegate (OpenCL), vendor NPU runtimes (Qualcomm, **MediaTek**, Samsung, Google Tensor) in 2.3 | Best: official Kotlin `CompiledModel` API, CameraX samples, Ultralytics Flutter plugin runs it on Android out of the box | Apache-2.0 | ✅ **Primary.** Runtime Ultralytics targets for Android (export + measured phone benchmarks). |
| **ONNX Runtime Mobile** | `.onnx` | NNAPI execution provider in prebuilt Android package; XNNPACK CPU | Good: official Android AAR, Java/Kotlin API; seg post-processing is DIY | MIT (widely documented; **re-verify in the repo LICENSE before publishing**) | Fallback. Best home for the PaddleOCR upgrade and models that won't convert to `.tflite`. Don't carry two runtimes in v1. |
| **NCNN** | Own `.param` + `.bin` (via `pnnx`) | Vulkan GPU; **no NPU backend**; hand-written ARM NEON CPU kernels | Hardest: C++ + JNI, no official Kotlin API, no Ultralytics support | BSD-3-Clause | ❌ Not for v1. Fastest-on-CPU reputation is real, but integration cost is highest and worst fit for a student project. Revisit only if LiteRT CPU/GPU both disappoint on the T2x *and* NDK time exists. |

**Recommendation — LiteRT, primary.** (1) Ultralytics' Android target; (2) GPU delegate + MediaTek NPU path fit the T2x's silicon; (3) Kotlin-first API and largest Android tutorial base; (4) Apache-2.0, no copyleft.

## 6. Licence traps
1. **Ultralytics YOLO (code *and* weights): AGPL-3.0.** Stated on the YOLO11 docs page ("YOLO11 models are provided under AGPL-3.0 and Enterprise licenses"). AGPL-3.0 is copyleft *with a network clause*: distribute the app — or let people use it over a network — and you must make the corresponding source available under AGPL-3.0. Closed-source commercial ROADLENS would need Ultralytics' paid Enterprise licence. **Recommendation: keep ROADLENS open-source** (whole-repo AGPL-3.0 is simplest for a learning project; get a second opinion before any commercial use).
2. **Everything else in the recommended stack is permissive or free:** ByteTrack MIT, LiteRT Apache-2.0, OpenCV Apache-2.0, PaddleOCR Apache-2.0, Tesseract/EasyOCR Apache-2.0, NCNN BSD-3-Clause, ONNX Runtime MIT. The AGPL risk comes from YOLO alone.
3. **ML Kit is the exception in the other direction:** free, but *not* open-source — Google ML Kit Terms, closed SDK. Acceptable for a learning project; the PaddleOCR swap removes the last proprietary piece.
4. **Datasets:** any Indian-plate training images carry their own licences — verify each dataset's terms before training; a model fine-tuned on non-commercial data can inherit restrictions. No specific dataset is endorsed here — none was licence-verified.
5. **This section is research, not legal advice.**

## 7. Recommended stack (summary)

```
Camera (CameraX) → YOLO11n-seg (LiteRT .tflite, w8a32, imgsz=416)
  → NMS + mask assembly (Kotlin)
  → ByteTrack (hand-ported Kotlin, MIT) → persistent vehicle IDs
  → per vehicle: colour (OpenCV mask sampling, §4)
  → per vehicle, every Nth frame: YOLO11n plate detector on vehicle crop
       → OpenCV crop prep → ML Kit Text Recognition v2 → regex validate
       → temporal vote across frames → plate string
  → Vehicle card: { track_id, class, box, mask, colour (+confidence),
                    plate (+confidence, frames_voted), first_seen, last_seen }
```

**Phase order:** (1) YOLO11n-seg + LiteRT + live boxes/masks, measure FPS at 640/416/320; (2) ByteTrack port + vehicle cards; (3) colour; (4) plate detector + ML Kit OCR + validation; (5) PaddleOCR swap only if measured ML Kit accuracy disappoints.

## 8. What to measure first (validation checklist)
- [ ] On-device latency of `yolo11n-seg` `.tflite` (FP32 vs w8a32 vs INT8) at 640/416/320, CPU vs GPU delegate, on the T2x — replace the §1.4 estimate.
- [ ] mAP drop after INT8 quantisation on own road footage (validate the exported model with `yolo val`).
- [ ] ByteTrack ID-switch count on a 2-minute road clip.
- [ ] Plate OCR: build a 100-plate test set (own photos, varied light/angle/distance) and record ML Kit exact-match % — this number does not exist in the literature; only measurement fills it.
- [ ] Peak RAM during continuous inference (Android Profiler) — no published mobile RAM figure found; budget a few hundred MB as a planning figure and verify.

## Sources (all URLs verified 2026-12-09)
- Ultralytics YOLO11 models/benchmarks: https://docs.ultralytics.com/models/yolo11
- Ultralytics LiteRT export, quantisation sizes, phone latencies, Windows-export limitation: https://docs.ultralytics.com/integrations/litert
- YOLOv8n-seg benchmarks: https://huggingface.co/Ultralytics/YOLOv8/blob/main/README.md
- ByteTrack paper: https://arxiv.org/abs/2110.06864 — repo (MIT): https://github.com/ifzhang/ByteTrack
- ML Kit: https://developers.google.com/ml-kit/guides
- Tesseract vs ML Kit on Android (sizes, timings): https://www.dynamsoft.com/codepool/making-an-android-ocr-application-with-tesseract.html
- OCR landscape/licences: https://textdet.com/guides/open-source-ocr
- EasyOCR weight/RAM: https://companyview.io/software/easyocr and https://imagetotable.ai/blog/tesseract-vs-easyocr-2026 (secondary sources)
- PaddleOCR PP-OCRv6 sizes/licence: https://huggingface.co/42ailab/PaddleOCR-ONNX ; accuracy: https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_det_onnx/blob/main/README.md ; repo: https://github.com/WandyYing/PaddleOCR
- Indian ANPR (YOLOv8+EasyOCR, 87.3%): https://irjiet.com/article_file/IRJIET1050851780017649.pdf
- HSRP/WPOD-Net+EasyOCR (93.01%): https://thegrenze.com/pages/servej.php?fn=519_1.pdf&name=A%20Novel%20Approach%20to%20Detect%20Indian%20High%20SecurityRegistration%20Plates&id=1240&association=GRENZE&journal=GIJET&year=2022&volume=8&issue=2
- BH-series format (MoRTH/PIB): https://www.pib.gov.in/PressReleasePage.aspx?PRID=1749764&reg=3&lang=2
- Vivo T2x 5G specs: https://www.vivo.com/in/products/param/t2x-5g
- ONNX Runtime NNAPI EP: https://onnxruntime.ai/docs/build/eps.html
- NCNN: https://grasppy.com/radar/repo/Tencent/ncnn/ and https://www.francisokafor.com/tools/ncnn
- LiteRT licence (Apache-2.0): https://www.opensourcedrop.com/tools/google-ai-edge/LiteRT

**Items explicitly NOT verified (do not present as fact):** exact `.pt`/`.tflite` MB for `yolo11n-seg` (estimated only); any FPS figure on the Vivo T2x (estimated only); Indian-plate accuracy for ML Kit, Tesseract, or PaddleOCR (unknown — measure it); WPOD-NET's licence; ONNX Runtime's MIT licence (re-verify in-repo); mobile RAM footprint of the seg model; YOLO26n-seg accuracy (not used for the recommendation).
