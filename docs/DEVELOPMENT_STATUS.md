# ROADLENS AI — Development Status (CLOCKWORK tracker)

**Updated:** 2026-12-09 · **Owner:** CLOCKWORK
**Statuses:** NOT STARTED · IN PROGRESS · BLOCKED · REVIEW · COMPLETED
**Rule:** no task is marked COMPLETED without evidence (file, measurement, or test output).

## Phase summary

| Phase | Name | Status | Evidence / note |
|---|---|---|---|
| 01 | Project Discovery | COMPLETED | Environment audit run 2026-12-09 on this VM (see below); `docs/TECHNICAL_DECISIONS.md` D10 |
| 02 | Model Research | COMPLETED | `docs/MODEL_SELECTION.md` — SCOUT report with sourced benchmarks; GUARD review in `docs/SECURITY_AND_PRIVACY_REPORT.md` |
| 03 | Application Foundation | IN PROGRESS | T01 done (CI route chosen); T02 scaffold complete, awaiting first CI build + on-device check (REVIEW) |
| 04 | Vision Engine | NOT STARTED | Depends on Phase 03 + first model export |
| 05 | Tracking | NOT STARTED | Depends on Phase 04 |
| 06 | Number Plate Intelligence | NOT STARTED | Depends on Phase 04; needs plate training data (licence-checked) |
| 07 | Vehicle Analysis | NOT STARTED | Depends on Phase 04 + 05 |
| 08 | User Experience | NOT STARTED | Depends on Phases 03–07 |
| 09 | Optimisation | NOT STARTED | Needs real-device measurements (T2x) |
| 10 | Release | NOT STARTED | Needs Phases 03–09 + GUARD release audit |

## Phase 01 evidence (COMPLETED)
Environment audit, run 2026-12-09 on the VM (Ubuntu 24.04.5 LTS, 4 vCPU, 7.8 GB RAM, 137 GB free disk):
- **Present:** Python 3.12.3 + NumPy 1.26.4, Git 2.43, Node 24.22.1, internet (Hugging Face + Google reachable).
- **Missing:** Java/JDK (none), Android SDK (no `~/Android/Sdk`, no `ANDROID_HOME`), Gradle, adb, OpenCV, ONNX Runtime.
- **Constraint:** VM RAM ~92% used at check time (~620 MB free) — heavy local model work on this VM needs care.

## Phase 02 evidence (COMPLETED)
- SCOUT model-selection report with a recommendation table, head-to-head benchmarks, licence analysis and a validation checklist — `docs/MODEL_SELECTION.md`. Every number cites a source; estimates and unknowns are labelled.
- GUARD security/privacy review — `docs/SECURITY_AND_PRIVACY_REPORT.md` (8 non-negotiables + release audit list).
- Decisions recorded — `docs/TECHNICAL_DECISIONS.md` (D1–D13).

## Task tracker (Phases 03–10)

| # | Task | Phase | Owner | Status | Acceptance criteria | Notes / dependency |
|---|---|---|---|---|---|---|
| T01 | Install Android Studio + SDK + JDK 17 on Pavilion laptop (or set up GitHub Actions CI build) | 03 | DEV | COMPLETED | `.github/workflows/android.yml` exists; Lucky chose CI on 2026-12-09. First real build check = CI run on push to main (no SDK on this VM, so local verification was impossible) | **B1 resolved by decision** — see D14 |
| T02 | Create Android project (Kotlin, Compose, CameraX, Room, LiteRT deps) | 03 | DEV | REVIEW | Scaffold complete: `settings.gradle.kts`, version catalog, `app/build.gradle.kts` (Compose BOM 2024.12.01, CameraX 1.4.0, Navigation 2.8.5, Room 2.6.1, DataStore 1.1.1, LiteRT 2.3.0, ML Kit 16.0.1), manifest (camera + READ_MEDIA_VIDEO, no location), 7-screen navigation, Home (real Room counts + asset checks), Live Camera (real CameraX preview, Start/Pause/Resume/Stop, snapshot, FPS from frame timestamps), Video Lab picker, DataStore Settings, Room sessions, vision interfaces as NOT IMPLEMENTED stubs. **Not yet verified:** app launching on T2x / preview working — needs a green CI build + install on the phone | Depends on T01 (done). CI is the first build check. |
| T03 | Export `yolo11n-seg` to LiteRT `.tflite` (w8a32, imgsz=416) via WSL2/Colab | 04 | DEV | NOT STARTED | `.tflite` file exists; `yolo val` run on exported model; size recorded (replaces estimate) | LiteRT export unsupported on native Windows — use WSL2/Colab (TECHNICAL_DECISIONS D11) |
| T04 | Live detection + segmentation on camera feed (boxes, masks, labels, FPS meter) | 04 | DEV | NOT STARTED | Masks render on live preview; measured FPS at 640/416/320, CPU vs GPU delegate, recorded on T2x | Depends on T02, T03; this measurement replaces the 8–15 FPS estimate |
| T05 | NMS + mask assembly in Kotlin; detection every 2nd–3rd frame | 04 | DEV | NOT STARTED | Correct masks at 416 px; no frame drops from post-processing | Depends on T04 |
| T06 | Port ByteTrack to Kotlin; persistent track IDs + vehicle cards | 05 | DEV | NOT STARTED | ID-switch count measured on a 2-min road clip; same vehicle keeps one ID across frames | Depends on T04; validate logic in Python (`model.track`) first |
| T07 | Colour estimation (mask sampling, HSV/k-means, temporal vote) | 07 | DEV | NOT STARTED | Colour + confidence on vehicle cards; matches visual check on 20 test vehicles | Depends on T06 |
| T08 | Collect/licence-check Indian plate training images; fine-tune YOLO11n plate detector | 06 | SCOUT+DEV | NOT STARTED | Dataset licences recorded; fine-tuned model exists; mAP measured on a held-out set | No dataset is licence-verified yet — do not train on unverified data |
| T09 | Plate crop prep (OpenCV) + ML Kit OCR + regex validation + temporal voting | 06 | DEV | NOT STARTED | Exact-match % measured on a 100-plate test set (own photos, varied light/angle/distance) | Depends on T06, T08; if exact-match < ~85%, trigger PaddleOCR swap (MODEL_SELECTION §3.2 step 5) |
| T10 | Vehicle Explorer, Details, Session History (Room), Settings screens | 08 | DEV | NOT STARTED | All 7 screens navigable; sessions persist, delete-one/delete-all/auto-expire work | Depends on T02, T06, T07, T09 |
| T11 | Video Laboratory (import via system picker, timeline, annotated export) | 08 | DEV | NOT STARTED | Imported video processes end-to-end; annotated export writes only to user-chosen location | Depends on T04–T06; enforce type checks + size/duration caps (GUARD §6) |
| T12 | Performance modes (Performance/Balanced/Accuracy) + real FPS/latency display | 09 | DEV | NOT STARTED | Three modes switch resolution/stride/delegate; displayed FPS matches measured values | Depends on T04; never fabricate measurements |
| T13 | Test matrix (day/night, crowded, occlusion, moving camera, low memory, interrupted processing, plate layouts) | 09 | GUARD | NOT STARTED | Test report with measured detection/segmentation/tracking/OCR/latency/memory numbers | Depends on T04–T11; run on the T2x |
| T14 | GUARD release audit (permissions, airplane-mode network check, storage, export, import, model licences) | 10 | GUARD | NOT STARTED | All audit items in `docs/SECURITY_AND_PRIVACY_REPORT.md` pass with evidence | Depends on T13 |
| T15 | Release build (APK/AAB) + install instructions + known limitations + roadmap | 10 | CLOCKWORK | NOT STARTED | APK exists, installs on T2x, tested; docs complete | Depends on T14; do not report an APK as complete unless it exists and was tested |

## Phase 03 evidence (IN PROGRESS)
- **T01 COMPLETED 2026-12-09:** Lucky chose the GitHub Actions CI build route. Workflow: `.github/workflows/android.yml` (JDK 17 Temurin, Gradle 8.11.1 via `gradle/actions/setup-gradle@v4`, `gradle assembleDebug`, debug APK uploaded as artifact, 30-day retention). No `gradlew` wrapper jar is committed, so CI installs Gradle; local builds use Android Studio or `gradle wrapper`.
- **T02 REVIEW 2026-12-09:** scaffold written (see T02 row above). Cannot be marked COMPLETED until the CI build is green and the APK is installed and opened on the T2x — this VM has no Android SDK, so no local build verification was possible.

## Blockers
- **B1 — No Android toolchain (RESOLVED BY DECISION, 2026-12-09).** Lucky chose GitHub Actions CI (D14). This VM still cannot build Android locally — that is expected and by design; CI is the build machine. If CI fails, the failure log is the next diagnostic input.
- **B2 — No measured numbers yet.** T2x FPS, INT8 mAP drop, ML Kit plate accuracy and peak RAM are all unmeasured (labelled ESTIMATE/UNKNOWN in MODEL_SELECTION.md). First measurements (T04, T09, T13) close them; do not quote estimates as benchmarks.
- **B3 — COCO has no auto-rickshaw class.** Phase 1 maps autos to car/motorcycle or ignores them; fine-tuning (T08) is the real fix.

## Decisions log (pointer)
All technical decisions live in `docs/TECHNICAL_DECISIONS.md` (D1–D13). New decisions must be added there with date, evidence and source — never silently change a decision in code.
