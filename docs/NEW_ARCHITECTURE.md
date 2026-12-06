# LUMICAM — New Architecture

## 1. Product shell

```
LumicamApp
├── SectionTabs: PHOTO | VIDEO | COLOR | GALLERY
├── PhotoScreen      (camera engine, photo modes, AF overlay, monitoring)
├── CinemaScreen     (camera engine, recording, manual video, focus pull)
├── ColorScreen      (image import, grading, LUT library, save)
└── GalleryScreen    (MediaStore grid, detail, video playback, delete/share)
```

Only one camera section is composed at a time. Leaving a camera section shuts the
engine down and releases the camera; entering binds it again. COLOR and GALLERY never
hold the camera.

## 2. Packages

```
camera/
  core/          CameraManager (single camera engine), SmoothCamMode
  engine/        PhotoCaptureSettings, VideoCaptureSettings, CameraTelemetry,
                 DeviceCapabilities, PhotoMode, AfMode, FlashSetting, AspectSetting
  capabilities/  CameraCapabilityDetector (Camera2 characteristics)
  manual/        WhiteBalanceMode, ManualControlsManager
  raw/           Camera2RawCaptureManager (RAW and RAW+JPEG)
  video/         VideoResolution, VideoFrameRate, VideoCaptureSetting
  zoom/          ZoomController
processing/
  filters/       FilterEngine, FilterLibrary, SmoothCamFilters, CubeLut
  advanced/      HDRProcessor, NightModeProcessor, AIEnhancementProcessor,
                 SmoothCamCinematic, SmoothCamWatermark
  color/         ColorGradeSettings, ColorGradingEngine, LutRepository
  stabilization/ SmoothCamSoftEis, VideoStabilizer
gallery/
  core/          MediaScanner, media actions (delete/share)
  data/          MediaItem, MediaType, SortOrder
ui/
  app/           LumicamApp, section navigation
  photo/         PhotoScreen, PhotoProPanel
  video/         CinemaScreen, CinemaSettingsPanel
  color/         ColorScreen
  gallery/       GalleryScreen, MediaDetail
  components/    ProPanel, SegmentedControl, ValueSlider, AfOverlay, GridOverlay,
                 Histogram, LevelIndicator, TechText
  theme/         LumicamTheme, LumicamColors, LumicamType (no glass)
```

## 3. Camera engine contract

`CameraManager` remains the single owner of the CameraX lifecycle so the old panels
keep compiling. New public surface:

```kotlin
// capability + telemetry
fun getDeviceCapabilities(): DeviceCapabilities
fun setOnTelemetry(cb: (CameraTelemetry) -> Unit)
fun setOnRecordingStats(cb: (RecordingStats) -> Unit)

// photo
fun updatePhotoSettings(settings: PhotoCaptureSettings)
fun takePicture()                 // honours HDR / RAW / timer / aspect / grade
fun focusAt(x: Float, y: Float)   // normalized 0..1 in the preview
fun setManualFocusDistance(diopters: Float)

// video
fun updateVideoSettings(settings: ProVideoSettings)
fun startVideoRecording(); stopVideoRecording(); pauseVideoRecording(); resumeVideoRecording()
fun startFocusPull(fromDiopters: Float, toDiopters: Float, durationMs: Long)
fun stopFocusPull()

// color
fun setColorGrade(grade: ColorGradeSettings?)
fun remainingVideoStorageBytes(): Long
```

Key implementation rules:

- **No rebind for manual changes.** ISO, shutter, AWB, AF mode, manual focus distance
  and FPS range are applied to the live session with
  `Camera2CameraControl.setCaptureRequestOptions(...)` / `CaptureRequestOptions`.
- **Rebind only for structural changes**: camera selector, aspect ratio, resolution,
  video resolution/quality, stabilization mode, use-case set (preview/capture/video/
  analysis).
- **AF state is real.** A `CameraCaptureSession.CaptureCallback` reads
  `CONTROL_AF_STATE`, `SENSOR_SENSITIVITY`, `SENSOR_EXPOSURE_TIME`, `CONTROL_AE_STATE`
  and pushes throttled telemetry. The UI never invents “focused” state.
- **Tap-to-focus** uses `CameraControl.startFocusAndMetering` with a
  `SurfaceOrientedMeteringPointFactory`.
- **Focus pull** interpolates `LENS_FOCUS_DISTANCE` in diopters on the main thread and
  applies live capture options. It is disabled in AF modes.
- **Capture pipeline** runs on the camera executor, decodes with `inSampleSize` when
  only a preview/grade is needed, and recycles intermediate bitmaps.

## 4. Photo modes

| Mode | AE | ISO | Shutter | Notes |
|---|---|---|---|---|
| AUTO | On | Auto | Auto | EV, WB, AF, flash |
| P | On | Auto | Auto | Program AE + EV compensation |
| S | Off | Last metered ISO | User | True shutter priority needs a metered ISO; UI states this |
| M | Off | User | User | Full manual |

Shutter is stored in nanoseconds and shown as 1/x s plus shutter angle for video.

## 5. Autofocus model

Android does not expose the physical AF point layout. The overlay is therefore a
software visualization of the **real active focus region**:

- a grid of small brackets is drawn across the viewfinder;
- the bracket containing the tap point is highlighted;
- white/yellow/green reflect the real `CONTROL_AF_STATE`:
  `INACTIVE`, `PASSIVE_SCAN`, `PASSIVE_FOCUSED`, `ACTIVE_SCAN`, `FOCUSED_LOCKED`,
  `NOT_FOCUSED_LOCKED`;
- no random green indicators are produced.

## 6. Color pipeline

```
Bitmap
  → exposure / contrast / saturation
  → temperature / tint
  → highlights / shadows
  → sharpness / grain
  → profile curve (Neutral, Cinema, Warm Film, Mono)
  → 3D LUT (optional)
```

`LutRepository` copies imported `.cube` files into `filesDir/luts`, lists them, and
parses them lazily. The same pipeline is used for the COLOR preview (downscaled) and
for the final photo (full resolution).

## 7. Gallery

`MediaScanner` queries `MediaStore` for LUMICAM media. Detail view supports:
- image preview / in-app `VideoView` playback,
- metadata (name, size, date, resolution, duration),
- share via `ACTION_SEND`,
- delete via `ContentResolver.delete`, with `MediaStore.createDeleteRequest` fallback
  on `RecoverableSecurityException`.

## 8. Performance policy

- Camera sections compose one `PreviewView`; no duplicated preview surfaces.
- `ImageAnalysis` is bound only when histogram or focus peaking is enabled, at a low
  resolution, and is the first use case removed if binding fails.
- COLOR preview processes at ≤ 1600 px on `Dispatchers.Default`; saving uses full
  resolution on a background coroutine.
- HDR/Night/AI/filters are mutually exclusive at capture time.
- No processing is allowed on the main thread.
