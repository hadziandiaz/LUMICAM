# LUMICAM — Project Audit (Phase 1)

Audit date: 2026-12-06
Audited commit: `24670f4`
Backup branch: `backup/pre-overhaul-24670f4`
Target device: POCO M3 Pro 5G, Android 13 / MIUI 14, arm64

## 1. Build and runtime baseline

| Item | Value |
|---|---|
| Namespace / applicationId | `com.lumicam` |
| compileSdk / targetSdk / minSdk | 34 / 34 / 31 |
| AGP / Gradle / Kotlin | 8.2.0 / 8.2 / 1.9.22 |
| Compose compiler | 1.5.8 |
| Camera stack | CameraX 1.3.1 + Camera2 interop + Camera2 RAW |
| UI | Jetpack Compose, Material3 |
| CI | GitHub Actions, `assembleDebug -x test -x lint` |

The project compiles on CI. Compilation is not proof of runtime correctness; only the
pre-overhaul camera, capture, zoom, switch, gallery handoff and diagnostics paths were
validated on the POCO. Every new feature still needs on-device validation.

## 2. What exists and actually works

### Camera engine
- `camera/core/CameraManager.kt` binds `Preview` + `ImageCapture` on the main thread,
  captures to an app-owned temp file, then publishes to
  `MediaStore` `Pictures/LUMICAM`.
- Front/back switching, zoom, exposure compensation, JPEG capture.
- Video recording with CameraX `Recorder`/`VideoCapture`, pause/resume/stop, audio,
  saved to `Movies/LUMICAM`.
- Real Camera2 `RAW_SENSOR` + `DngCreator` path (`Camera2RawCaptureManager.kt`),
  not a JPEG renamed to `.dng`.
- CameraX `Camera2Interop` capture-request options for ISO, AWB, AF mode and focus
  distance.

### Processing
- `FilterEngine` + `FilterLibrary` (built-in presets), `SmoothCamFilters` (10 filters +
  Fake LOG), real 3D `.cube` parser (`CubeLut`), Apple Log 2 Restore asset.
- `AIEnhancementProcessor`, `HDRProcessor` (merge/tone map), `NightModeProcessor`
  (single-frame), `SmoothCamCinematic` (CPU depth fallback), `SmoothCamWatermark`.
- `SmoothCamSoftEis` sensor-guided preview stabilization; hardware EIS request option.

### UI
- `ui/camera/CameraScreen.kt`: single-screen camera with a large glass panel and a
  long scrolling feature panel.
- Gallery grid/UI, video panels, manual sliders, diagnostics, stabilization UI.

## 3. Broken, incomplete, or misleading

1. **No four-section product structure.** There is no PHOTO / VIDEO / COLOR / GALLERY
   navigation. COLOR does not exist as a screen.
2. **Design direction is wrong.** The current UI is Liquid Glass / translucent panels
   with cyan accents. Requirement is black/graphite, white technical text, amber
   selection, compact professional layout.
3. **Manual controls are partly fake or not live.**
   - `setIso`, `setWhiteBalance`, `setAutoFocus`, `setFocusDistance` rebind the whole
     camera instead of updating the repeating request.
   - Shutter speed is not exposed at all.
   - `ManualControlsManager` documents ISO as “sets it in the state for now”.
   - P / S / M photo modes do not exist.
4. **No real autofocus feedback.** No AF state is read from `TotalCaptureResult`, no
   multi-point AF overlay, no tap-to-focus, no AF-S/AF-C/MF selection.
5. **RAW is single-shot only.** No RAW + JPEG in one capture session.
6. **HDR is implemented as a processor but not wired to capture.** Night mode is a
   single-frame filter and is not labelled as such.
7. **Video is basic.** No duration, remaining-storage estimate, bitrate selection,
   frame-rate selection, shutter angle, focus pull, or manual exposure applied to the
   recording use case.
8. **COLOR is not a grading environment.** No image import/preview, no full adjustment
   set (highlights/shadows/sharpness/grain), no LUT library management.
9. **Gallery is not integrated into the app.** It is a component library, not a
   navigable screen with delete/share/info/video playback.
10. **Monitoring is absent.** No grid, frame guides, histogram, exposure readout, AF
    indicators, level, or recording indicators.
11. **Zoom/FOV risk.** `PreviewView.FILL_CENTER` crops the preview. The overhaul must
    avoid unnecessary crop and default to the native widest field of view.
12. **Dead/duplicated UI modules.** Old panels (`FeatureControlsPanel`,
    `VideoRecordingUI`, `AdvancedProcessingUI`, `ProModeScreen`, …) overlap and are not
    reachable from a coherent navigation model.

## 4. Architectural problems

- `CameraManager` mixes camera lifecycle, capture, file publishing, image processing,
  filters, LUTs, stabilization, watermark and AI in one class.
- UI state is local `mutableStateOf` spread across screens; no single source of truth.
- Image processing runs on the camera executor but with full-resolution `IntArray`
  copies and no downscale policy.
- Capture settings are applied by rebinding the camera, which is slow and causes
  preview flicker.
- No capability snapshot drives the UI; unsupported controls are shown anyway.
- No `MediaStore` delete/share lifecycle; no recoverable-security handling.

## 5. Performance and compatibility risks (POCO M3 Pro 5G)

- Full-resolution CPU filters (48 MP class sensor binned to 12 MP) allocate several
  `IntArray(width*height)` buffers. Peak memory can exceed 100 MB per capture.
- Binding `ImageAnalysis` for histogram/peaking must be optional and low-resolution.
- CameraX video + manual Camera2 options + software EIS simultaneously can overheat or
  drop frames; heavy pipelines must be mutually exclusive.
- MIUI may reject direct MediaStore writes; the existing temp-file publish strategy must
  be preserved.
- Play Protect blocks debug APK sideloads; installation remains a manual device step.

## 6. Feature reality matrix after this overhaul

Legend: **Real** = wired to hardware/processing; **Limited** = real but constrained by
platform/hardware; **Not implemented** = intentionally absent and labelled in UI/docs.

| Feature | Status target |
|---|---|
| Preview, switch, zoom | Real |
| Tap-to-focus, AF-S/AF-C | Real (CameraX focus metering + Camera2 AF state) |
| Multi-point AF overlay | Limited: software visualization of the real active AF region; sensor AF point coordinates are not exposed by Android |
| Manual ISO / shutter / focus / WB / EV | Real via live Camera2 capture-request options |
| P / S / M | P = program AE + EV; S = fixed shutter with last metered ISO; M = full manual |
| RAW / RAW+JPEG | Real Camera2 RAW + JPEG in one session |
| HDR | Real 3-frame bracketing + merge (device dependent) |
| Night | Limited: single-frame low-light processing, labelled honestly |
| Video record/pause/stop, audio, resolution/FPS/bitrate | Real |
| Focus pull A→B | Real manual-focus-distance interpolation |
| Stabilization | Limited: hardware EIS request + preview software EIS; recorded software EIS not implemented |
| LUT import/apply to photos | Real |
| LUT / color grade to recorded video | Not implemented (no GPU video pipeline); photos only |
| LOG | Software LOG-like profile only; not sensor LOG |
| Gallery, delete, share, video playback | Real |
| Monitoring: grid, guides, histogram, exposure, AF | Real; histogram optional ImageAnalysis |
| Audio level meter | Limited: standby only (CameraX does not expose the recording audio session) |
| Watermark | Real (photo) |
| Live Photo | Not implemented |

## 7. Safety and migration strategy

1. Backup branch `backup/pre-overhaul-24670f4` pushed to origin.
2. Keep all existing processing classes; add a new UI shell and extend the engine.
3. Old screens remain in the tree but are no longer the entry point. They can be
   deleted only after the new path is device-validated.
4. Every phase is committed and built by CI before the next phase.
5. No feature is claimed as runtime-validated until it is tested on the POCO.
