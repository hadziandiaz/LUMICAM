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

## Addendum — Hardening round: LUT capture, flash, framing, AF (2026-12-06)

Commits: `0c6ba01`, `dc7bd6d` · Backup: `backup/pre-hardening-c0a87e3`
CI: runs `47649156524`, `47650894731` success · APK SHA-256:
`14279FCAC779F27E570D41179A49A57191D4D34F080CC3E9A108ECBBED78C1B7`
Root-cause analysis: `docs/BUG_ROOT_CAUSES.md`, design: `docs/NEW_UI_DESIGN.md`.

### Verified on POCO M3 Pro 5G this session
- **LUT photo capture fixed.** Root cause was an immutable decoded bitmap:
  `CubeLut.applyToBitmap` threw in `setPixels`, the capture silently published
  the original. With a deliberately strong test LUT (channel swap + invert),
  the captured JPEG's darkest pixels average R5.5/G14.4/B233.6 — black became
  blue through the LUT, proving the transformation is in the saved file.
- **Framing:** preview is `FIT_CENTER` full-frame at natural 1x; overlay
  elements (AF grid, guides, peaking) are now drawn only inside the actual
  letterboxed preview rect, and tap-to-focus mapping uses the same rect.
  Peaking scores are transposed for portrait analysis buffers.
- **AF:** small 13dp corner bracket at the tap point (no oversized rectangle);
  dense points only when AF PTS is on; hidden in MF (peaking takes over).
- **Flash:** ON/AUTO now request `CONTROL_AE_MODE_ON_ALWAYS_FLASH` /
  `ON_AUTO_FLASH` + `FLASH_MODE_SINGLE` so CameraX precapture can discharge
  the LED even from manual modes (manual exposure lock is suspended for flash
  captures, documented in UI). TORCH uses `enableTorch`, turned off in
  `shutdown()`. FLASH chip disables itself when the active camera reports no
  flash. A flash capture in a dim corner shows the expected harsh shadow and
  foreground illumination; final LED confirmation is by eye on the device.
- **Stabilization:** mode changes rebind the video use case (builder interop
  option now matches selection), OIS is requested when the device reports it,
  and the MENU panel lists the exact device-reported mode values.
- **Tools popover** is grouped (MONITORING / FOCUS / FLASH) and compact.
- PHOTO strip shows all five cells in every mode; AUTO/P values read `AUTO`
  and lock inside the adjustment bar.

### Sony-style multi-point AF array (commit `ae5d000`, CI `47770905500`)

The single tap bracket was replaced by a compact 5×3 array of thin 9dp square
frames (5dp gaps), centered on the active focus region and following
tap-to-focus. Color comes strictly from real Camera2 telemetry
(`CONTROL_AF_STATE`): subtle white when idle, amber while scanning/searching,
green when `FOCUSED_LOCKED`/`PASSIVE_FOCUSED`, red on `NOT_FOCUSED_LOCKED`.
Hidden in MF (focus peaking takes over). Toggle with AF PTS (default on).

Measured on the POCO M3 Pro 5G (1080×2400 screenshot, 182×104 px cluster):

- PHOTO, tap at (540, 900): array bbox `(449,847)-(630,952)`, 4521 green
  pixels — i.e. exactly centered on the tap and green because AF actually
  locked.
- VIDEO, tap at (540, 1100) on a low-contrast dim area: array bbox
  `(449,1048)-(630,1151)`, 3700 red pixels — the array reports the real
  `NOT_FOCUSED_LOCKED` result rather than faking success.
- Idle state draws the same cluster in translucent white (AF PTS on).

Honest limitation: Android on this device does not expose per-point physical
sensor AF coordinates, so each square is not a distinct sensor PDAF point.
The array is a truthful visualization of the active AF/metering region plus
the real focus state — no random animation and no invented lock.

### Pro overhaul (commit `324569f` + fix `d90946b`, CI `47778973405`)

Permissions: none leaked. APK SHA-256
`9D41EC14D871E41C1288E7B94CDDD0F27FDD5D1005ECD53D12DEA0E6568A387A`, installed
after uninstall (per-run debug keystore), launched on POCO M3 Pro 5G
(`u4zdv4d6u8xgi7e6`, Android 13). No `FATAL EXCEPTION` in logcat for the whole
session; process pid stayed stable across every check below.

Verified on device:
- **Navigation:** bottom bar has only PHOTO / VIDEO tabs. GALLERY is gone from
  the bar and opens only from the bottom-left thumbnail (`▦` + `GALLERY`
  label) in both PHOTO and VIDEO; gallery shows 32 items incl. a `DNG` badge,
  back returns to camera.
- **Lens/MENU:** the ⇄ switch is labelled `LENS`; `≡ MENU` is a separate
  button opening capture settings. No control is mislabelled MENU.
- **AF areas:** FOCUS panel shows `AF AREA` chips WIDE / ZONE / SPOT / TRACK
  (default TRACK, AF-C default). Overlay pattern follows the selected area;
  colors still come from real `CONTROL_AF_STATE` (white idle / amber scanning
  / green focused / red not-focused, hidden in MF).
- **RAW:** enabling RAW shows the `RAW` badge; capture produced
  `IMG_RAW_20261207_152441_076.dng` (24,030,492 bytes) in Pictures/LUMICAM
  with valid little-endian TIFF magic (`49 49 2A 00`). The rewritten pipeline
  converges AE/AF on a repeating preview, applies user ISO/shutter/WB/AF and
  the computed JPEG/DNG orientation.
- **LOG/FLAT video:** VIDEO PROFILE chips NORMAL / FLAT / LUMICAM LOG with an
  honest description ("not certified S-Log"). Selecting LOG and recording
  produced `VID_20261207_152607_831.mp4` (15.3 MB, ~7 s timer). Preview pixel
  stats in a dark scene (crop 200–880 × 500–1700): LOG p5 luminance 16 /
  mean 20.9 vs NORMAL p5 2 / mean 7.8 — the contrast-curve tonemap really
  lifts shadows in the shared capture request, it is not a preview filter.
- **Horizon/stabilization:** preview rotation is now applied only when
  HORIZON LOCK is explicitly enabled (default off), so normal stabilization
  no longer rotates frames.
- **Built-in LUTs:** 18 procedural cinematic LUTs (LUMICAM LOG RESTORE, CINE
  TEAL & ORANGE, KODAK 2383, FUJI 3510, BLEACH BYPASS, WARM CINEMA, …) appear
  in the camera LOOK tray and in the editor; applying FUJI 3510 in-camera and
  KODAK 2383 in the editor both worked with no crash.
- **Editor:** downscaled 1280px preview + serialized debounced grading. On
  device the EXPOSURE slider moved 0.0 → 1.0 EV responsively, LUT selection
  applied instantly, and SAVE renders the full 2048px image. No stale-bitmap
  recycling of the displayed preview.

Honestly limited:
- **Subject-follow tracking** (`SubjectTracker`, SAD block matching on real
  analysis luma) is active in TRACK mode, but physical follow-over-distance
  could not be proven remotely (no moving subject can be staged over ADB;
  tap-to-meter AE changes pollute screenshot diffs). It needs a person
  holding the phone walking past the lens to confirm visually.
- AF multi-point patterns visualize the single real AF/metering region this
  device exposes (`maxRegions [1 1 1]`); they are not per-point sensor readout.

### AF patterns, firmer AF lock, usable video exposure (commit `60b536c`, CI `47782912268`)

APK SHA-256 `70FAE3F5434F8925A450CAB8D05710092A489C5F0D3DEF8E9B6131E51086D5AC`,
installed and re-verified on the same device; no `FATAL EXCEPTION` in logcat.

- **AF point patterns are selectable:** new AF POINTS chips `1x1 / 1x2 / 2x2 /
  3x2 / 3x3 / 5x3` in the FOCUS panel (PHOTO and VIDEO), applied to WIDE,
  ZONE and TRACK overlays (SPOT stays a single bracket). Pixel proof at the
  same tap point (540, 1100): default 3x3 cluster bbox 131x131 px, 1x1 single
  square bbox 40x40 px, both centered on the tap.
- **Firmer AF lock:** tap metering auto-cancel raised 5 s → 10 s, and in
  TRACK mode the real AF metering region is re-aimed at the tracked subject
  every ≥2.5 s when AF is focused and the subject actually moved (AF flag
  only, no AE pumping). Previously the physical region fell back to centre
  after auto-cancel while only the overlay followed.
- **Video exposure per parameter:** ISO and SHUTTER panels now have their own
  AUTO/MANUAL segments and apply immediately (no hidden MENU toggle). AUTO
  shutter = frame duration (1/fps, ~180°); AUTO ISO with locked shutter uses
  the last AE-metered sensitivity. Strip cells show `AUTO` or the locked
  value. Verified on device: ISO locked 4081 via slider, shutter locked to
  1/200 – top bar read `∠54° · ISO 4081`.
- **Video no longer forced dark:** NORMAL profile no longer forces
  `TONEMAP_MODE_FAST`; it clears the tone map so the device default applies.

Honest limits: in a very dark room AF-C still hunts somewhat (physics, low
contrast), and subject-follow over distance still needs a moving person in
front of the lens to confirm beyond the metering refresh wiring.

### Remaining limitations
- Processed/re-encoded JPEGs do not carry the original EXIF block yet
  (orientation is baked into pixels; other tags are dropped).
- Video LUT remains preview-only (thumbnail), labelled as such; recorded
  software stabilization remains preview-only.
- Landscape layout is still not specially adapted.
