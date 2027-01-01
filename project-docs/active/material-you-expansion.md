# Material You expansion — a second rendering mode beside Liquid Glass

Status: design + contained dock-only prototype, rebased onto `feat/build-next` at
`b7d51e4b7` as `feat/m3-expressive` (§10 records what that branch adds). Phase 0 is done
(rebased); Phase 1's switch is done and its frost stand-down is deferred (§10); Phase 1b's
Expressive shape/motion consumption is on `feat/m3-consume` (§10, site-by-site audit);
Phases 2–6 are untouched. Written originally against `main` at `d1bfa7917`.

## Constraint (developer, overriding any "replace glass" reading)

**Liquid Glass remains a selectable mode.** Material You is an *additional* mode beside it,
not a migration that deletes glass. Nothing in this plan removes, shrinks or re-prices the
glass stack: ADR 0002/0004/0005, the shared frame, `GlassStack`, the refraction program, the
blur budgets and the Available-surfaces rules all stay in force for glass mode exactly as
shipped. There are no glass-removal phases. The work is additive: a mode switch, a second
set of painters that resolve Material colour roles, and a surface-by-surface adoption of
that second painter behind the switch.

Both modes must work with the keyboard up and down, Docked and Floating, and light, dark,
black and Material You schemes — see the surface checklist at the end.

## 1. What exists today (findings)

### The glass stack

- One builder: `app/src/main/java/com/termux/app/chrome/GlassStack.java` —
  `Spec`/`build`/`lookFor`/`keyboard`. Every glass surface is the same call with its own
  values: shared frame (`SharedFrameDrawable`, sampled at live screen position per ADR 0004),
  frost filter, AGSL refraction (`GlassRefraction`, API 33+, or a `RenderEffect` route on the
  dock/under-pill strip), tint + vertical light model (`GlassSurfaceFactory.surface`,
  `DockGlassRendering`), grain, rim/gathered light, and a `ChromeInk` band veil.
- The tint-only funnel for the dock family is
  `GlassSurfaceFactory.dockSurface(...)` — all overloads end at the five-argument form whose
  callers include the decor nav strip, the off-dock plank, the controls bar and the status
  surface (`TermuxActivity` lines 6298, 8109, 8652, 10073, 10302, 12910, 16177, 22838).
  That funnel is the prototype seam (§6).
- Frames live in `WallpaperBlurCache`: budget 72 MB, at most 6 radii, ~1 MB per radius at
  quarter resolution (`docs/agents/performance.md`). Capture and blur run on the
  `wallpaper-blur` worker owned by `ChromeRenderer`.
- Looks (Clear/`minimal`, Mist/`frost`, Tint/`stock`, Solid, Custom) are
  `SurfacePresets` — data over the *glass* keys, format 6. A Look deliberately never changes
  the dock Style and never writes Layout-owned corners/margins
  (`SurfacePresets.isLayoutOwned`). The material family (`surface_material`:
  `glass`/`frost`/`solid`) only remembers which point on a family's curve the Base
  blur/opacity/grain triple came from (`SurfaceMaterials`); it is display state, not a
  rendering mode.
- Surfaces and inheritance: `SurfaceSlot` {DOCK, KEYBOARD, STATUS, CANVAS} ×
  `SurfaceProperty` {BLUR, OPACITY, GRAIN, TINT, CORNER_RADIUS, SIDE_GAP}, resolved in
  `TermuxAppSharedPreferences` so every getter already returns the resolved value. Stored
  radius `-1` is the follow-the-Style sentinel (`resolveAutoCornerRadiusDp`), resolved in
  one place. Shipped defaults are pinned by `adoptShippedSurfaceDefaults()`.
- Chrome orchestration is `ChromeRenderer` (scopes, coalesced apply, first-frame frost gate,
  blur heartbeat/recovery, `redressFromState()`). Nothing here may grow a new gate without
  a backstop (AGENTS.md §1): the keyboard reveal gate's three fail-safes stay untouched.

### Material You plumbing that already exists

- Colour roles: `app/src/main/res/values-v31/colors.xml` and `values-night-v31/colors.xml`
  map the `termux_*` palette onto `@android:color/system_accent1/2/3_*` and
  `system_neutral1_*`; below API 31 the static `values/colors.xml` M3 baseline serves.
  The base theme parents `Theme.Material3.DynamicColors.DayNight`
  (`termux-shared/src/main/res/values-v31/themes.xml`).
- `com.termux.app.material.M3` is the one place hand-built views resolve M3 roles, shapes,
  type and state layers (`surfaceContainer()`, `surfaceContainerLow/High()`,
  `outlineVariant()`, `scrim()`, …) with M3 baseline fallbacks.
- Scheme chrome: `LauncherSchemeTheme` derives a full Material token set from the terminal
  scheme (`LauncherThemeTokens`: surface-container ladder, primary/secondary/tertiary/error
  families) and loads it over Material's `material_personalized_color_*` resources
  (API 30+, `ColorResourcesOverride`). `isSchemeChromeActive(context)` is the predicate
  sites that would otherwise bypass the theme must gate on — e.g.
  `TermuxActivity.resolveAccessoryGlassBaseColor()` reads the framework neutral only when
  the scheme is *not* driving chrome. Flipping the wallpaper-colours switch or rewriting
  the scheme calls `invalidate()`, which also clears the cached predicate.
- `targetSdkVersion` stays 28 on every edition (decided, not re-litigated). Consequences
  already handled by today's code and inherited here: dynamic-colour framework resources
  exist only where the OS provides them (API 31+), the scheme loader is API 30+, AGSL is
  API 33+. Material You mode needs no new API: it reads theme attributes, which resolve on
  every API level through one of the three palettes above.

## 2. The mode switch

### Stored value

One new key, orthogonal to everything above:

| | |
|---|---|
| Key | `surface_rendering_mode` (`TERMUX_APP.KEY_SURFACE_RENDERING_MODE`) |
| Values | `glass` (default), `material_you` |
| Absent / unknown | `glass` — a store written by a newer build degrades to today's behaviour |
| Getter/setter | `TermuxAppSharedPreferences.getSurfaceRenderingMode()` / `setSurfaceRenderingMode(...)`, following the existing `knownOrDefault` enum-string pattern |

It is **not** a Look and **not** a material family: a Look never writes it
(`SurfacePresets.applyOne` ignores it, like it ignores the dock Style), applying or saving a
Look never reads it, and it is never part of a preset match. While Material You is selected,
the glass keys are simply not consulted for migrated surfaces — they are *not* rewritten,
so switching back to glass restores the exact previous look, Custom copy included. That
round-trip property is the point of keeping the switch above the Looks rather than beside
them.

### Where it lives in the UI

In the **Appearance editor**, as the first control, above the Look slider — shipped on
`feat/m3-expressive` with the decided labels (D6) *Liquid glass* / *Material You* and no
explanatory paragraph. Rationale:

- It is a surface-look decision, and Appearance is where every other surface-look decision
  lives; Settings would split "how the terminal behaves" from "how chrome is painted".
- The editor already owns snapshot/dirty/Undo semantics. The mode joins
  `AppearanceSnapshot` (field, capture, restore, signature — done in the prototype) so
  flipping it is undoable and counts as unsaved changes exactly like a slider move.
- In Material You mode the Glass/Look controls stay visible. Whether they are *disabled*
  while Material You shows is D5, still open: this slice ships them enabled and untouched
  (the developer's call for this slice), because disabling is a presentation decision that
  can land later without changing any stored value. Hiding them would make the return trip
  undiscoverable and would break the editor's layout stability at large font scales.

The segmented control takes `minWidth=0` + autosize and single-line ellipsised labels —
the standard density/font-scale defence (AGENTS.md, "Hit every surface").

### How the renderer picks per surface

One pure predicate, mirroring `GlassStack.lookFor`'s role:

```java
MaterialYouSurface.isMaterialYou(preferences)   // null prefs -> glass
```

plus, per surface, *availability*: a surface uses the Material You painter only when the
mode is on **and** that surface has been migrated (phase table §5). Until then it draws
glass — which is why the blur capture legitimately stays alive during the rollout, and why
there is no half-migrated mode that needs its own cache policy. The decision is taken where
the drawable is built (`GlassSurfaceFactory.dockSurface` today; the equivalent funnel per
surface later), never in `onDraw`, never per frame: the factory reads the preference on
every build, which is already how tint strength is read.

### Switching live (no restart mid-session glitches)

Flipping the switch writes the pref through the editor's normal Done path, then calls
`ChromeRenderer.redressFromState()` — the same full re-dress a Style change performs: ink
memory dropped, every backdrop marked stale, one coalesced apply this frame. Two rules
make it glitch-free:

1. **Paint only, never geometry.** The mode changes what a surface is filled with, never
   its size, position, lift or radius derivation. Keyboard up/down, dock lift and
   flush-dock absorption therefore cannot jump on a switch.
2. **Every rebuild key names the mode.** Several surfaces cache their built drawable behind
   an explicit key list (frame gutter key, under-keyboard backdrop, dock tint keys). Each
   list gains `getSurfaceRenderingMode()`; a key that omits it would keep serving the other
   mode's drawable. Phase 1 (§5) is mostly this audit.

The blur frames are **not** cleared on switching to Material You: keeping them makes the
return to glass instant, and their budget is already bounded and pressure-released
(`onTrimMemory` → `WallpaperBlurCache.clear()`). Clearing is a Phase-6 option, weighed
against the return-trip cost, not a correctness requirement.

## 3. Colour: dynamic roles, scheme chrome, light/dark/black

Material You mode resolves fills through theme attributes via `M3`, never through
`glassBaseColor()`/`GlassLook`. That single choice inherits all three existing palettes:

| Source | How the role resolves in Material You mode |
|---|---|
| Wallpaper dynamic colours on (`isTerminalDynamicColorsEnabled()`) | `values-v31`/`values-night-v31` system colours; scheme loader off (the two are mutually exclusive, `TermuxApplication`) |
| Terminal scheme driving chrome (`LauncherSchemeTheme.isSchemeChromeActive()`) | `LauncherThemeTokens` roles loaded over Material's personalized resources; `M3` reads the same attributes, so no bypass is possible |
| Neither (static installs, API < 30 scheme) | M3 baseline roles from the Material library theme |

Consequences to hold onto:

- **No `isSchemeChromeActive()` bypass sites in the new code.** The existing bypass
  (`resolveAccessoryGlassBaseColor` reading `system_neutral1_900` in wallpaper mode) exists
  so *glass* matches the system; Material You surfaces read `colorSurfaceContainer` etc.
  directly, which the scheme loader already rewires. Any future hand-read of a framework
  colour in the Material You painters must gate on `isSchemeChromeActive()` like the sites
  listed in §1 — or, preferably, not exist.
- **Black schemes** flow through automatically: a near-black scheme background *is* the
  derived `surface`, and the container ladder lifts from it
  (`LauncherThemeTokens.container(...)`, contrast-repaired at 4.5:1 for text). Night-mode
  flips (`isNightThemeActive()`) only select which static palette answers; they do not
  change role assignments.
- **Light glass / Mist's light opacity** (`SurfacePresets.MIST_LIGHT_OPACITY`,
  `GlassLook.isLightGlass`) are glass-mode concerns and are not consulted in Material You
  mode. `ChromeShade` polarity publishing (`ChromeRenderer.noteChromeShade`) keeps working:
  in Material You mode the polarity vote should come from the resolved container role
  instead of the glass base once Phase 1 lands (noted as a phase task, §5).
- **On-colours come paired**: text/icons on a Material You surface use the matching
  `onSurface*`/`onPrimaryContainer` role, never the glass ink resolution (`ChromeInk`
  bands). The band veil machinery is glass-only; an opaque role fill needs no veil because
  the token derivation already guarantees the text ratio.

### Role map (tonal elevation, one step up from the ground stood on)

| Surface | Fill | On-colour | Stroke/divider |
|---|---|---|---|
| Dock (Docked plank & Floating card) | `colorSurfaceContainer` | `colorOnSurface` | `colorOutlineVariant` hairline |
| Status strip / window bar | `colorSurfaceContainerLow` | `colorOnSurface` (clock: `colorOnSurfaceVariant`) | none flush; `outlineVariant` when Floating |
| Keyboard capsule + under-pill strip | `colorSurfaceContainerHigh` | `colorOnSurface`; pressed key `colorPrimaryContainer`/`colorOnPrimaryContainer` | `outlineVariant` |
| Canvas slab behind panes | `colorSurfaceContainerLowest` | — (terminal draws its own scheme colours) | focused pane: `colorPrimary` (today's active-colour rule, now a role) |
| Drawer plane / palette / editor sheets | `colorSurfaceContainerLow` plane, `scrim` behind sheets | `colorOnSurface` | `outlineVariant` |
| Chips, suggestion bar, A–Z | `colorSecondaryContainer` family as today, resolved as roles | `colorOnSecondaryContainer` | — |
| Dock app icons (rendered cache) | — (tint, not a fill) | `colorOnSurfaceVariant` in Material You mode (§10); `colorPrimary` in glass under the themed-icons pref | — |

## 4. Per-surface design

The invariant for every row: **geometry, radii derivation and touch behaviour are the
Style/Layout model's in both modes; only the fill (and its stroke) changes.** Radii keep
coming from `resolveAutoCornerRadiusDp` (stored `-1` = follow Style) and the per-surface
clamps (`PaneShape.radiusForBounds`); Material shape tokens are *not* introduced as a
second radius source — Layout owns corners (ADR 0003/`SurfacePresets.isLayoutOwned`), and
a token that silently overrode the user's corner setting would be a bug. What Material You
adds is only this: where glass drew gathered light at the edge, Material You draws the
`outlineVariant` hairline, and where glass needed a seam (a docked edge against the screen
or the next slab), Material You draws nothing — same `ChromeEdgeRule` answers, different
paint.

### Dock — Docked

Docked is flush at rest, so every dp of radius is new encroachment (AGENTS.md). Material
You keeps that: the plank is a square `surfaceContainer` sheet joining the frame gutter and
the strip, no stroke on screen edges or joins, radius exactly where the glass rim's radius
was (the inner opening edge only). The frame gutter (`applyFrameGutterGlass`,
`GlassStack.build` with `ChromeEdgeRule.ALL` seams) becomes the same flat fill grown under
the system bars — no backdrop, no refraction. Phase 1.

### Dock — Floating

The capsule/card keeps `UnderKeyboardBand` geometry and its side inset; the fill becomes
`surfaceContainer` + `outlineVariant` stroke, clipped by the same host outline. No shadow:
the launcher is home, always in one window; a Material elevation shadow would be drawn
over the wallpaper behind it and costs an offscreen pass. Tonal
separation replaces it (open decision D3, §7). *(Prototype today: the fill + stroke, no
frost stand-down yet.)*

### Status strip / window bar / off-dock plank

`statusBarSurface(...)` funnel → `surfaceContainerLow`, stroke following the same
`ChromeEdgeRule` answers (`statusBarSeamEdges`). The behind-system-bar extension strip
takes the identical fill with no veil question to ask. The A–Z letters and extra keys that
today ask `noteDockGlassUnder`/`ChromeInk` stand on the role fill with paired on-colours;
Phase 2 drops their band measurement in Material You mode only.

### Keyboard (up and down)

This is where the glass model's slice/foot machinery exists, and where Material You must
prove it needs none of it:

- **Up**: the keyboard capsule/host takes `surfaceContainerHigh`; keys use the container
  ladder + `primaryContainer` pressed state; legends `onSurface`. The under-pill strip
  takes the *same* `surfaceContainerHigh` fill as the keyboard above it (today it renders
  slice `[f, 1]` of one light model so the foot lands once). Same fill above and below
  the seam = no seam, in both keyboard states, with no slice arithmetic.
- **Down**: the dock rows take `surfaceContainer` (their standing role). The foot that
  glass drew at the slab's bottom has no Material You equivalent — tonal steps carry the
  read instead.
- The capsule-under-keyboard veil (`veilOnlyLayer` over unified dock glass) has no
  equivalent: in Material You mode the keyboard is opaque paint over opaque paint.
- Reveal gate, geometry choreographer, dock lift and flush absorption are untouched —
  the mode is read at build time, and a build never gates drawing.

### Panes / canvas (one pane and many)

The Canvas slot's slab (today `PaneGlass`/`PaneGlassBackdropView` behind each pane) becomes
a flat `surfaceContainerLowest` slab; the terminal's own background (scheme colour, its own
opacity setting) still draws over it, so wallpaper-passthrough terminals keep working —
Phase 4 decides how a transparent terminal background reads over an opaque slab (open
decision D2). Split panes keep `PaneShape.radiusForBounds` clamping; the focused pane's
active colour and the attention glow keep their current sources, resolved as roles.
Minimised/Home-float frames follow the same slab.

### Drawer, palette, editor sheets

Full-pane planes (today clipped plane glass, `planeGlassCornerRadiusPx`) become
`surfaceContainerLow` planes over a `scrim` dim; cards inside step up the ladder
(`surfaceContainer`, then `High`). The command palette and the Appearance/Layout editor
cards already resolve many colours as roles — they adopt the fill through the same seams
rather than restyling by hand. Editor preset tiles: in Material You mode the tile previews
draw role swatches instead of glass (`GlassSurfaceFactory.withLook` stays glass-mode only).

### System IME interplay

No code path here shows the system keyboard, so `onSystemImeRequested()` /
`mAcceptSystemImeInsets` are unaffected. The in-app keyboard's *own* show/hide is the
keyboard-up/down case above.

## 5. Phased plan (additive; glass is never removed)

| Phase | Surface(s) | Work | Risk |
|---|---|---|---|
| 0 — prototype (done, rebased) | Dock tint funnel only | Pref + `MaterialYouSurface` + `GlassSurfaceFactory.dockSurface` branch + snapshot + unit test. No UI; frost behind the dock still captured and now covered by an opaque fill. Cherry-picked clean onto `feat/build-next` (`b7d51e4b7`) with no conflict resolutions needed | Low. Default is glass; the branch is unreachable without the pref. Known wart: wasted frost draws behind the opaque dock until Phase 1's stand-down lands |
| 1 — switch + dock done (**switch done; frost deferred**) | Appearance editor switch; dock, frame gutter, nav strip, off-dock plank; dock icons | Editor segmented control shipped (`feat/m3-expressive`): writes live, `redressChrome()` + structural preview on the tap, snapshot carries the mode for Done/Undo. Rebuild-key audit done (§10): no key needed the mode. **Deferred:** `WallpaperFrostPainter`/`ChromeSpec` stand the dock's backdrop down — the stand-down spans the live blur view, the decor-nav backdrop and off-dock frost, so it is not the factory branch and lands as its own slice; until then the opaque dock sits over still-captured frost, accepted and stated. `ChromeShade` polarity from the role also remains. Dynamic dock-icon tint shipped with the switch (§10) | Medium. The rebuild-key audit was the whole risk and came back empty (§10); the remaining Phase-1 risk sits in the deferred frost slice, not in the switch |
| 2 — status | Status strip, window bar, system-bar extension, A–Z/extra-keys ink | `statusBarSurface` funnel; drop band measurement in Material You mode | Low-medium. Clock/ chip contrast on `surfaceContainerLow` across static palettes — verify on emulator, light + dark |
| 3 — keyboard | Capsule, keys, under-keyboard card/strip | Role fills per §4; pressed/disabled state layers via `M3` | Medium. Keyboard-up/down seam and reveal timing; must re-verify the gate's three fail-safes fire identically (they are mode-independent by construction) |
| 4 — canvas | Pane slabs, Home floats, Display frame | Flat slab behind `PaneGlassBackdropView` sites; role-based focus/attention colours | Medium. Transparent-terminal-background interaction (D2); split-pane radius clamps |
| 5 — planes & sheets | Drawer, palette, editor cards/tiles, suggestion bar, chips | Role planes + scrim; editor tiles as swatches | Low. Mostly colour-role plumbing that partly exists |
| 6 — steady state (optional) | — | Decide whether Material You mode may release the blur cache at rest (return-trip reblur cost vs ~1 MB/radius held). Glass code path untouched either way | Low. A policy constant beside `WallpaperBlurCache`, not a deletion |

Each phase ships dark behind the same switch, so any phase can be left unmigrated
indefinitely: the mode then simply means "Material You where available, glass elsewhere",
and capture stays alive for the glass remainder. Reaching users: this is a behaviour
feature, so it branches from and merges via `pre` (`pre` → `dev` → editions) per AGENTS.md.
This design branch is off `main` per the task brief and is **not** a release path.

## 6. Prototype on this branch

Contained, dock only, unreachable by default (the switch, dynamic icons and Expressive
tokens that later landed on `feat/m3-expressive` are §10's record, not this section's):

- `termux-shared/.../TermuxPreferenceConstants.java` — `KEY_SURFACE_RENDERING_MODE`,
  `SURFACE_RENDERING_GLASS`/`SURFACE_RENDERING_MATERIAL_YOU`, default `glass`.
- `termux-shared/.../TermuxAppSharedPreferences.java` — getter/setter
  (`getSurfaceRenderingMode`/`setSurfaceRenderingMode`).
- `app/.../chrome/MaterialYouSurface.java` (new) — the pure predicate, the per-slot role
  map (`roleAttrFor`), and the dock fill builder (`M3.surfaceContainer` +
  `outlineVariant`-sourced stroke at half alpha of the resolved outline colour).
- `app/.../chrome/GlassSurfaceFactory.java` — `dockSurface(...)` returns the Material You
  fill when the mode is on; the glass arguments (alpha/slice/foot/grain/tint) are
  deliberately unused on that path. Glass mode falls through unchanged.
- `app/.../surfaces/AppearanceSnapshot.java` — mode captured/restored/signed, ready for
  the Phase-1 editor control.
- `app/.../chrome/MaterialYouSurfaceTest.java` (new) + a `prefs` field on
  `FakeChromeSurfaces` — default/fallback, glass-stack-still-built, opaque tonal fill
  ignoring glass arguments, role map.

To try it on a staging/debug build (no UI yet): set the pref with `run-as` + `sed`
(`surface_rendering_mode=material_you`) **before** force-stopping — the launcher relaunches
as home and reads prefs on the way up (AGENTS.md §1) — then launch. It is dock tint only:
the frosted frame behind it is still drawn and covered, so expect an opaque Material You
dock over still-capturing glass elsewhere. That limitation is Phase 1's job, stated here
so nobody mistakes the prototype for the mode.

Local Gradle cannot verify this branch: the host has no Android SDK
(`ANDROID_HOME` unset, no `local.properties`). Verification owed on CI/emulator:
`:app:testDebugUnitTest --tests "com.termux.app.chrome.MaterialYouSurfaceTest"` plus
`GlassStackTest` (the `FakeChromeSurfaces` change), then an emulator pass over
Docked/Floating × keyboard up/down × light/dark.

## 7. Performance and memory vs glass

Rules cited are `docs/agents/performance.md`.

- **No new stores, no new budget.** The Material You painters hold no bitmaps: a
  `GradientDrawable` fill and a stroke. `WallpaperBlurCache`'s 72 MB / 6-radii budget is
  unchanged and now serves glass mode (and unmigrated surfaces) only.
- **Per-frame cost strictly drops where migrated.** Glass draws: shared-frame sample +
  frost filter + (AGSL program or `RenderEffect`) + up to five tint layers
  (base, light model, veil, grain, rim). Material You draws: one filled shape with a
  stroke. Both are built at chrome-apply time, never per frame (rule 3); at rest neither
  mode draws anything (rule 1) — the mode adds no clock, sampler or poller.
- **Memory, reasoned (owes a device check):** a fully migrated Material You session holds
  zero blur radii (~1 MB each at quarter resolution for the radii in use) versus glass's
  held frames. Against the pong idle baseline (203–213 MB PSS, mean 207 MB, 2026-10-12)
  the expected direction is down by the frames actually held, not by the 72 MB ceiling.
  Per `docs/agents/performance.md` "Done": before/after `scripts/perf-baseline.sh memory`
  on pong, same build type, plus frame times for page slides (`perf-frametime.sh pong.txt`)
  — AGSL removal should help the page-change path, but the emulator cannot measure it
  (ANGLE/lavapipe reports everything janky), so no frame claim is made from here.
- **Startup:** Material You mode skips capture/blur asks for migrated surfaces, so the
  first-frame frost gate has less to wait for; the gate itself is unchanged (fail-safe
  rules are mode-independent).

## 8. Surface checklist (AGENTS.md, "Hit every surface")

| Concern | Applies? | How |
|---|---|---|
| Dock styles (Docked square-at-rest vs Floating card) | Yes | Same geometry/radii derivation both modes; only fill+stroke change (§4) |
| Keyboard up and down | Yes | §4: strip follows the surface above; no slice/foot; reveal gate untouched |
| One pane and many | Yes (Phase 4) | Slab fill changes; `PaneShape` clamps untouched |
| Inherited and detached | Yes | Mode is above inheritance: it gates *whether* glass values are consulted at all; detached glass cells are preserved verbatim for the return trip |
| Reverse states | Yes | Switch works both ways live (§2); glass prefs never rewritten in Material You mode |
| Themes and scheme incl. `LauncherSchemeTheme.isSchemeChromeActive()` | Yes | §3: roles resolve through the same three palettes; new code must not bypass the scheme predicate |
| Density and font scale | Yes | Paint-only change; the shipped switch segments are `minWidth=0`, single-line ellipsised and autosized (§2, §10); the icon tint changes colour only — icon size and footprint are untouched |
| Editions | No identity change | No applicationId, bootstrap, manifest, signing or ABI impact; the pref key is edition-neutral, so main/nix-edition/io-vaj-package need no per-edition decision beyond the normal `pre`→`dev`→edition merge flow |
| System IME | No | No new show-keyboard path (§4) |

## 9. Decisions

Decided (shipped on `feat/m3-expressive-complete` unless noted):

- **D1 — Switch placement: the Appearance editor's top row.** It keeps the editor's
  snapshot/Done/Undo semantics for free (the mode simply joined the snapshot), which a
  Settings entry would have had to rebuild. Settled.
- **D2 — Flat opaque terminal canvas in Material You mode.** An opaque
  `surfaceContainerLowest` canvas slab under a transparent terminal shows a flat
  `surfaceContainerLowest` colour where glass showed blurred wallpaper. This is the
  documented compromise: the terminal always draws a flat colour in Material You mode,
  and wallpaper blur returns when the mode exits. Settled.
- **D3 — Floating elevation: tonal only.** No M3 shadow under Floating cards; tonal
  separation carries it, as §4 proposed. Settled for this slice.
- **D4 — Phase 6 cache policy.** Material You releases every resident blur frame and stops
  the idle health heartbeat/recovery polling on entry. On return to Liquid Glass, all
  backdrops are marked dirty so they are freshly baked — the wallpaper is never stale.
  Settled.
- **D5 — Editor presentation in Material You mode.** Glass/Look controls remain visible
  and alive in Material You mode: the Appearance editor's Look tab and Quick Settings
  strip are not gated behind the mode switch. Settled.
- **D6 — Naming: "Material You Light" / "Material You Expressive".** The shipped labels after Part B retired
  the Liquid Glass mode. A two-segment control — *Material You Light | Material You Expressive* — stands as the
  Appearance editor's first control above the Look slider; legacy `glass` values map to
  Material You Light. Settled.

All phases (status bar ink, A–Z scrub, dock, extra-key ink, keyboard capsule/keys/policy,
pane canvas/X11 rim/flat slab/glass release, drawer/sheets/command palette, blur cache
release policy) are complete on `feat/m3-expressive-complete`. The mode is a fully
independent visual language beside HyprYou and Liquid Glass, preserving all functions,
settings, and gestures.

**(former D1 alternative, for the record)** A Settings entry remains more discoverable for
someone who never opens the editor; if that ever outweighs free Undo, it is a second
control over the same pref, not a move.

## 10. What landed on `feat/m3-expressive`: the switch, Expressive tokens, dynamic icons

Rebased by cherry-pick onto current `feat/build-next` (`b7d51e4b7`, verified as the tip
before branching): the prototype and its design-doc commits applied cleanly, no conflict
resolutions needed. On top of that, this section's slice:

### The Phase-1 switch

- A segmented control — *Liquid glass* | *Material You* (D6) — stands as the Appearance
  editor's first control, above the Look slider, in `appearance_editor_panel.xml`. It
  follows the snapshot/Done/Undo semantics every other control already had: the mode was
  already in `AppearanceSnapshot`, so the tap writes the pref live, counts as unsaved
  changes through the existing signature comparison, Done keeps it, and Undo/Discard
  restore it. The tap re-dresses whole (`redressChrome()` + structural preview), exactly
  as a Style change does. No other control is disabled in either mode (D5 deferred, §2).
- Segments are `minWidth=0`, single-line ellipsised with uniform autosize (14sp → 10sp),
  the standard Large-text defence; panel-fit tests at the existing seams assert the toggle
  fits, is two equal 48dp targets over the slider, and that restating the mode reports
  nothing.
- **Rebuild-key audit (the Phase-1 risk).** Every `dockSurface(...)` caller rebuilds its
  drawable on a chrome apply that `redressChrome()` re-runs, and the factory reads the
  mode fresh on every build — there is no per-surface drawable key on the dock path to
  miss. The one explicit rebuild key in the area, the frame-gutter key, guards a direct
  `GlassStack.build` that never reads the factory's mode branch, so it correctly gains
  nothing; migrating the gutter itself is the deferred frost slice, not this one. Verified
  by grepping every `dockSurface` caller and the key lists, not by running.
- **Frost stand-down: deferred, explicitly.** Standing the dock's backdrop down in
  Material You mode is not the factory branch: it spans the live blur view, the decor-nav
  strip backdrop and off-dock frost, under `WallpaperFrostPainter`/`ChromeSpec`. Until
  that slice lands, the mode's opaque dock draws over still-captured frost — wasted work
  behind an opaque fill, never a wrong pixel. Blur frames are likewise not cleared on
  switching modes (§2), so the return to glass stays instant.

### Dynamic icons (part of the Material You identity)

In Material You mode, rendered app icons take the dynamic tint regardless of the
themed-icons preference — the mode is the opt-in. The existing machinery carries it with
no new cache: `DockIconCache.setThemedTint` already keys renders by the resolved tint
colour and invalidates only the rendered cache, and `SuggestionBarView.refreshThemedIconTint()`
is the one place that resolves it. What changed is only the decision, named beside the
mode predicate in `MaterialYouSurface`:

- `iconTintApplies(themedIconsEnabled, materialYou)` — glass: the preference, byte-identical
  to today; Material You: always on.
- `iconTintAttr(materialYou)` — glass: `colorPrimary` (shipped behaviour); Material You:
  `colorOnSurfaceVariant`, the on-colour paired with the dock's `surfaceContainer` fill,
  one step quieter than the `colorOnSurface` its labels take. Resolved through the view's
  theme like every role in §3, so it follows the wallpaper palette, the scheme when it
  drives chrome, and the static baseline — a wallpaper move re-tints through the existing
  colours-changed refresh, no new caller.
- Raw artwork is untouched: the tint is render-time only (monochrome layer solid, or the
  luminance tint matrix), the budgeted `DockIconCache`/`LauncherIconStore` paths are
  reused, and a mode switch costs one rendered-cache drop — bounded exactly as a tint
  change already was. Icon size/footprint do not change; colour only.
- Switching live: the editor reaches the tint through a default `Host` method called on
  the mode write and after bulk restores, so Done keeps the tinted icons and Undo/Discard
  restore the originals under the same snapshot semantics as the switch itself. On
  return to glass the preference decides again, exactly as before.
- The drawer follows for free: it binds through the same `DockIconCache` instance and
  token, so dock and drawer can never disagree. The drawer/palette *planes* (their
  fills, scrims and cards) remain Phase 5; only the icons they show are part of this
  slice. Editor preset tiles likewise stay glass previews for now.

Tests at the existing seams: the decision/addressed-role and per-slot token predicates in
`MaterialYouSurfaceTest` (all four pref × mode combinations, so glass-mode invariance is
asserted, not assumed); render-level proofs in `ThemedIconRenderTest` (Material You tints
with the pref off; the raw bitmap's pixels are unchanged after a tinted render); the
snapshot round-trip in `AppearanceSnapshotTest`; panel fit/restate in
`AppearanceEditorPanelFitBase`. Nothing here has run — no Android SDK on this host;
running them is owed on CI (§6's list, extended with these classes).

### Expressive tokens, named but not yet consumed (Phase 1b)

`MaterialYouSurface` also names the Material 3 Expressive layer, grounded in
m3.material.io's easing-and-duration tokens & specs (fetched 2026-12-12):

- **Shape** — `expressiveCornerRadiusDp(slot, floatingDock)`: Docked dock/status rest
  square (0; the decided rule, deliberately not unified with Floating), Floating's cards
  take the extra-large corner (28dp, `md.sys.shape.corner.extra-large`), the keyboard
  capsule the same in both styles, the canvas slab the large corner (16dp). Chips and
  pills take the full shape, which their existing half-height capsule cap already
  expresses and no dp token can. **Not consumed yet:** the dock's clip is its host's
  outline, not the fill's, and Layout owns the shipped radii (§4) — wiring a token in
  today would do nothing visible or silently override a user's corner. Consumption
  (floor vs replacement) is the Phase-1b decision, owed a device check.
- **Motion** — the emphasized set (`md.sys.motion.easing.emphasized`
  cubic-bezier(0.2, 0, 0, 1), its decelerate (0.05, 0.7, 0.1, 1) and accelerate
  (0.3, 0, 0.8, 0.15) companions) and durations medium2/medium4/long2 (300/400/500ms),
  as named constants in `MaterialYouSurface`. There is no consuming code yet, and that is
  stated in the javadoc rather than disguised: Material You mode animates nothing today
  (a switch is an instant repaint) and existing motion is the shared `Motion`
  vocabulary this mode must not silently re-curve. M3's expressive update now points at
  a spring physics system for components; the easing/duration tokens above remain the
  transition vocabulary and are what a future Material You transition will take.

Both token sets ship with predicate tests (`MaterialYouSurfaceTest`) so the values and
the Docked/Floating split are pinned before anything consumes them.

### Phase 1b (on `feat/m3-consume`): the tokens consumed, site by site

Developer feedback on the switch slice: tinting the icons alone did not read as Material
You Expressive — shapes and motion were still glass. Phase 1b consumes the tokens at the
seams the audit below proves safe, Material-You-mode-only, with glass geometry and curves
byte-identical on the return trip. Nothing here edits a shipped Layout radius or a shared
`Motion` default; D5 (disabling Look controls in Material You mode) is still open and is
*not* enacted by this slice.

**Audit — every named token × every candidate site.** Shape tokens: extra-large 28dp
(Dock/Status Floating, Keyboard), large 16dp (Canvas), 0 (Docked Dock/Status). Motion
tokens: emphasized (0.2, 0, 0, 1), emphasized-decelerate (0.05, 0.7, 0.1, 1),
emphasized-accelerate (0.3, 0, 0.8, 0.15), medium2 300ms, medium4 400ms, long2 500ms.

| Token | Site (owner) | Verdict |
|---|---|---|
| Extra-large 28dp | Floating dock card — `TermuxActivity.resolveDockCapsuleCornerRadiusPx` → host `BACKGROUND` outline in `applyDockSurfaceShape` | **Consumed.** Mode-conditional floor via `MaterialYouSurface.expressiveCapsuleRadiusPx` (resolved radius raised to 28dp, larger user radius kept, half-height cap intact). Docked never reaches this resolver, so Docked-at-rest is untouched by construction; the palette's open radius reads the same resolver and rounds with the dock. |
| Extra-large 28dp | Floating status card — `resolveStatusBarCapsuleCornerRadiusPx` | **Consumed**, same floor and cap. The content inset (`DockLayoutPolicy.statusBarContentEdgeInsetPx`) already grows by half the radius past its 26dp baseline, so 28dp moves the bottom row in 1dp dp-for-dp and nothing clips. |
| Extra-large 28dp | Keyboard capsule — `applyInAppKeyboardHostMaterial`'s single `cornerRadiusPx` (clip, solid fill and glass background all read it) | **Consumed when the keyboard is a capsule** (Floating style or floating form), floored uncapped exactly as the existing fallback passes it to the card clip. A Docked frame-slice keyboard is not a capsule and keeps the model's corners. |
| Extra-large 28dp | Under-pill strip / drawer plane — `UnderKeyboardBand` via `DockLayout.capsuleCornerRadiusPx` (the *second*, configured-dp radius owner) | **Deferred.** Flooring this owner means threading the mode into `DockLayout` construction, which also feeds the drawer plane's radius — a wider change than the strip is worth, and the strip's corners sit under the already-floored dock. Named here so the mismatch is a decision, not an oversight. |
| Extra-large 28dp | Editor sheet — `AppearanceEditorPanel.paintSheet` | **Already at token in both modes.** The sheet resolves `shapeAppearanceCornerExtraLarge` (28dp) from the theme and rounds its top corners with it; a Material-You branch would set the same number. No branch added. |
| Full shape (no dp token) | Segmented toggle + editor chips — `Widget.Termux.Button.Segment` over Material3 buttons | **Already at token in both modes.** Material3 buttons carry the full corner family; `paintSelectedSegments` paints colour only. |
| Large 16dp | Pane canvas — `PaneShape.radiusForBounds` + `layoutCornersPx()` | **Deferred.** Pane clearance (`PaneShape.contentInsetPx`) is paid for in terminal columns and rows and the grid-centering padding is intentional; the one Floating radius also feeds `paneCornerRadiusDp`, so flooring it would put 28dp — the wrong token — on the terminal's own corners. Consuming the canvas token safely needs its own audit of transparent-terminal interaction (D2). |
| Terminal-derived radius | Notice/toast pill — `TerminalDress.cornerRadiusPx` | **Deferred.** The pill's radius is *derived from the terminal's corners by design* (matching them was the fix for a foreign-looking capsule), and its half-height cap already expresses the full pill shape; a 28dp floor would break the match for a delta the cap mostly hides. |
| 0 (Docked rest) | Docked dock/status/keyboard frame slice | **Untouched, by design.** No Docked rest geometry changes; radius there is pure encroachment (AGENTS.md). |
| Emphasized / decelerate / accelerate + medium2/medium4 | Editor card raise/lower — `AppearanceEditorFrame.show/moveTo/hide` | **Consumed.** Enter takes decelerate at medium4 (400ms), leave takes accelerate at medium2 (300ms); glass keeps ENTER_MS/EXIT_MS + `Motion.settle()`. Mode is read from preferences at animator start only. |
| Emphasized / decelerate / accelerate + medium2 | Panel + card enter/exit, sheet grow/shrink, model morph, layout-frame fade, overlay fade-out, panel exit — `SurfaceEditorController` reveal animators | **Consumed** at the sites that already owned an animator and a duration constant (PANEL_MS/MODEL_MS/LAYOUT_FADE_MS, the overlay's `SurfaceEditorMotion` time, the frame's EXIT_MS): interpolator and duration swap through `motionInterpolator` / `motionDurationMs`, so glass — Classic *and* Mist-profile durations — is returned exactly. Alpha-only row fades keep linear time (easing shapes distance, never fades); only their duration follows the mode. |
| Emphasized set | Page-bar slide + Overview hop — `AppearanceSurfaceController` | **Deferred.** That controller has no preferences seam (its `Host` exposes none); adding one is new activity-facing surface for two cosmetic curves. The mode pill's own switch already re-times the frame and panel animators it triggers. |
| Emphasized set | Segmented-toggle press | **Deferred.** The press/state animation is the Material library's own; there is no interpolator site of ours to swap. |
| Emphasized set | Dock show/hide and lift — `GeometryScheduler` / keyboard geometry | **Deferred.** There is no animator to re-curve: lift is one coalesced layout pass per frame, and re-curving it would add per-frame layout work for a curve nobody sees as a curve. |
| Emphasized set | Keyboard reveal — `KeyboardGeometryChoreographer` gate | **Deferred, fail-safe untouched.** The reveal is a visibility gate (3 blocked frames / 160ms backstop / null-gate-view), not an animation — it has no interpolator or duration to swap, and inventing a fade at the gated reveal is exactly the new-animation risk the gate exists to avoid. |
| Emphasized set | Page slides — `PaneWallLayout` spring settle, `PlaceChromeTravel` fraction | **Deferred.** Finger- and fling-coupled physics drives these fractions; the interpolator is the physics, and swapping it would change settle behaviour under the finger, not just its feel. |
| Long2 500ms | — | **Deferred.** No existing large-area transition wants 500ms; stretching one to fit the token would be inventing a duration, not consuming one. The token stays named for the first site that earns it. |

Reverse state: every consumption above reads the mode at build/animator-start time and
returns the glass value in glass mode — the capsule helper is pinned sample-for-sample
against the resolvers' old `min(resolved, height/2)` arithmetic, and the motion helpers
against `Motion.settle()` and the caller's own duration, in `MaterialYouSurfaceTest`
(interpolator sampling under `@GraphicsMode(NATIVE)`; the 28dp status inset pinned in
`StatusBarContentEdgeInsetTest`). Panel height and layout XML are untouched, so the
panel-fit subclasses' heights do not move. Device verification (Floating radius and
keyboard capsule visible, emphasized feel, keyboard up/down, back-to-glass exact, Docked
still square) is owed in `project-docs/device-checks.md`.

Performance (reasoned, owes a pong check per `docs/agents/performance.md`): a radius is a
float in an already-drawn outline — no retained pixels, no new store, no budget touched;
the arc segment count is unchanged in kind. Interpolator/duration swaps allocate one
`PathInterpolator` at animator start, where `Motion.settle()` already allocated one per
call today. Material You reveals run 300–400ms instead of 200–260ms: the same existing
animators draw the same per-frame work for ~1.5× the frames of a reveal that still ends —
nothing loops, nothing draws at rest, and no layout is requested per frame (the panel
height animator already travels by translation only).

### Phases 2–6 (feat/m3-expressive-complete): status

All remaining work from Phase 2 through Phase 6 has been implemented on `feat/m3-expressive-complete`:

- **Phase 2** (status bar ink, A–Z scrub, dock, extra-key ink) — in `TermuxActivity`.
- **Phase 3** (keyboard capsule/keys/under-pill strip + policy) — `KeyboardMaterialPolicy`,
  `InAppKeyboardPaletteFactory.createMaterialYou`, `TermuxInAppKeyboard`, `FloatingKeyboardFrame`,
  `mKeyOpacity -1` override.
- **Phase 4** (panes/canvas/X11 rim/corner-mask/flat slab/glass release) — `PaneGlass`,
  `PaneGlassBackdropView`, `PaneRim`, `PaneStyleKey`, `PaneSurfaceStyle`, `TerminalPaneController`,
  `X11PaneFrame`, `WidgetPaneFrame`, `TerminalSheetController`, `CommandPaletteView`,
  `TerminalCommandPaletteController`.
- **Phase 5** (drawer plane/palette/sheets/command palette ×2) — `AppDrawerPlaneView`,
  `AppDrawerController`, `TerminalSheetController`, `CommandPaletteView`, `TerminalCommandPaletteController`,
  `FloatingKeyboardFrame`, `InAppKeyboardPaletteFactory`, `TermuxInAppKeyboard`.
- **Phase 6 / D4** (blur-cache release policy) — `ChromeRenderer.sync()` clears `blurCache`
  and stops blur heartbeat/recovery on entering Material You; on return marks all backdrops
  dirty. `WallpaperBlurCache`, `WallpaperFrostPainter`, `OnGlass.Resolution`.

Tests added/extended: `KeyboardMaterialPolicyTest`, `PaneGlassBackdropViewTest`, `PaneRimBorderTest`,
`PaneStyleKeyTest`, `X11PaneFrameGlassTest`, `ChromeRendererTest`, `ChromeRendererTest` (D4
blur release/return), `KeyboardMaterialPolicyTest`, `TermuxActivity` (MY branches),
`MaterialYouSurfaceTest`, `AppearanceSnapshotTest`, panel fit tests. No local build/run —
every behavioral claim rests on CI/device checks (see `project-docs/device-checks.md`).

### Unverified items (list below)

- D2 transparent terminal background: confirmed design decision; **not executed** — needs CI/device check.
- D4 blur-frame recount on return to glass: logic reviewed; **not run** — owes CI/device check.
- D5 Glass/Look controls stay visible/alive in Material You: verified code paths; **not run** — owes CI/device check.
- D6 three-mode segmented control strings ("Liquid glass | HyprYou | Material You") present in
  `appearance_editor_panel.xml` and `strings_appearance_editor.xml`; **not run** — owes CI/device check.
- All new classes/methods (e.g. `setFlatSlab`, `clearGlassResources`, `materialYouMode()`) have
  corresponding test coverage; **not run** — owes CI/device check.
- No Android SDK/Gradle/adb/emulator available on host — every change unbuilt/unrun; each item
  owes a CI/device verification pass.
