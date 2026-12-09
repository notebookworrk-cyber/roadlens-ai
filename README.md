# ROADLENS AI

Real-time mobile vehicle intelligence: point a phone camera at traffic and the
app detects individual vehicles, segments their shapes, tracks them across
frames, reads visible Indian number plates, estimates body colours and
produces structured vehicle cards — all on-device.

Inspired by Chris Oh's "Computer Vision 101" reel (instance segmentation of
passing traffic with YOLO). Built as a learning project by Lucky.

**Status: Phase 03 — Application Foundation.** The app skeleton builds and
installs; the vision engine is not wired yet (Phase 04).

## What works now (Phase 03)

- **Home dashboard** — real session/vehicle counts from the local database,
  real model status (checks whether the `.tflite` files are bundled yet).
- **Live Camera** — working CameraX preview, Start / Pause / Resume / Stop,
  snapshot capture to the app cache, and an FPS counter wired to real frame
  timestamps. Vehicle counter stays 0 until tracking lands (Phase 05).
- **Video Lab** — real system video picker; processing arrives in Phase 08.
- **Vehicle Explorer / Details** — navigation destinations with honest empty
  states; cards arrive with tracking (Phase 05).
- **Session History** — real Room database; sessions are saved on Stop,
  delete-one / delete-all work.
- **Settings** — DataStore-backed: inference resolution (320/416/640),
  performance mode, detection sensitivity, overlay toggles, privacy controls
  (auto-expire, delete all).

## What is explicitly NOT built yet

- No detection, segmentation, tracking, plate OCR or colour estimation.
  The vision interfaces (`ai.roadlens.vision`) are stubs that throw
  `NotImplementedError` with the phase that will implement them — nothing
  fakes a detection or invents an FPS number.

## Stack

Kotlin + Jetpack Compose + CameraX · LiteRT 2.3.0 (`CompiledModel` API, GPU
accelerator) · YOLO11n-seg (Phase 04) · ByteTrack, Kotlin port (Phase 05) ·
ML Kit Text Recognition v2 (Phase 06) · Room + DataStore (local-only).

Full decisions and model evidence: [`docs/TECHNICAL_DECISIONS.md`](docs/TECHNICAL_DECISIONS.md),
[`docs/MODEL_SELECTION.md`](docs/MODEL_SELECTION.md),
[`docs/DEVELOPMENT_STATUS.md`](docs/DEVELOPMENT_STATUS.md),
[`docs/SECURITY_AND_PRIVACY_REPORT.md`](docs/SECURITY_AND_PRIVACY_REPORT.md).

## Build — GitHub Actions (the build route)

No Android SDK is needed on your machine. Every push to `main` builds a
debug APK in the cloud:

1. Push to `main` (or open a PR).
2. GitHub → **Actions** → **Android CI** → run `Build debug APK`.
3. Download the `roadlens-debug-apk` artifact (kept 30 days).
4. Install on the test phone (Vivo T2x):
   ```sh
   adb install app-debug.apk
   ```
   or copy the APK to the phone and tap it (allow "Install unknown apps"
   for the file manager / browser once).

## Build — local (Android Studio)

1. Android Studio Ladybug+ (2024.2.1 or newer), JDK 17.
2. Open this folder, let Gradle sync (Gradle 8.11.1, AGP 8.7.3, Kotlin 2.0.21).
3. Run on a physical device (API 26+). The camera needs a real phone —
   the emulator preview is not representative.

## Privacy

On-device by default (see `docs/SECURITY_AND_PRIVACY_REPORT.md`): all
inference runs locally; the camera runs only in the foreground after Start;
no frames, plate text or location leave the phone; tracking IDs are
session-scoped; sessions are stored locally with delete controls. No
plate-to-identity linking, ever.

## Licence

AGPL-3.0 — see [`LICENSE`](LICENSE). YOLO models are AGPL-3.0, so ROADLENS
stays open-source. (Research, not legal advice — re-review before any
commercial use.)

## Roadmap

10 phases, tracked in `docs/DEVELOPMENT_STATUS.md` — Phase 04 (vision
engine: first live YOLO11n-seg inference + measured FPS on the T2x) is next.
