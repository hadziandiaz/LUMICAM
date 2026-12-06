# LUMICAM — Implementation Roadmap

Status legend: `[x]` done in this overhaul, `[~]` limited by hardware/platform,
`[ ]` not implemented.

## Phase 1 — Audit and safety net

- [x] Inspect Gradle, manifest, camera engine, processing, gallery and UI.
- [x] Document audit, architecture and roadmap in `docs/`.
- [x] Create and push backup branch `backup/pre-overhaul-24670f4`.

## Phase 2 — Professional UI shell

- [x] Black/graphite theme, white technical text, amber selection.
- [x] PHOTO / VIDEO / GALLERY navigation (photo editing lives in Gallery detail).
- [x] Compact viewfinder-first layout, no Liquid Glass.
- [x] Shared components: segmented control, value slider, tech text, panels, overlays.
- [ ] Full device visual QA on the POCO.

## Phase 3 — Camera engine

- [x] Camera2 capability snapshot (ISO range, shutter range, FPS ranges, RAW, flash,
      stabilization, physical IDs, focal lengths).
- [x] Live capture-request updates without rebinding.
- [x] Preview FOV: native aspect, no forced zoom, FIT_CENTER preview.
- [x] Tap-to-focus and AF state telemetry.
- [x] AF-S / AF-C / MF selection.
- [x] Manual focus distance (diopters) and focus pull.
- [x] Flash OFF/AUTO/ON/TORCH.
- [x] Aspect ratio 4:3 / 16:9 / 1:1, resolution selection.
- [ ] Optical lens selection beyond the logical camera (device does not expose usable
      independent back lenses through CameraX).

## Phase 4 — Photo system

- [x] AUTO / P / S / M.
- [x] ISO, shutter, EV, WB presets, focus mode, flash.
- [x] JPEG capture with EXIF and MediaStore publish.
- [x] Real RAW / DNG.
- [x] RAW + JPEG in one Camera2 session.
- [x] 3-frame HDR bracketing + merge (fallback to single frame on failure).
- [~] Night: single-frame low-light processing, labelled; multi-frame night stacking
      is not implemented.
- [x] Self-timer.
- [x] Watermark.

## Phase 5 — Video system

- [x] Record / pause / resume / stop, audio, MediaStore.
- [x] Resolution, frame rate (validated against device ranges), bitrate.
- [x] Recording duration and remaining-storage estimate.
- [x] Manual ISO / shutter / WB / focus applied live to the video use case.
- [x] Shutter angle readout.
- [x] Focus pull A→B with adjustable duration.
- [x] Stabilization modes (hardware request + preview software EIS).
- [~] Audio level meter: standby only; CameraX does not expose the recording audio
      session.
- [ ] Recorded software stabilization and recorded LUT/LOG pipeline (no GPU video
      pipeline in this phase).
- [ ] Live Photo.

## Phase 6 — Color system

- [x] Exposure, contrast, saturation, temperature, tint, highlights, shadows,
      sharpness, grain.
- [x] LUMICAM profiles (Neutral, Cinema, Warm Film, Mono).
- [x] `.cube` import, library list, delete, intensity.
- [x] Real-time downscaled preview and full-resolution save.
- [x] Apply grade to next capture.
- [ ] LUT/grade applied to recorded video (deferred; requires MediaCodec/GL pipeline).

## Phase 7 — Gallery and optimization

- [x] MediaStore grid for LUMICAM photos and videos.
- [x] Photo detail, in-app video playback, metadata.
- [x] Share and delete.
- [x] Empty/loading states.
- [x] Optional low-resolution ImageAnalysis for histogram (and peaking hook).
- [ ] Sustained thermal/recording soak test on the POCO.
- [ ] Final on-device validation of every new control.

## Build/report policy

- Each phase is committed to `main` and validated by GitHub Actions
  `assembleDebug -x test -x lint`.
- A phase is only described as “runtime validated” after installation and testing on
  the POCO M3 Pro 5G.
- Known limitations are reported in `docs/PROJECT_AUDIT.md` and in the UI where the
  control lives.
