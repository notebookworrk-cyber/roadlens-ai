# ROADLENS AI — Security & Privacy Report (GUARD)

**Scope:** Learning / vehicle-analysis tool for the user's own phone (Vivo T2x 5G, Android). Not a surveillance system. No code exists yet — these are architecture rules to build to. Date: 2026-12-09.

## 1. On-device by default
- All inference runs locally: detection, instance segmentation, tracking, plate OCR, colour estimation.
- No frame, plate text, thumbnail, or location leaves the device without explicit, per-action user consent.
- Default mode is fully offline. The app must work with no network connection.
- No account, login, analytics, or crash reporting that includes frames, plates, or location by default. If added later, it needs separate consent and must exclude plate/frame data.

## 2. No covert operation
- Camera is active only on the Live screen, only after the user presses Start, and only while the app is visibly in the foreground.
- No background camera, no hidden recording, no recording while the app is minimised or the screen is off.
- Show a clear, persistent in-app recording indicator while the camera is active, in addition to the OS camera indicator.
- Stopping the session, leaving the Live screen, or closing the app must stop the camera immediately.

## 3. No plate-to-identity linking
- A plate is never linked to an owner name, address, phone number, or any identity lookup.
- No lookup against vehicle registries, databases, or online services.
- No permanent per-vehicle movement profiles. Do not build a history of where a specific plate has been seen across sessions.
- Tracking IDs are random, session-scoped, and discarded when the session ends. The same vehicle in a later session gets a new ID.

## 4. Data storage — local only
- Storage is local-only: Room/SQLite on the device. No cloud sync, no server backup by default.
- Stored per session: session metadata (date/time, duration, source — live camera or imported video), vehicle cards (tracking ID, vehicle type, colour estimate, plate text if read, timestamps), and thumbnails.
- Minimise what is stored: do not store full-resolution frames by default; store thumbnails only where needed for the session view.
- Encryption at rest: use EncryptedFile for exported/annotated files and consider SQLCipher for the local database — both are options to evaluate at implementation time, not yet verified in this codebase.
- Retention and delete controls the user must have:
  - Delete one session
  - Delete all sessions
  - Auto-expire old sessions (suggested default: 30 days, user-adjustable — confirm at implementation)
- Annotated video export only to a location the user explicitly chooses via the system picker/share sheet. No automatic export, no default upload destination.

## 5. Android permissions
- Required:
  - `CAMERA` — live detection only.
  - `READ_MEDIA_VIDEO` (Android 13+) — only for importing a video the user picks. No broad storage permission.
- Optional only:
  - `INTERNET` — only if a model download is offered, and only for that download. It must be optional; the app must work without it if models are bundled.
- Do not request location permission. The app does not need it.
- Runtime permission flow: ask at the point of use (camera when Start is pressed, media when Import is tapped), explain why in one line, and ask once.
- If denied: degrade gracefully — show what is unavailable, keep unrelated features (e.g. viewing past sessions) working, and offer a link to system Settings. Do not repeatedly re-prompt or block the app.

## 6. Input handling — video import
- Only process files the user picks via the system picker. Never auto-scan the gallery, media store, or device storage.
- Validate imported files before processing: check file type/extension and MIME type, and reject non-video files.
- Set explicit size and duration caps in code before release — do not process unbounded files.
- No auto-upload of imported videos, frames, or results.

## 7. Dependencies and models
- Check the licence of every dependency and model before adding it. Flag copyleft licences (e.g. AGPL) for review before use — do not assume a model or library is permissively licensed.
- Download models only from official sources, only when the user requests it, and verify checksums (e.g. SHA-256) before loading the model.
- Do not bundle or load models from unverified mirrors, forums, or re-uploads.
- Keep a list of models/dependencies, their sources, versions, and licences in the repo.

## 8. India context — DPDP Act 2023
- A number plate is personal data. Process it only for the stated purpose of the session (vehicle analysis), do not share or sell it, and delete it when the user deletes the session.
- This is a general principle only, not legal advice.

## Non-negotiables
1. Inference is on-device; nothing leaves the phone without explicit per-action consent.
2. Camera only in the foreground, on the Live screen, after Start, with a visible indicator.
3. No plate-to-identity linking and no cross-session vehicle profiles.
4. All session data is local-only, with delete-one, delete-all, and auto-expire controls.
5. No background recording, no gallery auto-scan, no auto-upload.
6. Only the permissions listed in §5, requested at point of use; denial degrades gracefully.
7. Models only from official sources with checksum verification; licences checked before use.
8. Annotated export only to a user-chosen location.

## Verify at release time
- Permission audit: confirm only the permissions in §5 are declared and requested, and no location permission is present.
- Network audit: confirm no network calls in the inference path — test detection, OCR, tracking, and history in airplane mode.
- Storage audit: confirm sessions, vehicle cards, and thumbnails are local-only, encryption is enabled as designed, and delete-one / delete-all / auto-expire all work.
- Export audit: confirm export writes only to the user-chosen location and does not upload.
- Import audit: confirm only system-picker files are processed, with type checks and size/duration caps enforced.
- Model audit: confirm model sources, checksums, versions, and licences are recorded and verified.
