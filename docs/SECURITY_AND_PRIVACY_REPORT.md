# Security and privacy report

Updated: 2026-12-09

## Scope and threat model

RoadLens AI is a vehicle-analysis tool, not a surveillance system. Primary
risks considered:

1. Covert capture (camera or microphone running without the user knowing).
2. Plate data being linked to owners, addresses or identities.
3. Analysis data leaving the device.
4. Retained data the user cannot find or delete.
5. Malicious or malformed input video.
6. Memory exhaustion from large frames.

## Permissions

| Permission | Why | Notes |
|---|---|---|
| `CAMERA` | Live analysis | Requested at runtime; camera bound to the screen lifecycle |

Video import uses the Storage Access Framework document picker, which grants
per-file access without any storage or media permission. Verified in the
packaged APK with `aapt dump permissions`.

No `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, foreground service or
location. The app cannot upload data even if a library wanted to. Transitive
libraries injected `INTERNET` and `ACCESS_NETWORK_STATE` in an earlier build;
both are explicitly removed in `AndroidManifest.xml` (`tools:node="remove"`)
and the final APK was re-verified.

## Data flows

- Camera frames -> bitmap -> on-device inference -> overlay and local session.
- Video file -> sampled frames -> same pipeline.
- Plate text -> format validation only. No owner lookup, no address, no
  identity database, no VAHAN-style service.
- Export happens only when the user invokes Android's create-document picker.

## Storage

- Sessions: `filesDir/sessions/*.json` (app-internal, sandboxed).
- Snapshots: `filesDir/snapshots/*.png`.
- Settings: DataStore preferences.
- Deletion: per-session and "delete all" both remove JSON and referenced
  snapshots permanently.

## Findings

| ID | Finding | Severity | Status |
|---|---|---|---|
| F-01 | No network permission; no upload path | - | Pass - verified in the packaged APK with aapt |
| F-02 | No background camera: camera is bound to the composable lifecycle and only analyses after Start | - | Pass |
| F-03 | Plate data is never joined to an owner or address | - | Pass |
| F-11 | Manifest merger injected `INTERNET` and `ACCESS_NETWORK_STATE` from transitive libraries | High if unnoticed | Fixed with `tools:node="remove"`; APK re-verified |
| F-04 | Snapshots are stored unencrypted in app-internal storage | Medium | Accepted for v0.1: Android app sandbox protects them; device-level encryption applies at rest. Encrypting snapshots is future work. |
| F-05 | Exported JSON can contain plate text and colours | Medium | User-initiated only; export is explicit. UI notes the evidence limits. |
| F-06 | Annotated bitmaps are not always recycled promptly | Medium | GC reclaims them; processing width is capped by the performance mode. A bitmap pool is future work. |
| F-07 | ML Kit is a proprietary binary dependency | Low | Free and on-device; it does not require network for Latin recognition. Documented in attribution. |
| F-08 | Model weights are AGPL-3.0 (Ultralytics YOLOv8n-seg) | Legal | Open: the app now bundles them; distribution must comply with AGPL or the weights must be replaced |
| F-09 | Video decoding uses Android's `MediaMetadataRetriever` | Low | Platform-hardened decoder; no custom parser. Malformed files fail gracefully. |
| F-10 | Session files are plain JSON and readable on a rooted device | Low | Consistent with the tool's non-sensitive nature; no covert data. |

## Controls for the user

- Overlay toggles for masks, boxes, IDs, plates and trails.
- Per-session delete and delete-all with confirmation dialogs.
- JSON export to a user-chosen location.
- Processing mode (performance / balanced / accuracy) and sensitivity.
- Model status is visible; no detection is shown when the model is absent.

## Explicit non-goals

- No automatic vehicle-owner identification.
- No connecting plates to personal addresses or identities.
- No permanent individual movement profiles; track IDs are session-scoped and
  reset each run.
- No hidden recording or background capture.

## Residual risks

- App-internal files are protected by the OS sandbox, not app-level encryption.
- If a device is rooted or shared, exported or stored plate text is readable.
- OCR can misread a plate; the app labels unverified results and never
  completes missing characters.

## Verification status

The manifest and packaged permissions were verified against the built APK with
`aapt dump permissions` (see `docs/TESTING_REPORT.md`). Runtime verification of
camera lifecycle, storage and deletion flows is pending hardware availability.
