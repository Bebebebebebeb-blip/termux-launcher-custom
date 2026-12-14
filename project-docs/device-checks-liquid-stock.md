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
- **Liquid top bar («где часы»).** In Liquid: clock in monospace at its stock
  alignment position, no clock pill, no centred/numbered sessions circle,
  place marks present (home tile expanded, peeks compact), stats as the bare
  cluster. Screenshot the clock area against the HyprYou bar.
- **Liquid Home + icons.** Home tiles/dock/drawer keep original artwork (no
  monochrome solid recolour) unless the themed-icons preference is on; Home
  dresses as glass slab (video shows through a *live* wallpaper — the flagged
  fork-base behaviour, see the `ae7a3364c` row; finder's call if poster-only
  is wanted instead).

### Notes, not checks

- The stock stroke's radius is the *requested* radius uncapped, where
  `PlainStroke` re-caps per bounds. On a pane too small to wear the window's
  radius, Liquid's stroke corners are stock's own slightly-wrong corners —
  restored deliberately; "fixing" that under Liquid would be another
  deviation. HyprYou keeps the capped concentric line.

## Expanded audit: everything built for HyprYou / Material You, by commit

Method, per the developer's «пусть по гиту смотрит что мы сделали для хайперю и
материал ю и убирает это ТОЛЬКО ДЛЯ жидкого стекла»: the inventory is built from
git history on `feat/build-next` (`git log --grep` over hypr/material/surfaces/
statusbar/glass subjects, then `git show` per candidate), not guessed. For each
change made *for* HyprYou or Material You, the table says what Liquid wore
immediately before that commit (its parent), what it wears now, and whether
HyprYou/Material You is untouched. Baseline cross-check: the stock worktree
(`forks/termux-launcher` main) where the seam exists there at all — most
rendering-mode seams do not, because the modes themselves are fork additions;
there the parent commit is the baseline, as instructed.

Headline: exactly **one** Liquid-visible deviation came out of the whole
inventory — `e2c9aa86b`'s concentric stroke (audit above, fixed by
`a4d6989f9`). Every other HyprYou/Material You change is already gated at its
seam (`isHyprYou`/`isMaterialYou`/`materialYouMode()`/`monochromeIcons`),
so Liquid's path is byte-identical to its parent's. Two judgement calls are
flagged in the table where a fork-base Liquid feature is kept deliberately.

| Commit | Change (built for) | Seam | Liquid: parent → now | HY/MY unchanged? |
| --- | --- | --- | --- | --- |
| `91a80f925` | Material You mode, dock prototype (MY) | `GlassSurfaceFactory.dockSurface` returns `MaterialYouSurface.dock` only under `isMaterialYou` | Glass dock surface → same glass dock surface | Yes (MY branch untouched) |
| `45099a01d` | Liquid/Material You editor switch (MY) | Appearance editor only | No surface effect | Yes |
| `ebcc7788b` | Name the MY dynamic tint + Expressive tokens (MY) | Constants in `MaterialYouSurface` | No behaviour change | Yes |
| `d8ddbbbf2` | Tint dock icons dynamically (MY) | `SuggestionBarView.refreshThemedIconTint`: `monochromeIcons = isMaterialYou ‖ isHyprYou`; system-accent read only when monochrome | Shipped glass tint (luminance matrix, `colorPrimary`, only when the themed-icons *preference* is on) → identical. **Judgement:** themed-pref-on tinting in Liquid is the pre-existing glass behaviour (`iconTintApplies(true,false)`), not the MY force-on; kept | Yes |
| `255f200af` | Name MY in themed-icon policy/cache token (MY) | `DockIconCache` token keys mode+source | Same rendered pixels; token only widens, so a mode flip re-renders | Yes |
| `f0690afa8` | Expressive capsule shapes + editor motion (MY) | `expressiveCapsuleRadiusPx(…, isMaterialYou)`; `motionInterpolator`/`motionDurationMs` | Resolver's own arithmetic (`min(max(0,resolved), h/2)`), `Motion.settle()` + caller's durations → identical, pinned by the helpers' glass branches | Yes |
| `700fd6720` | Status strip from container role (MY) | `GlassSurfaceFactory.statusBarSurface` MY branch; glass falls through to `surface(…)` | Frosted glass strip → identical | Yes |
| `b6314a7df` | Notice pill + hint panels from roles (MY) | `TerminalDress.build`, `TerminalHintSurface.shape` branch on `isMaterialYou` | Terminal-fill glass dress → identical | Yes |
| `5643b7141` | Widgets page frame as flat canvas (MY) | `WidgetPaneFrame`: `materialYouCanvas` only when `isMaterialYou && !videoPassthrough` | Glass slab always → identical | Yes |
| `6ff9e9357` | Monochrome glyphs in system accent (MY) | Same `refreshThemedIconTint` seams (dock cache, tiles, drawer via shared cache) | Monochrome flag false in Liquid; system tint never read → original artwork (or pref tint, row above) | Yes |
| `77e6a72a4` | Live video through MY Home page (MY) | MY page stands down canvas→slab only in MY+HY re-dress (`setVideoPassthrough`) | Liquid already slab-with-passthrough since `ae7a3364c`; unchanged by this commit | Yes |
| `5c00befae` | Theme Home app tiles (MY) | `AppTileHost.refreshThemedIconTint`, same seam as `d8ddbbbf2` | Original tile artwork (pref tint only) → identical | Yes |
| `3962c6806` | Wavy expressive border on floats (MY) | `TerminalPaneController`: `expressiveBorder`/`wavyFloatFrame`/`mWavyBorder` all `materialYouMode()` | Straight rim → identical | Yes |
| `f55e6344c` | Widget cards opaque in MY | `widgetGlassApplies(paneGlass, isMaterialYou)` | Translucent glass cards → identical | Yes |
| `bd914269f` | One frame on MY float, not two (MY) | Rim skipped only under `wavyFloatFrame` (MY) | Rim kept → identical | Yes |
| `54535e6d7` | Monochrome launcher icon (MY) | Adaptive-icon monochrome layer; rendered only by the tint seam above | Launcher icon artwork → identical in Liquid | Yes |
| `358f83578` | HyprYou mode beside Liquid + MY (HY) | `isHyprYou` branches: float shadow elevation/colour, `GlassMotion.HYPRYOU` profile (chosen by the `hypr_you` motion id; classic profiles keep null curves → shipped interpolators), motion helpers | CLASSIC/MIST motion, 4dp float lift, black shadow → identical | Yes |
| `22163ff98` | Top strip as MD3 bar (HY) | `statusBarSurface`/`statusBarExtensionSurface` HY branches return `HyprYouSurface.bar` before the glass path; sessions/window chips under `hyprYouMode()` | Frosted strip → identical | Yes |
| `3536cbe1f` | Whole top strip as desktop bar (HY) | Clock pill/face, media, stats pills, window tabs, session chip, process stack — every branch under `hyprYouMode()`; clock face is `Typeface.MONOSPACE` unless HY (`TerminalClockWidget.clockFace`) | Stock clock (mono, left per alignment), bare stats cluster, glass chips → identical. `1f268507f` additionally restored the resting tab face instance in glass modes | Yes |
| `e49cd90cb` | Clock pill + centred sessions badge (HY) | `TopPaneWidgetSlot`: pill + `centeredPill` rows only under `mHyprYouMode`; `sessionsCentered` requires `isHyprYou` | Clock at its alignment position, badge at stock edge placement → identical | Yes |
| `b14474945` | Expanded-bar cleanup + numbered session circle (HY) | Marks gate in `StatusBarLensMetrics` (`bar.hyprYou`); `setForceSessionNumber(!compact && isHyprYou)` | Home tile + edge peeks in Liquid, compact and expanded → identical (compact peeks pinned in `StatusBarLensPolicyTest`; HY hard-gated everywhere by `071f8eaef`) | Yes |
| `b79e3798a` | HyprYou takes MY's toggle slot (HY) | `RenderingModeMigration`: stored `material_you` → `hypr_you` once at start-up; editor two segments | `glass` store untouched → identical. Legacy MY code stays reachable only by a hand-set store | Yes |
| `dcf7d16bf` + `ae7a3364c` | Video through panes / Widgets page (wallpaper fix) | `PaneWallController.setLiveVideoPassthrough` → slab `setVideoPassthrough`; dim holes in `TermuxActivity` | **Judgement — kept as fork-base Liquid.** Parent behaviour: frosted *poster* over playing video on panes, Home and the desktop. These commits' bodies are Liquid-glass fixes ("In tiled glass mode…", "live wallpaper read as a still picture"), landed *for* the glass slab; the MY/HY stand-downs (`77e6a72a4`, `b79e3798a`) piggybacked on them. Stock worktree has no passthrough at all. Gating it off in Liquid would regress `ae7a3364c`. If the developer wants poster-only Liquid Home, the one-line seam is `WidgetPaneFrame.setVideoPassthrough` + the panes' equivalent — flagged, not done | Yes (passthrough itself is mode-shared by design since these commits) |
| `3929d5a0b` (2026-10-24) | M3 settings cards | Settings UI, all modes | Predates the MY mode (`91a80f925`, 2026-12-12) — fork-base M3 programme, not a mode feature. Kept | n/a |
| `0d5e67a88` (2026-11-01) | Pane border/focus colour + attention glow prefs | `PaneBorderStyle` kinds, all modes | Predates the MY mode — fork-base. Kept | n/a |
| `748c4e801` + `5d48fa7ff` | A Liquid look; frost theme picker + notice pill (Liquid's own) | `glassPanelApplies` is true exactly in glass+passthrough+blur | Liquid features, kept by definition. (Side note, out of this audit's scope: HyprYou also passes `glassPanelApplies` since it is not `material_you`, so its picker/pill frost like Liquid's.) | n/a |

Gate census: every `isHyprYou`/`isMaterialYou` call site in
`app/src/main/java` (statusbar, chrome factories, `TermuxActivity` capsule/
badge seams, `TerminalPaneController` float seams, `TerminalClockWidget`,
`TerminalWindowBar`, `WidgetPaneFrame`, `SuggestionBarView`, `AppTileHost`,
`TerminalDress`/`TerminalHintSurface`) was read against its fallthrough: in
Liquid every one of them returns the pre-mode glass behaviour. The only
mode-comparison sites outside those helpers are the `paneRimStockGeometry`
reads (`TermuxActivity`, `PaneRim.openingLine`), the editor's segment read,
and the migration — all covered above.

Tests pinning the Liquid side: `PaneRimBorderTest` (stock stroke geometry +
style-key split, `a4d6989f9`), `StatusBarLensPolicyTest` (Liquid compact peeks
present, HY suppressed), `MaterialYouSurfaceTest` (`iconTintApplies` matrix),
`ThemedIconRenderTest`/`AppTileHostThemedTintTest` (monochrome only under
MY/HY), `WidgetPaneFrameBorderTest` (canvas only in MY, slab+video in glass).
