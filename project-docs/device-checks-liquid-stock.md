# Device checks still owing — Liquid Glass stock geometry

Context: `e2c9aa86b` ("draw the plain pane border concentric with its fill
clip") replaced `PaneRim`'s stock `GradientDrawable` stroke with a concentric
`PlainStroke` for **every** rendering mode. That is the right geometry for
HyprYou/Material You, but it silently changed Liquid Glass corners, which had
shipped the stock stroke. The fix gates the stroke by mode:
`PaneSurfaceStyle.paneRimStockGeometry()` (Liquid = the `glass` rendering
mode) selects the exact pre-rewrite `GradientDrawable`; the other modes keep
`PlainStroke`. This file is the audit behind that gate, plus what still owes
a device look. Stock side checked against the `main` worktree
(`forks/termux-launcher`, `d1bfa7917`) and against `e2c9aa86b^` in this repo;
both agree bit-for-bit on the stroke form.

## Audit: what e2c9aa86b changed, mode by mode

| Piece | Stock (Liquid) form | After e2c9aa86b | Verdict |
| --- | --- | --- | --- |
| Plain focus stroke (`PaneRim.stroke`, non-glass FOCUS) | `GradientDrawable`: transparent fill, corner radius copied **unreduced** onto the rect the drawable insets by half the stroke width, width `max(1, round(1dp·density))` | `PlainStroke` at centreline inset/radius, exact float width, radius re-capped per bounds | **Deviation in Liquid.** Restored under the gate (`a4d6989f9`); concentric stays for HyprYou/Material You |
| Shared-rim fallback (`SharedRim` inner when the style builds no rim) | Same stock stroke | Same `PlainStroke` replacement | **Deviation in Liquid.** Same gate, threaded through `SharedRim` |
| Opening line (`PaneRim.openingLine`, Docked insert / lone host) | Same stock stroke | Same `PlainStroke` replacement | **Deviation in Liquid.** Same gate; reads the mode from preferences since its hosts hold no style |
| Glass focus rim (`GlassRimRenderer`) | Inset `strokePx/2`, radius `max(0, radiusPx − inset)` | `PaneShape.rimCentreInsetPx` / `rimCentreRadiusPx` | **Identical arithmetic**, restated. Kept shared; no gate |
| Fill band clip (`PaneContentFrame`) | Inner radius `max(0, radius − strokePx)` at a full-stroke inset | `PaneShape.rimInnerRadiusPx` | **Identical arithmetic**, restated. Kept shared; no gate. Note: under Liquid the stock stroke's inner arc is *not* parallel to this clip on the diagonal — that mismatch is stock's own shipped look, restored as-is |
| `PaneDividerEdges` (Docked divider edges) | Straight half-thickness edge rects, no corner arc | Untouched by e2c9aa86b (last touched `5c2cd427c`) | Out of scope; `paneDocked()` is always false live |

The gate: `paneRimStockGeometry()` defaults false (concentric), the activity's
live style answers it from the rendering mode (`glass` → true; `hypr_you` and
the legacy `material_you` it migrated from → false; no preferences yet → the
default mode, which is Liquid). `openingLine` answers the same question from
preferences directly. `PaneStyleKey` carries the answer, so a mode flip
re-dresses the panes. Tests: `PaneRimBorderTest` draws both geometries at
density 8 and measures the diagonal crossings sub-pixel, plus the
`openingLine` mode read and the style-key split.

## Still owing a device look

### Agent (drivable on the tablet)

- **Liquid plain stroke on device.** With Liquid Glass restored, a non-glass
  focused split pane should wear the stock stroke again — corners turning
  about the shifted centre, exactly as before e2c9aa86b. Crop a focused plain
  corner and compare against the HyprYou concentric corner beside it.
- **Mode flip live.** Switch Liquid → HyprYou → Liquid in Appearance and
  confirm the plain stroke changes geometry both ways without a restart (the
  style-key entry should re-dress in place).

### Notes, not checks

- The stock stroke's radius is the *requested* radius uncapped, where
  `PlainStroke` re-caps per bounds. On a pane too small to wear the window's
  radius, Liquid's stroke corners are stock's own slightly-wrong corners —
  restored deliberately; "fixing" that under Liquid would be another
  deviation. HyprYou keeps the capped concentric line.
