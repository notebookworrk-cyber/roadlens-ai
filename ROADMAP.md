# ROADLENS AI — Roadmap

**Goal:** a real Android app that turns a phone camera into a vehicle intelligence system — detect, segment, track, read Indian plates, estimate colours, produce vehicle cards and session history.
**Test device:** Vivo T2x 5G (Dimensity 6020, 6 GB RAM) · **Dev machine:** HP Pavilion laptop (Windows)
**Docs:** `docs/TECHNICAL_DECISIONS.md` (decisions D1–D13) · `docs/MODEL_SELECTION.md` (model evidence) · `docs/SECURITY_AND_PRIVACY_REPORT.md` (GUARD rules) · `docs/DEVELOPMENT_STATUS.md` (task tracker)

## The 10 phases

| Phase | Name | Status | What "done" means |
|---|---|---|---|
| 01 | Project Discovery | COMPLETED | Environment audited; toolchain gap found; decisions D1–D13 recorded |
| 02 | Model Research | COMPLETED | Model stack chosen with sourced evidence; privacy rules written |
| 03 | Application Foundation | NOT STARTED | Blank Compose app builds, installs on T2x, CameraX preview works |
| 04 | Vision Engine | NOT STARTED | Live YOLO11n-seg boxes + masks on camera feed; FPS measured on T2x |
| 05 | Tracking | NOT STARTED | ByteTrack ported; stable track IDs; vehicle cards exist |
| 06 | Number Plate Intelligence | NOT STARTED | Plate detector + ML Kit OCR + validation; accuracy measured on 100 plates |
| 07 | Vehicle Analysis | NOT STARTED | Colour estimation + structured appearance descriptions on cards |
| 08 | User Experience | NOT STARTED | All 7 screens; history; video lab; settings |
| 09 | Optimisation | NOT STARTED | 3 performance modes; test matrix run on T2x with real numbers |
| 10 | Release | NOT STARTED | Tested APK + GUARD audit passed + docs complete |

## First tasks (in order — do not skip ahead)

1. **T01 — Set up the toolchain (BLOCKED).** Install Android Studio + SDK + JDK 17 on the Pavilion laptop, OR set up a GitHub Actions CI build. This VM cannot build Android — no JDK/SDK/Gradle/adb exist here (verified 2026-12-09). Lucky's call: laptop install vs CI.
2. **T02 — Create the project.** Kotlin + Compose + CameraX + Room + LiteRT. Blank app that launches on the T2x with a working camera preview and the 7-screen navigation skeleton.
3. **T03 — Export the model.** `yolo11n-seg` → LiteRT `.tflite`, `w8a32`, `imgsz=416`, via WSL2 or Google Colab (LiteRT export does not work on native Windows). Record the real file size and run `yolo val`.
4. **T04 — First live inference + measurement.** Boxes + masks on the live feed, with a real FPS meter. Measure 640 vs 416 vs 320, CPU vs GPU delegate, on the T2x. This single measurement replaces the 8–15 FPS estimate and decides the default resolution.
5. **T05–T06 — Post-processing + ByteTrack.** NMS + mask assembly in Kotlin; port ByteTrack; vehicle cards with persistent IDs.
6. **T07 — Colour.** Mask sampling + HSV/k-means + temporal vote.
7. **T08–T09 — Plates.** Licence-check training images, fine-tune the YOLO11n plate detector, then crop prep + ML Kit OCR + regex + temporal voting; measure exact-match on 100 plates.
8. **T10–T11 — Screens + Video Lab.** Explorer, Details, History, Settings, Video Laboratory with annotated export.
9. **T12–T13 — Modes + test matrix.** Three performance modes; full test matrix on the T2x (day/night, crowded, occlusion, moving camera, low memory, plate layouts).
10. **T14–T15 — Audit + release.** GUARD release audit (permissions, airplane-mode network check, storage, export, import, licences), then a tested APK with install instructions.

## Dependencies (what blocks what)

```
T01 toolchain ──► T02 project ──► T04 live inference
                      │                 │
T03 model export ─────┘                 ▼
                                  T05 post-processing ──► T06 ByteTrack ──► T07 colour
                                                              │                  │
                                                              ▼                  ▼
                                              T08 plate training ──► T09 plate OCR
                                                              │                  │
                                                              └──────► T10/T11 screens + video lab
                                                                            │
                                                              T12 modes ──► T13 test matrix ──► T14 audit ──► T15 release
```

## Key technical facts (from Phase 02)
- **Stack:** CameraX → YOLO11n-seg (LiteRT w8a32, 416 px) → ByteTrack (Kotlin port, MIT) → colour (OpenCV, no ML) → YOLO11n plate detector → ML Kit OCR v2 → vehicle cards.
- **Licence:** YOLO is AGPL-3.0 → keep ROADLENS open-source. Everything else is permissive except ML Kit (free, closed SDK).
- **Known gaps:** COCO has no auto-rickshaw class; T2x FPS is an estimate (8–15 FPS) until measured; ML Kit Indian-plate accuracy is unknown until measured; exact `.tflite` size is an estimate (~3 MB) until exported.
- **Privacy (non-negotiable):** on-device by default; camera only in foreground after Start; no plate-to-identity linking; local-only storage with delete controls; no location permission.

## Exact next step
**Lucky decides T01: install Android Studio on the Pavilion laptop, or use GitHub Actions CI to build the APK?** Once that is decided, Phase 03 starts with T02 (create the project). Nothing in Phases 04–10 can start before T01 is resolved.

## What this run did NOT do (by design)
- No Android app code written. No model files downloaded. No GitHub repo created or pushed. No benchmarks invented — every number in `docs/MODEL_SELECTION.md` cites a source or is labelled ESTIMATE/UNKNOWN.
