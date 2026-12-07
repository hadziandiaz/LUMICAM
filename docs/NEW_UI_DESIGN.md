# LUMICAM — New UI Design (2026-12-06)

## Design system

- Palette: graphite surfaces (`#121215`/`#1A1A1E`), white technical text,
  amber (`#FFB020`) only for selection/recording-adjacent emphasis.
- Typography: monospace technical labels (8–11sp), sans values (11–13sp).
- Controls are borderless text columns/chips; selected state = amber text +
  2dp underline. No cards, no gradients, no blur.

## PHOTO layout

```
┌──────────────────────────────────────────────┐
│ AUTO AF-S READY            [LOOK] [TOOLS]    │  top info (status-bar inset)
│ ISO 400 1/60 EV+0.0 4:3 5mm  FLASH..         │
│ ┌─ TOOLS popover (only when open) ─────────┐ │
│ │ MONITORING [HIST][GRID][GUIDE][PEAK]     │ │
│ │ FOCUS      [AF PTS][FLASH ON]            │ │
│ └──────────────────────────────────────────┘ │
│                                              │
│        full-frame viewfinder (FIT_CENTER)    │
│        AF bracket at tap point (small)       │
│        optional grid/histogram/peaking       │
│                              1x 1.5x 2x ...  │
│ ISO    SHUTTER   EV    WB    FOCUS           │  manual strip (always)
│        AUTO  P  S  M                         │  slim mode selector
│ [thumb]      ( shutter )        [⇄] MENU     │
└──────────────────────────────────────────────┘
```

- All five manual cells are always visible; in AUTO/P the ISO and SHUTTER cells
  read `AUTO` and their adjustment bars explain the lock.
- Adjustment bars are a single flat strip with an amber top rule, appearing
  directly above the strip (no full-panel navigation).
- LUT lives in a bottom tray (cards + intensity + APPLY/CANCEL + preview
  thumbnail), closing returns focus to the strip.

## VIDEO layout

Same skeleton, distinct information:

- Top line: resolution · FPS · shutter angle · ISO; second line: storage,
  stabilization status, audio state. Recording adds red dot + timer in line 1.
- Strip: RES | FPS | SHUT | ISO | WB | FOCUS | STAB.
- Focus pull scale + SET A/B/PULL/STOP render only when FOCUS PULL is enabled
  from TOOLS; A/B markers live on the scale.
- During recording, RES/FPS/STAB cells disable (next-recording semantics),
  timer and PAUSE remain accessible.
- LUT tray is identical but labelled preview-only.

## Overlays

- AF: Sony-style multi-point array — a compact 5×3 cluster of thin 9dp square
  frames (5dp gaps) centered on the active focus region and following
  tap-to-focus. Inactive/idle = subtle white (38% alpha); the whole cluster
  takes the real `CONTROL_AF_STATE` color: green when locked/passive-focused,
  amber while scanning/searching, red on focus failure. This is a truthful
  visualization of the active AF/metering region plus real focus state, not a
  claim of per-point physical sensor readout (Android does not expose the
  sensor AF layout on this device). Hidden in MF, where focus peaking takes
  over. Toggle with AF PTS (on by default).
- Histogram top-right, peaking dots only in MF with PEAK on.
- Zoom: text-only right-edge column, hidden while any panel/tray is open.
