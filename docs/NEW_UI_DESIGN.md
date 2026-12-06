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

- AF: small corner brackets (13dp half-size at tap point; 7×5 grid of 8dp
  brackets when AF PTS on). Color strictly from `CONTROL_AF_STATE`.
- Histogram top-right, peaking dots only in MF with PEAK on.
- Zoom: text-only right-edge column, hidden while any panel/tray is open.
