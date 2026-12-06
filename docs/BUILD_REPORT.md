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

## Addendum — Professional Camera Experience Overhaul (2026-12-06)

Commits: `0cec24f`, `3bc02ad` · Backup: `backup/pre-pro-overhaul-0aafbd9`
CI: run `47638020978` success · APK SHA-256:
`86D6CE9620C067430233924652E99542A77FCA5F896E73D7EB2C35ECFF5A31A2`

### Runtime-verified on POCO M3 Pro 5G this session
- PHOTO manual strip always visible (ISO/SHUTTER/EV/WB/FOCUS/FRAME); tapping a cell
  opens a compact adjustment bar; M-mode ISO applies live; EV-vs-metered chip
  computed correctly (e.g. −4.3 EV at ISO 100, 1/60 vs metered ISO 420, 1/14).
- Live histogram from a real bound `ImageAnalysis` use case (fallback retry without
  analysis if a device rejects the combination).
- VIDEO strip (RES/FPS/SHUT/ISO/WB/FOCUS/STAB); recording UI shows timer, growing
  file size, MIC status, PAUSE; RES/FPS/STAB cells disable while recording;
  a test recording saved successfully to `Movies/LUMICAM`.
- Camera LUT selector in PHOTO and VIDEO (LOOK chip): imported `.cube` library with
  favorites, built-in Apple Log 2 Restore, intensity slider, live thumbnail preview
  rendered from analysis frames with the actual LUT.

### Honest limitations added by this phase
- PHOTO LUT: applied to captured JPEGs. Live preview is a low-resolution thumbnail
  from analysis frames, not a full-screen GPU preview.
- VIDEO LUT: preview-only. Recorded video is explicitly labelled as ungraded;
  no GL/MediaCodec grading pipeline exists yet.
- Stabilization: STD/ENHANCED select the hardware
  `CONTROL_VIDEO_STABILIZATION_MODE_ON` request for the recording pipeline when the
  device reports it; SOFTWARE stabilizes the preview only and is labelled as such.
  Recorded software stabilization is not implemented. OIS support is reported from
  device characteristics (not claimed otherwise).
- Focus peaking is computed from analysis-frame luminance gradients and shown only
  in MF; it needs the user to enable PEAK + analysis binding.
- AF points remain a software visualization of the active metering region (Android
  exposes no physical AF point coordinates on this device).

## Addendum — Complete Camera UI Redesign (2026-12-06)

Commits: `e0ea688`, `3fbcfa4` · Backup: `backup/pre-ui-redesign-6af0334`
CI: run `47643053881` success · APK SHA-256:
`2C2C6996A8042ADE7003AC3AE7C1DA4F6838AD0B808273952E9C0CFFA66C699F`

### Layout changes (verified on POCO in this session)
- Preview is full-bleed (`FILL_CENTER`): no letterbox black bars, no forced zoom.
- One compact top information block per screen; secondary tools (GRID/GUIDE/AF PTS/
  HIST/PEAK/FOCUS PULL/FLASH) live in a single TOOLS popover, off by default.
- AF point grid off by default; only the active focus bracket (color = real AF
  state) is always shown.
- Manual strips are borderless text columns with amber underline; PHOTO hides
  ISO/SHUTTER cells in AUTO and P per shooting mode.
- Focus pull scale + SET A/B/PULL/STOP appear only when FOCUS PULL is enabled
  from TOOLS.
- LUT selection is a compact bottom tray (cards, intensity, APPLY/CANCEL,
  live preview thumbnail) instead of a large panel; PHOTO applies on capture,
  VIDEO remains preview-only and labelled as such.
- Tab bar slimmed to 48dp; top bars respect status-bar insets.

### Remaining limitations
- Landscape is not specially adapted (app remains portrait-locked).
- PHOTO LUT live preview is an analysis-frame thumbnail, not full-screen GPU.
- Recorded software stabilization and recorded video LUT remain unimplemented
  (hardware EIS path and preview-only labels as documented above).
