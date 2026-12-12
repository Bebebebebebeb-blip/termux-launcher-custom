# Liquid transparency everywhere

Branch `feat/liquid-everywhere` (base `feat/build-next` @ 3cca82c25). In the Liquid Glass
rendering mode, every surface that can reach the shared glass stack is transparent with blur;
Material You and the original looks keep exactly the dress they wore. Worked blind at the
existing seams (no local SDK): CI after merge is the compile check.

## The shared seams (reused, nothing invented)

- `GlassSurfaceFactory` — dock/status/keyboard glass stacks; Material You branches only in
  `dockSurface` (opaque tonal fill). Untouched here.
- `WallpaperFrostPainter` + `SharedFrameDrawable` — the shared pre-blurred wallpaper frame
  aimed at a surface's screen position on every draw; no per-frame capture, no bitmap cuts.
- `GlassBackdropCache` bands — ink/veil measurement only; no new band was needed.
- New: `TermuxActivity.liquidGlassPanelBackground(anchor, tint, corner, stroke)` — one seam
  that layers a `SharedFrameDrawable` (layer 0) under the caller's tint (layer 1) from the
  same blur-cache frame and frost radius the dock uses, with Fancier Glass restated as the
  frost painter states it. It answers null (caller keeps its current dress byte-for-byte) in
  Material You mode, off wallpaper passthrough, at blur radius 0, or while the frame is in
  flight — gated by the pure `MaterialYouSurface.glassPanelApplies(...)` policy, tested in
  `MaterialYouSurfaceTest`.

## Converted in this branch

- **Theme picker dialog** (`ThemePickerDialog`): the panel now takes the seam above (translucent
  tint over the blurred wallpaper, clipped to its 12dp outline). The dialog window was already
  transparent; only the opaque panel fill stood in the way. Material You / no frame → the
  opaque `0xF2101216` panel, unchanged. Fallback pinned by `ThemePickerDialogTest`.
- **Notices** (`AppNoticeHostView`): in Liquid Glass on the home screen the pill is the same
  seam under the `TerminalDress` fill at a translucent alpha, hairline kept; `onSizeChanged`
  re-cuts the tint layer's radius as it re-cut the flat shape's. Every other screen and mode
  keeps the flat dress. (The Material You dress in `TerminalDress` belongs to
  `feat/m3-chrome-binds` and is untouched.)

## Already transparent with blur in Liquid Glass (verified, no change needed)

- Terminal pane slabs, Widgets page slab, dock, status strip, keyboard capsule, frame gutter.
- Command palette: frosted through its host seam (`TerminalCommandPaletteController` →
  `TermuxActivity.applyCommandPaletteWallpaperFrost` → `WallpaperFrostPainter`) whenever the
  wallpaper frame is up, live blur otherwise. Its Material You restyling is the sibling track's
  (`CommandPaletteView.java` untouched here, per the track split).
- Terminal sheet, app drawer plane, off-dock sheets and the A–Z bar: same frost painter seams.

## Deferred, with the seam reason

- **Settings screens and dialogs** (`SettingsActivity` and its fragments): a separate
  `AppCompatActivity` window under its own opaque theme. The shared frame and blur cache belong
  to the TermuxActivity window; frosting Settings means making its window transparent over the
  launcher and plumbing a second consumer of the cache — a new seam, not a reachable one.
- **Appearance editor sheet** (`AppearanceEditorPanel.paintSheet`): a full-width bottom sheet
  rounded along the top only. The frost layer would need top-only corner clipping, which the
  shared stack does not offer (host outlines clip all four corners; the sheet is flush to the
  bottom edge). It is also painted once at inflation, so a frame in flight then would stick.
  Editor popups (`EditorM3.surface`) are opaque Material shapes in both modes for the same
  window-seam reason.
- **X11 Display page slab**: sits behind the opaque X `SurfaceView`; only the smaller
  empty-state panel is ever visible, and its rect is not the page rect the backdrop holes are
  cut for. Needs its own hole plumbing; not part of the live-video report.
- **Live video over any of the above**: the seam samples the poster's blurred frame, so a
  playing video does not show through the theme picker or the notice pill — the same rule the
  pane slabs' poster frost follows when no passthrough stands. Task 1 restates passthrough for
  the slabs that do let the video through (terminal panes, Widgets page, backdrop holes).

## Device checks owed

See `project-docs/device-checks.md` (Developer, 2026-12-13): the look-switch-over-live-video
regression, and the theme picker / notice pill in Liquid Glass with keyboard up and down,
Docked and Floating.
