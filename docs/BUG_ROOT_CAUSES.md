# LUMICAM — Bug Root Causes (2026-12-06 hardening round)

## 1. LUT appears to do nothing on captured photos — ROOT CAUSE FOUND

`CubeLut.applyToBitmap` writes pixels with `Bitmap.setPixels`, which throws
`IllegalStateException` on immutable bitmaps. JPEGs decoded with
`BitmapFactory.decodeFile` are immutable, and `processCapturedFile` passed that
bitmap straight into the processing pipeline whenever no filter branch created a
fresh mutable bitmap first. The capture code catches processing exceptions and
silently publishes the original file, so LUT-only captures always saved ungraded
while logging the failure. Filter captures worked because the filter branch
allocates a new mutable bitmap.

Evidence (device logcat, capture with strong test LUT applied):

```
E LUMICAM_CAMERA: Processing failed; publishing original
java.lang.IllegalStateException
  at android.graphics.Bitmap.setPixels(Bitmap.java:2131)
  at CubeLut.applyToBitmap(CubeLut.kt:80)
  at CameraManager.applyPostProcessing(CameraManager.kt:1554)
```

Fix: `processCapturedFile` copies the decoded bitmap to a mutable
`ARGB_8888` bitmap before post-processing. The `.cube` parser and trilinear
applier were verified correct with a deliberately strong test LUT
(channel swap + red invert): the tray preview thumbnail and, after the fix, the
captured JPEG both change visibly.

## 2. Flash ON does not fire in manual modes

`applyLiveControls` forced `CONTROL_AE_MODE_OFF` whenever exposure was manual.
CameraX still-capture flash discharge depends on its AE precapture sequence;
with AE forced off by interop options the HAL never meters/fires the flash.

Fix: when flash is ON/AUTO (and the camera has a flash), the live request uses
`CONTROL_AE_MODE_ON_ALWAYS_FLASH` / `ON_AUTO_FLASH` with `FLASH_MODE_SINGLE`,
so the still capture gets a real precapture flash sequence. Trade-off
(documented in UI): manual ISO/shutter lock is suspended for flash captures,
exactly because flash metering needs AE. Torch uses `enableTorch` and is now
explicitly turned off on shutdown.

## 3. Preview framing felt excessively enlarged

Switching the preview to `FILL_CENTER` on a 9:20 portrait screen crops roughly
40% of the sides from a 4:3 stream — the preview no longer matched the captured
photo. Fix: `FIT_CENTER` again. The preview now shows the full sensor frame at
natural 1x, identical FOV to the captured JPEG/video; the remaining letterbox
area is graphite background under the overlays, not a zoom.

## 4. Oversized central AF rectangle

The exact tap-to-focus bracket was drawn at 34dp half-size (68dp box),
dominating the viewfinder. Fix: 13dp half-size corner brackets, same size class
as the AF grid cells; dense small AF points only when AF PTS is enabled; in MF
both are hidden in favour of focus peaking.

## 5. Stabilization looked cosmetic

Mode changes did not rebind the video use case, so the builder-level interop
option kept the old value and only the session option changed. Fix:
stabilization is now a structural setting (rebind when changed and not
recording), OIS mode is requested when the device reports it, and the UI shows
the device-reported mode list plus an explicit HW/SW/N-A status.
