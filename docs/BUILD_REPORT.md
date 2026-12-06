# LUMICAM — Build Report (Overhaul)

Date: 2026-12-06
Commits: `e793ce6` (overhaul), `90496f2` (HDR range fix)
CI: GitHub Actions run `47625727399` — **success** (`assembleDebug -x test -x lint`)
APK: `C:\Users\User\Downloads\LUMICAM-debug.apk`
SHA-256: `D8CC64775F3BE1912C08BA4532E7623F13656BD2850F7B6B66F002ACB7FB5D61`
Backup branch: `backup/pre-overhaul-24670f4`

## Implemented and compile-verified

- Four-section shell PHOTO / VIDEO / COLOR / GALLERY; black/graphite + amber theme; no Liquid Glass in the new UI.
- Photo: AUTO/P/S/M, ISO, shutter presets, EV, WB presets, AF-S/AF-C/MF, flash, aspect 4:3/16:9/1:1 (center-crop), resolution tiers, RAW, RAW+JPEG (one Camera2 session), 3-frame HDR bracket+merge, single-frame Night, timer, watermark, JPEG quality.
- Manual controls apply live via Camera2 `CaptureRequestOptions` — no camera rebind for ISO/shutter/WB/AF/focus/FPS.
- Tap-to-focus; real AF state from `TotalCaptureResult`; multi-point bracket overlay driven by that state (no invented green points).
- Video: record/pause/resume/stop, audio, resolution, FPS (checked against device ranges), bitrate, duration + remaining-storage estimate, manual ISO/shutter/WB/focus, shutter-angle readout, focus pull A→B, stabilization modes.
- COLOR: image import/auto-load latest photo, exposure/contrast/saturation/temperature/tint/highlights/shadows/sharpness/grain, original profiles, `.cube` import/library/delete/intensity, Apple Log asset, graded save to MediaStore, apply grade to next capture.
- GALLERY: MediaStore grid, filter, photo detail, in-app video playback, metadata, share, delete (with Android 11+ delegated-delete fallback).

## Runtime-verified on POCO M3 Pro 5G

Nothing in this overhaul is runtime-verified yet. The POCO was not attached over ADB
during this session (`adb devices` empty). Must be installed and tested manually:

1. Uninstall previous `com.lumicam` (CI debug key changes every run).
2. Copy `LUMICAM-debug.apk` to the phone and install via File Manager →
   “Install without scanning” → fingerprint/PIN.
3. Grant camera/microphone/media permissions.
4. Test: preview FOV (no forced zoom), tap-to-focus + AF overlay colors, M-mode ISO/shutter,
   RAW and RAW+JPEG files open in a DNG viewer, HDR output, video record/pause/resume
   with audio, focus pull, COLOR save, gallery delete/share.

## Known limitations (honest)

- Android does not expose physical AF point coordinates; overlay is a software
  visualization of the active focus region.
- S mode uses the last metered ISO (Android stills do not offer true shutter-priority AE).
- Night is single-frame processing, not multi-frame stacking.
- Recorded software EIS and recorded LUT/LOG processing are not implemented; LOG-like
  profiles are software color transforms, not sensor LOG.
- Audio level meter is standby-only (CameraX does not expose the recording audio session).
- Focus peaking and live histogram are not in this build (no bound ImageAnalysis).
- Peak cameras/lens switching beyond CameraX logical cameras is not exposed on the POCO.
- App stays portrait-locked, including Cinema.
