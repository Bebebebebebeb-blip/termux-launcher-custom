# Agent diary

Living handover for whoever resumes a task mid-flight (sessions die on harness
compaction/token limits). Newest entries first. Update BEFORE long operations
(CI waits, install polls, device verification) and after each result. Diary-only
commits: `git commit --only -- project-docs/agent-diary.md`, pushed with normal
rebase discipline, separate from code commits. CI may be skipped for diary-only
commits (noted below when skipped).

---

## 2026-12-14 (late evening) — Liquid stock restore: archaeology done, symmetric pin chosen

Root cause verified: `SurfaceEditorController.onRenderingMode` pins
`applyLook(HYPR_YOU)` + corners 16 + margin 12 into SHARED slider prefs on
HyprYou entry (`358f83578`) but writes only the mode string on Liquid entry.
Pre-HyprYou (`45099a01d`) the switch wrote only the mode string and Liquid
wore whatever shared values it already had — HyprYou's pin is the leak. All
other HY/MY dress is already mode-gated to the glass fallthrough
(`device-checks-liquid-stock.md` inventory; the one deviation, concentric
stroke, already gated). Redress on flip is complete: `redressChrome()` clears
the applied pane style key and re-dresses chrome+panes unconditionally, dock
icon tint re-resolves, and the bind pill re-dresses live on every notice
(`AppNoticeHostView.showNext` → `TerminalDress.resolve` from the live
terminal fill/radius) — so the pill's HyprYou look is purely leaked values,
no extra seam needed. `applyLook` also re-links every surface to Base, so a
detached terminal blur override (device `terminal_glass_blur_radius=4`)
cannot survive a mode-entry restore in either direction.

Decision — SYMMETRIC PIN, not per-mode slider memory: entering Liquid applies
the stock `liquid` Look whole (`748c4e801`: blur 17, opacity 32, grain 5,
bend 27/18, light 18, specular 35, dispersion 70, clarity 90, vibrancy 130,
classic motion) + square corners + stock margin, exactly mirroring HyprYou
entry. Per-mode memory was rejected: HyprYou entry already wipes Liquid
customs by design (and must stay unchanged per task), so memory would need
to change HyprYou entry too — bigger, and it would preserve HyprYou-mode
tweaks into Liquid, which is the leak the user is complaining about. Wipe
risk therefore does not grow on a Liquid→HyprYou→Liquid round trip; sliders
stay live after entry in both modes as before.

Stock shape values: corners **0 (square)** — user verbatim («панельки не
квадратные» as defect), the tuned-device pre-shipped pin
`terminal_corner_radius=0` (`4c52a806d`, "the ones a tuned device is actually
wearing"), and Docked-stock is square by definition
(`resolveAutoCornerRadiusDp`). Rejected: shipped fresh default 24 (this
install class always had the key stored, never read it) and the -1 sentinel
(under Floating it resolves 20dp, not square — contradicts the user).
Margin: side gap back to shipped `DEFAULT_SURFACE_BASE_SIDE_GAP` (12) via
`writeMargin`, terminal pane gap to the same tuned pin **1** (HyprYou's
gaps_out 12 leak removed). Editor Margin label reads side gap only, so the
decoupled pair displays consistently (it is the pre-HyprYou stock state).

Implementation: extract `SurfacePresets.LIQUID` constant (same instance in
PRESETS), Liquid branch in `onRenderingMode`, constants+javadoc in the
controller. Tests: new `RenderingModeStockRestoreTest` driving the real
controller listener both ways (HyprYou pin → Liquid stock → HyprYou pin,
detached-override re-link, same-mode no-op), plus a `TerminalDressTest`
pin that the pill wears the glass dress in glass mode after hypr_you.

## 2026-12-14 (late evening) — Opaque-pane correction landed + verified; Liquid-stock task opened

Opaque-pane arc (`d66293152` + test fixes `eda3ef737`, `0a34326a8`): CI
`49321533425` compile fail (stray parens), `49324576498` margin-pin fail (band
paints red over slab on first draw — pins accept either opaque face) plus an
unrelated Robolectric flake, then `49332475422` SUCCESS at `0a34326a8`.
Installed `1.3.0+dev.0a34326` (`firstInstallTime=2026-09-16 20:00:16` unchanged,
pid 25322; transparent-pane build backed up as
`~/install-final/backup-b06a504.apk`). Device proof in `~/now15b-check.png`
(mode `hypr_you`, frame x18-1981 y165-1148; crops `~/now15-corner-*.png`):
inside-rim face opaque slab `(1,4,9)` in margins and behind default-bg text;
outside-rim wallpaper vivid undimmed (left `(12,39,103)`, top `(55,109,204)`,
right `(17,62,147)`, bottom `(23,50,110)`); corner tips follow the arc (BR tip
`(12,127,247)` vs face `(6,7,9)` inside; TL tip `(19,45,116)`; BL tip
`(24,38,57)` vs face `(4,4,7)`; TR tip matches the black wallpaper tower above
it, not the slab). Liquid spot-check deferred (tablet in active use).

NEW TASK opened: restore FULL STOCK Liquid Glass on mode entry. User: in
Liquid mode everything still wears HyprYou (bind pill, no pane blur, panes
not square). Prime suspect already traced: `onRenderingMode` pins HyprYou
look+corners+margin into shared slider prefs on HyprYou entry but writes only
the mode string on Liquid entry, so HyprYou values leak into Liquid. Fix
direction to settle from git archaeology (pre-HyprYou parents, shipped
defaults, `748c4e801`): symmetric stock restore on Liquid entry vs per-mode
slider memory — weigh customs-wipe risk in diary/commit. HyprYou entry pin,
HyprYou pane model, and stock rim geometry gate must not regress.

## 2026-12-14 (evening) — CORRECTION: the pane itself must NOT be transparent

User verbatim: «сама панелька не должна быть прозрачной» — the pane itself
must not be transparent. This supersedes the slab-off half of `754727569`
(the whole-backing-transparent reading of «рамку за панельками сделать
прозрачной»). Note: `b06a504` (transparent pane + undim) was installed the
same evening before this correction arrived; the corrected build supersedes
it (backup as `backup-b06a504.apk`).

Final HyprYou pane model:
1. INSIDE the rim the pane is opaque again: backdrop slab (HyprYou recipe
   tint/opacity, face ~85%) and padding band paint behind/around the
   terminal as originally. The slab/band gating-off parts of `754727569`
   revert (`PaneGlass.apply` transparent dressing, `PaneContentFrame`
   band gate, padding-fill policy HyprYou-off, and the
   `paneBackingTransparent` seam + `PaneStyleKey` carrier removed entire).
2. OUTSIDE the rim arc fully transparent: slab own-clip
   (`PaneGlassBackdropView.roundClipPath`, per-draw capped radius) and band
   rim-inner clip bound both layers at the arc; corner triangles and the
   between-pane / pane-to-window-edge ground show wallpaper directly.
   Square fill points in the tips remain the defect to avoid.
3. NO dim anywhere in HyprYou: `b1117cf7d`'s clear `wallGround` stands
   (outside-pane wallpaper full brightness). Liquid Glass fully stock
   (slab + preset dim); legacy Material You unchanged.
4. Grid square unclipped (`89ea41ca8` stands, test-feed fix `fb0f8b072`
   still valid), rim unchanged.

Tests (`PaneContentFramePaddingTest` HyprYou stack rewritten to the final
model): behind a default-bg cell INSIDE the pane = slab poster painted
(opaque, green in the stub); margin inside the rim opaque; corner-tip
pixels outside the arc alpha 0; explicit-bg corner cells square to their
bounds; rim stroke paints; unfocused mirror (backdrop dimmed) still slab,
not wallpaper. `TerminalSurfacePolicyTest` clear-ground pin and
`liquidSlabStillPaintsBehindTheTerminal` stand as the Liquid/ground pins.

## 2026-12-14 (evening) — Undim fix reviewed; its test feed broke the older corner pins (narrow fix)

Dedupe: the parallel agent landed the undim fix as `b1117cf7d` while this
session was re-deriving it; stand-down honoured, nothing reimplemented.
- Review of `b1117cf7d`: seam is exactly as required — `TermuxActivity`
  passes `freeWindows || isHyprYou(mPreferences)` into
  `TerminalSurfacePolicy.wallGround` (inside the passthrough branch only, so
  opaque mode is untouched) and `wallGroundColor`'s unpainted passthrough
  branch answers transparent under the same condition. Liquid Glass and
  legacy Material You keep the tiled rule (slab dim / folded tint); the
  stored `wallpaper_backdrop_dim` pref is read as before, simply not applied
  to the HyprYou ground — no preset values rewritten. No code defect found.
- CI: `49299663860` died on Maven 429 before compiling. Re-dispatch
  `49302401375` ran the tests and FAILED one pin:
  `hyprYouBackingIsTransparentAndTheGridStaysSquare` line 273
  ("the bottom-left cell stays square"), 10168 tests / 1 failed. Cause is in
  the fix's own test feed: rows 30+ became default-background, so the view's
  bottom rows (and any middle row ≥30) carry no red for the older explicit-bg
  pins. Narrow test-only fix: default background on row 35 only (the row the
  behind-cell pin samples), explicit red resumed at row 36; comments updated.
- NEXT: commit the test fix, push, CI at the new HEAD (queue clear). On
  green: backup current base.apk -> `~/install-final/backup-d05f8da.apk`,
  install, verify version/`firstInstallTime`/pid, brightness proof vs
  `~/now13-check.png` (margin/behind-text pixels full-brightness; the grey
  veil over EXPLICIT-bg cells in split-screen is the system unfocused-window
  dim — do not chase), diary, then `launcherctl notify --id
  wallpaper-undimmed-done` left up. Liquid spot-check + focus-chord only if
  the tablet is idle, else defer here.

## 2026-12-14 (evening) — B installed and device-verified; completion notice sent

- CI `49291840831` SUCCESS at `d05f8da7e` (code `754727569` + grid-square
  revert `89ea41ca8` + corner-sample test fix `d05f8da7e`). Artifact in
  `~/install-final/run-49291840831/..._arm64-v8a.apk`; previous build backed
  up to `~/install-final/backup-d5ef450.apk`. Installed while YouTube was
  foreground; `versionName=1.3.0+dev.d05f8da`,
  `firstInstallTime=2026-09-16 20:00:16` unchanged, pid live.
- Device verification (evidence `~/now10-check.png` mid-crossfade —ignore—,
  `~/now11-check.png` + `~/now11-{tl2,bl2,tr2,br2}.png` settled): the user
  had moved to split-screen (YouTube left ~170px, Termux 2-pane tiling in the
  right window), so frame coords shifted (left pane rim x≈188, grid x≈222,
  frame top y≈100). All three criteria pass at the new coords:
  1. Grid square, not cut: header slate's own square corner painted
     (x200/y111, px (202,112) slate); right-pane grid black runs square to
     x1970 at y1075-1090. No content-arc cut anywhere.
  2. Tips transparent: TL tip pixels (187,101)/(190,104) = (33,33,33),
     identical to outside-frame bg; BR tip (1981,1100) = (36,36,36). No
     square fill point, no frost in the triangles.
  3. Whole backing transparent (B): left margin band frost count 0
     (was 3504 in `now8`); margin pixels equal window bg/wallpaper dim.
     Rim stroke unchanged (54,54,54 line). Bar marks still absent
     (`071f8eaef`), sessions pill centred.
- Consequence to confirm with user: default-bg terminal rows (cells that
  paint no background of their own) now show the window bg (33,33,33)
  through, where the slab tint used to darken them. Readable in now11;
  full-screen apps that paint their bg are unaffected.
- Completion notice sent this evening (`--id corners-backing-done`, left up
  — user had not acknowledged in chat). The FINAL all-done notice after the
  queued shade + per-window free-bind work is still owed by whoever lands it.
- Deferred honestly: Liquid spot-check + focus-chord test (user actively on
  the tablet in split-screen; toggling `hypr_you` live would disturb their
  session). Re-check when the tablet is idle.

## 2026-12-14 (evening) — DEDUPE / STAND-DOWN: parallel corners arc already landed; do not duplicate

- The parallel corners agent (`ses_d8c1b3d29ffeTXDsr9fIddC8fg`) completed the whole arc —
  grid-square revert `89ea41ca8`, backing-transparent B `754727569`, test pin
  `d05f8da7e` — installed as `1.3.0+dev.d05f8da` and device-verified (entry below,
  `0d5daa574`; completion notice `corners-backing-done` already sent and left up).
  Orchestrator independently re-shot `~/now13-check.png` (19:46, 2-pane tiling):
  wallpaper vivid through margins and behind text, no grey veil, rim intact.
- Overlap disclosure: before the stand-down reached this agent, it pushed two commits on
  top of `0d5daa574` from the reopen premise (`~/now10-check.png` split-screen evidence):
  `b1117cf7d` (root ground dim cleared in HyprYou via `TerminalSurfacePolicy.wallGround`
  + tests) and `4e5ef0366` (the REOPENED diary entry below). Per stand-down they are
  reported, not undone. `b1117cf7d` is NOT installed (no duplicate reinstall); CI
  `49299663860` failed on Maven 429 before compiling, so its code/tests have never run.
- OWED DECISION (next agent / orchestrator): keep `b1117cf7d` (re-dispatch CI when Maven
  recovers; test pins must pass; only then consider installing) or revert it as a
  duplicate of the landed B semantics. Do not install it over `d05f8da` on the withdrawn
  premise alone.
- Tree verified clean and synced at this entry. Secondary items from the original task
  (Liquid spot-check, focus-chord) remain deferred honestly — see the `0d5daa574`
  entry below; not covered by either agent.

---

## 2026-12-14 (evening) — REOPENED: remaining veil was the root ground dim, not only the slab

- User on installed `1.3.0+dev.d05f8da` (19:11): «я все еще хочу прозрачный слой позади
  панелек». Evidence `~/now10-check.png` (19:13, split-screen): inside the pane rect the
  wallpaper sits muted grey against vivid pink outside the window. B (`754727569`) was
  necessary but not sufficient. Three distinct veils, pixel-traced:
  1. **Frame band + slab** — fixed by B. On device the slab is GONE (after1 behind-text
     pixels equal margin pixels; backdrop dressed GONE in `PaneGlass.apply` for HyprYou
     terminal panes).
  2. **Root ground dim — the remaining app-owned veil.** In wallpaper passthrough the root
     is painted `TerminalSurfacePolicy.wallGround(...)` = the wallpaper dim (device pref
     `wallpaper_backdrop_dim=87`, i.e. 87% black) uniformly over the whole window. after1's
     margin flat `(33,12,16)` is raw art `(255,93,124)` × 0.129 — dimmed wallpaper, not raw
     art; `(33,33,33)` is white × 0.129. Invisible in fullscreen (outside-pane wallpaper is
     dimmed alike) until split-screen supplied the vivid outside-window reference.
  3. **System unfocused-split dim — not ours.** In now10 even explicit-bg code blocks are
     lifted to grey `(75,67,73)` and the tab-bar black to `(88,83,89)`: a layer ABOVE all
     app content (a slab behind the terminal cannot lift explicit cells). SurfaceFlinger
     lists `Dim layer#0` / `Primary Divider Dim#0` while YouTube is focused. It lifts when
     Termux is focused; do not chase it in app code.
- Fix: `wallGround`'s clear-ground condition (free windows already cleared) now also fires
  for HyprYou's transparent backing — `TermuxActivity` passes
  `freeWindows || HyprYouSurface.isHyprYou(mPreferences)`, and `wallGroundColor()`'s
  unpainted passthrough branch likewise. Root ground is TRANSPARENT in HyprYou: system
  wallpaper at full brightness behind tiling/lone/float panes and in the margins. Liquid
  Glass (slabs carry the dim rule as before) and legacy Material You (tint folded into the
  dim) unchanged; opaque non-passthrough mode does not take this branch.
- Tests: `PaneContentFramePaddingTest` HyprYou stack now carries default-background rows
  (30+) with a behind-cell alpha-0 pin and the production terminal dress mirrored
  (transparent view bg + frame overlay); new `liquidSlabStillPaintsBehindTheTerminal` pins
  the Liquid slab filling margin + behind-terminal. `TerminalSurfacePolicyTest.
  aClearGroundCarriesNoDimForEitherSlabState`.
- NEXT: commit code+tests (explicit paths), this diary entry, push, CI when the queue is
  clear, install (backup current base.apk -> `~/install-final/backup-d05f8da.apk` FIRST;
  `backup-d5ef450.apk` already holds the previous one), verify in plain focused tiling
  (the install relaunch
  focuses the launcher; screenshot as-is, margins + behind-text vs now10 brightness;
  split-screen unfocused will still show the SYSTEM dim — expected), then
  `launcherctl notify --id corners-backing-done` per standing instruction.

---

## 2026-12-14 (evening) — CI red on the new pin only; sample fix landed; re-dispatch next

- Run `49286216665` at `5637b1ca8` (code `754727569`): FAILED in Run unit tests —
  single failure, `hyprYouBackingIsTransparentAndTheGridStaysSquare` line 256
  (first-cell pin), 10166 tests / 1 failed. NOT Maven: that flake killed the
  earlier `49283741963` at `792535ab6`; duplicate dispatches
  `49286070304`/`49286096832` were cancelled by the repo owner.
- Diagnosis: the test's rim drawable (stroke 4, centreline r28 — production
  geometry) paints over the exact corner pixel (~29.7px from the arc centre,
  inside the 26–30px stroke band): blue over red. Production truth: the rim is
  the frame foreground and covers the corner tip; the cell is square beneath it.
- Fix `d05f8da7e` (parallel agent): sample the corner cells a few px inside the
  cell (+4/−5); points still outside the old content arc (r21), so the pin still
  guards against a `dd529630a`-style cut. HEAD at this entry: `d05f8da7e`.
- Install-etiquette foreground poll completed: `bound-expired-still-termux`
  (Mon Dec 14 18:39:52 +06) — device stayed in Termux ≥15 min, so the
  install-once condition is met without another wait.
- Completion notices (orchestrator addendum): when THIS task is fully done
  (installed + verified on device), send one `launcherctl notify` summary
  (`--id corners-backing-done`, lands in the shade under com.termux); close it
  ONLY if the user already acknowledged in chat, otherwise leave it up. Not for
  intermediate milestones. ALSO OWED (recorded here): a FINAL all-done
  notification after the queued shade + per-window free-bind work lands —
  whoever finishes that work sends it.
- NEXT: re-dispatch CI at this HEAD (only when no feat/build-next run
  in_progress; Maven flakes re-dispatch). On green: install per etiquette
  (backup base.apk -> `~/install-final/backup-d5ef450.apk`, arm64 artifact ->
  `~/install-final/run-<id>/`, `pm install -r -t -d`, verify
  versionName/`firstInstallTime=2026-09-16 20:00:16`/pidof), device verify in
  the current 2-pane tiling (screenshot as-is first), secondary Liquid spot-check
  + focus-chord brief or defer honestly, then the completion notification above.

---

## 2026-12-14 (evening) — Interpretation B implemented: whole backing transparent in HyprYou

- Orchestrator clarified the correction with the user: cursor in `~/now9-check.png`
  (~x10,y555, left margin strip mid-height) + «не точка а весь слой на который я
  указываю» — not a point, the whole layer pointed at. So (B), not (A): in HyprYou
  terminal panes BOTH backing layers paint nothing — the `PaneGlassBackdropView`
  slab fill (frost/tint/veil/grain; this is what paints the cursor strip on device:
  flat (64,56,56) between rim x~20 and grid, while the band's edge colours are 0
  for the opencode default-bg rows) and the `PaneContentFrame` padding-fill band,
  plus the terminal's in-view padding slack. Wallpaper shows directly through the
  margins and corner triangles.
- Seam: `PaneSurfaceStyle.paneBackingTransparent()` (default false; TermuxActivity
  answers `HyprYouSurface.isHyprYou(...)` only); `PaneStyleKey` carries it (mode
  flip re-dresses). `PaneGlass.apply(..., terminalPane=true)` dresses a transparent
  pane exactly like a bare one (backdrop GONE, plank released via caller,
  `measureBarePane` still runs); `TerminalPaneController.applyPaneGlass` sets
  `PaneContentFrame.setBackingTransparent(...)` per frame (band gated in
  `drawPaddingFillBand`); `TermuxTerminalViewClient.applyPaddingFillPolicy` turns
  padding fill off in HyprYou so the in-view slack paints nothing either.
- `dd529630a` handling: its content-arc clip was already reverted by `89ea41ca8`
  (grid square again); this commit flips the revert's interpretation-A seam to (B).
  The `2c3b993b7` rim-inner clip is KEPT deliberately: layout clearance puts every
  grid corner cell inside it, so it never cuts a cell — it only stops the view's
  own slack/background square tips painting past the rim arc into the corner
  triangles that must stay transparent. Rim stroke unchanged.
- Scope: tiling focused+unfocused, lone and float panes all dress through
  `applyPaneGlass` over `mPaneFrames`, so transparency holds for each kind (floats
  additionally keep their wrapper clip/shadow). Wall pages and X11 panes call
  `PaneGlass.apply` with `terminalPane=false` and keep their slab in HyprYou
  (a wall page's frost is its own background) — unchanged, noted not forced.
  Liquid Glass (full stock slab) and legacy Material You (current fill) unchanged.
- Loss accepted per the requirement: in HyprYou, default-transparent terminal
  cells now show the sharp wallpaper instead of frost+veil (explicit-bg programs
  like opencode paint their own square bg and are unaffected inside the grid).
- Code commit `754727569` (8 files: TermuxActivity, PaneContentFrame, PaneGlass,
  PaneStyleKey, PaneSurfaceStyle, TerminalPaneController,
  TermuxTerminalViewClient, PaneContentFramePaddingTest). Test flip with
  justification in the test javadoc + commit body: the full-stack test is now the
  HyprYou stack — margin-strip (5,H/2) and bottom-margin alpha 0, corner tips
  alpha 0, first/bottom corner cells red+square, rim stroke painted; Liquid's
  margin fill stays pinned by `PaneGlassBackdropViewTest`. NEXT: push, dispatch
  CI (only when no feat/build-next run in_progress; Maven flakes re-dispatch),
  then install per etiquette (backup -> `~/install-final/backup-d5ef450.apk`,
  arm64 artifact -> `~/install-final/run-<id>/`, `pm install -r -t -d` poll bound
  15 min, verify versionName/firstInstallTime `2026-09-16 20:00:16`/pidof), then
  device verify in the CURRENT 2-pane tiling (screenshot as-is first; UI drive
  only while topResumed is com.termux): after-crops at all outer corners + left
  margin strip vs `~/now9-*.png`/`~/now8-*.png`, bar marks still absent
  (`071f8eaef`), sessions pill centred. Secondary (brief, defer honestly if
  blocked): Liquid spot-check (record `hypr_you` pref exactly, restore exactly),
  focus-chord check after session switch.
- Parallel-agent collision note (2026-12-14 evening, second agent): while this
  entry's CI was running, `754727569` + this diary entry landed on the same
  tree from the other session; nothing was clobbered (fast-forward). Run
  `49286216665` at `5637b1ca8` FAILED on the new test only:
  `hyprYouBackingIsTransparentAndTheGridStaysSquare` at the first-cell pin —
  in the test geometry the cell's exact corner sits ~29.7px from the arc
  centre, inside the test rim's 26-30px stroke band, so the foreground rim
  paints that pixel over the cell colour. Fixed test-only in `d05f8da7e`
  (assert the corner cells a few px inside the cell: still outside the old
  content arc r=21, clear of the rim stroke). CI re-dispatched as
  `49291840831` at `d05f8da7e`; install + device verification follow green.

---

## QUEUED — for the next agent (recorded 2026-12-14, do not start from the transparent-backing task)

1. **Ctrl+Alt+Shift+F / «Свободные окна» must work ONLY in the current window.**
   User request: the chord current window toggles to free windows; other windows
   stay normal tiling. Tentative interpretation — orchestrator confirming
   toggle-back semantics with the user. Next agent: find the current global
   handler/scope first, make it per-window, tests + device check.
2. **Quick-settings shade feature (summary).** Round button trailing the compact
   top row → palette-style panel. Wi-Fi/Bluetooth direct (targetSdk 28) with the
   root `su` lane preferred when granted (`svc wifi`/`svc bluetooth`,
   settings+broadcast for airplane, `svc data`; verify state read-back; graceful
   fallback to the API/panel when no root). Internet/Airplane/VPN are panel-open
   fallbacks. Player block reuses the existing `MediaWidgetView`/`TopPaneFeed`
   pipeline (listener already granted). LocalSend conditional-open only (not
   installed on the device). Per-mode dressing via a `GlassSurfaceFactory` fork.
   «Liquid Glass» RU strings pinned untranslated. Manifest permission additions
   `ACCESS_WIFI_STATE`/`CHANGE_WIFI_STATE`/`BLUETOOTH`/`BLUETOOTH_ADMIN` + an
   editions decision.

---

## 2026-12-14 (evening) — REQUIREMENT CORRECTION: transparent backing, square terminal

User verbatim: «нужно рамку за панельками сделать прозрачную а не края
панельки порезать» — make the frame BEHIND the panes transparent, do NOT cut
the pane's own edges.

- Evidence: orchestrator re-shot installed `d5ef450` in the user's real
  2-pane tiling: `~/now8-check.png`, `~/now8-tl-left.png` (terminal
  tab/header black square corner still pokes toward the rim arc corner
  tip), `~/now8-bl-left.png`, `~/now8-br-right.png`, `~/now8-tr-left.png`,
  `~/now8-tr-right.png`, `~/now8-br-left.png`.
- Consequence: `dd529630a` (grid clipped to the content arc) is the WRONG
  approach per the user — it cuts the pane/terminal itself. It must be
  reversed: terminal/grid SQUARE and unclipped (only the pre-existing
  rim-inner safety clip from `2c3b993b7`, if kept at all, is the outer
  bound — re-examine; user said do not cut pane edges, so the terminal
  keeps its normal content bounds).
- Intended behaviour (interpretation A, confirmation vs B pending with
  user via orchestrator): backing layers behind the pane
  (PaneContentFrame band/background, backdrop slab fill in the padding
  area) must NOT paint outside the rim arc — corner triangles outside the
  arc are transparent, live wallpaper shows cleanly, no square dark fill
  point in the tip. Rim stroke unchanged; pane interior inside the arc
  unchanged. Net: rounded rim defines the pane, outside the arc is pure
  wallpaper, terminal remains a square-edged rect inside.
- Scope nuance pending: (A) transparency only in corner triangles outside
  the arc (above) vs (B) whole backing frame/band fully transparent
  everywhere (no fill in padding margins either). Orchestrator relays a
  correction if the user picks B. Prefer a seam serving both: band/backdrop
  paint clipped to the rim arc (A) is one alpha switch away from fully
  transparent backing (B).
- Pixel tests to write/update: (1) terminal grid NOT clipped — its bg
  squares reach content-bounds corners; (2) band/backdrop alpha == 0 at
  corner-tip pixels outside the rim arc; (3) fill inside the arc unchanged.
- Then: reinstall per etiquette (15-min foreground poll, su pm install),
  re-screenshot the user's 2-pane tiling (focused + unfocused), after-crops
  vs `~/now8-*.png`. Record everything here before reporting.
- Status of the earlier entry below: `dd529630a`/`d5ef45074` installed and
  CI-green, but superseded by this correction. The `now7` verification
  conclusions about the outer rim/backdrop arcs still stand.
- Analysis of `now8-check.png` (pixel-level, left pane frame [18,66], R=24,
  centre (42,90); terminal view [26,70]):
  - Outside the rim arc (corner triangles) the backdrop already paints
    nothing (`PaneGlassBackdropView.roundClipPath`, outer radius) and the
    padding-fill band already paints nothing (`getBandClipPath`, rim-inner
    arc). The white/pink triangles at the TL/BR tips are live wallpaper
    showing through that transparency — desired under (A), not a fill.
  - The dark square points a user sees IN the tips are (i) the terminal
    grid's own corner cells, square and inset by the layout clearance —
    which `dd529630a` cut diagonally to the content arc, the cut the user
    rejects — and (ii) the padding-fill band's corner-square wedges where
    its edge strips run past the view into the frame corners (e.g. slate
    wedge left of the view at y76-99; black patch right of the view at the
    BR corner, x1974-1976 y1087-1091), always clipped to the rim-inner arc
    on their outer side.
  - Fix seam (serves (A) now, (B) later): revert the `dd529630a`
    content-arc clip of the terminal child in
    `PaneContentFrame.drawChild` (grid square again; the pre-existing
    rim-inner clip stays as the outer bound only — layout clearance puts
    every grid corner cell inside it, so it never cuts a cell, only the
    view's own slack/background outside the rim). Band and backdrop keep
    their arc clips — the single seam a future (B) flips by not painting
    the band/backdrop fill at all. `PaneShape.contentRadiusPx` and its
    concentric test go with the revert.
  - Tests: flip the dd529 pins — grid corner cells RED/square at their own
    corners, view bottom corners painted (inside rim arc), frame corner
    tips alpha 0, margin fill inside the arc unchanged (backdrop green).
- Fix committed: `89ea41ca8` "revert(terminal): stop cutting the grid to a
  content arc" (PaneContentFrame, PaneShape, both tests). CI dispatch next;
  install + 2-pane re-shoot after green. Scope (B) still unconfirmed —
  the band/backdrop arc clips are the seam it flips from.

---

## 2026-12-14 — Square pane corners in HyprYou tiling (the corners saga)

### User complaint and evidence

- Square corners still visible around panes in real HyprYou tiling on device,
  despite two earlier fixes. User's words after the marks fix: marks gone, but
  "the edges of the transparency still not rounded."
- Evidence (device screenshots, keep these): `~/now-check.png`, `~/now2-check.png`
  (2000x1200, side-by-side 2-pane tiling, left focused, anime wallpaper),
  `~/now2-tl-pane.png`, `~/now2-tr-pane.png`, `~/now2-bl-pane.png`,
  `~/now2-br-pane.png`, `~/now2-tl-zoom.png`, `~/now2-bl-zoom.png`,
  `~/now2-tr-zoom.png`, `~/now4-check.png`, `~/now4-tl.png`, `~/now4-bl.png`,
  `~/now4-tr.png`, `~/now5-check.png` (later stacked layout over live-video
  blue wallpaper; user's live layout changed between captures).
- Measured in `now2-check.png` (left pane): frame left x=18 (rim 18-19), top
  y=66 (rim 66-67), bottom y=1100 (rim 1099-1100). Outer arc R=24 (16dp at
  density 1.5) is ROUNDED at TL/BL/TR/BR (arc centres TL (42,90), BL (42,1076)).
  Flat colours: maroon (64,31,37) top/upper, grey (64,56,56) lower, terminal
  black runs (1,4,9), slate (22,27,34). Row0 slate y=79-99; black bar
  y=100-120 starting x=49 (a col-2 bg run, char pitch 11px). The square corner
  the user sees is that black bar's corner at abs (49,100) and its siblings:
  explicit-background cell runs of the GRID, inside the arc, forming the inner
  edge of the frost "transparency" band around the terminal.

### Hypotheses tested — dead ends (do not repeat)

1. `07dff89f8` "cut the pane backdrop and the notice pill at their own
   corners" (PaneGlassBackdropView own round clip). Unit-only pass,
   **FAILED on device**: corners still square. Its pixel test dressed the
   backdrop directly after layout with the radius in hand, so it never
   exercised the real dressing seam.
2. `2c3b993b7` "dress the slab with the requested radius, capped at draw"
   (PaneGlass.apply uncapped radius handed to backdrop; PaneContentFrame
   terminal-child clip to the rim-inner arc). Diagnosis was real (dressing at
   inflation capped radius to 0 at size 0) and the code is correct, but
   **FAILED on device**: outer rim/backdrop arc was already rounded; the
   remaining square corners are one layer in. Pixel tests passed but did not
   reproduce the failing layer.
3. Seam-gap colours and the diagonal dark strip at the top seam: NOT the bug.
   The diagonal strip is anime wallpaper art showing through frost (straight
   ~-1.45px/row line crossing pane interiors); seam-gap colours match dimmed
   wallpaper behind the transparent divider (`pane_divider.xml` transparent).
4. `47a9b7250` pinned "bottom corners land on the rim-inner arc and are
   painted" ((9,890) is ~29px from arc centre (30,870), inside R=30). True
   geometry, wrong conclusion: inside the rim arc is not the same as inside
   the CONTENT arc (R-side = 21). That pin was flipped by `dd529630a`.

### Root cause (pixel-proven)

The terminal grid's corner cells sit the layout clearance in from the frame
edges (`PaneContentFrame.onMeasure`: side margin = `max(contentInsetPx(R),
ceil(edgeFloor))`, R = `PaneShape.radiusForBounds`). That puts a corner cell
INSIDE the rim-inner arc (never cut by the `2c3b993b7` clip) but OUTSIDE the
concentric content arc (same centre, radius R - side). The top is worst: the
top margin is short by the renderer's first-row headroom
(`PaneShape.topInsetPx`), so the first cell's corner sits a full inset down
but the side inset across — dist ~18.6 from centre vs content radius 16 on
device (R=24, side=8). Explicit-bg cell runs are painted by
TerminalView/TerminalRenderer starting at grid-left; nothing rounded them.

### Fix

- `dd529630a` "fix(terminal): end the grid at the content arc, not the rim
  arc": `PaneContentFrame.getContentClipPath()` — content box (side inset on
  all edges) rounded at new `PaneShape.contentRadiusPx(R, side)` = R - side,
  concentric with the rim geometry (`radiusForBounds`/`rimInnerRadiusPx`).
  `drawChild` clips the terminal child to band (rim-inner) AND content arcs.
  The child's headroom strip above the content box is unioned into the clip
  path so the straight top edge's slack/padding-fill is not cut (no cell is
  ever drawn above the side inset: top margin + headroom >= side). Fallback
  to the band clip when content radius <= 0. Side-inset formula extracted to
  `sideInsetPx()` shared by `onMeasure` and the clip so they cannot drift.
  Cache keyed on width/height/requested radius/side/content-top (rebuild
  only on change, no per-frame allocation).
- `TerminalView.setEmulatorForTest` widened package-private -> public
  (@VisibleForTesting) so the app-module test can attach an emulator; the
  public `attachSession` path spawns a real subprocess via JNI and was
  rejected for tests.
- Tests: full-stack native-graphics test in `PaneContentFramePaddingTest`
  (`theGridsCornerCellsEndAtTheContentArcNotTheRimArc`): PaneGlass.apply
  dressed BEFORE layout over a green poster + TerminalView with an 80x80
  emulator, every cell red-bg, clipChildren=false, clipToShape=false.
  First-cell corner pixel (gridLeft, firstRowTop) and bottom view corners
  (inside rim arc R=30, outside content arc R=21) must show backdrop green;
  pre-fix they are palette red. `PaneShapeTest.contentArcIsConcentricWithTheOutline`
  pins inset + contentRadius = R. Bottom-corner pin in the older no-band test
  flipped to "cut" with justification.
- `d5ef45074` "test(terminal): round the row top the content-arc test reads"
  (float->int compile fix the first CI run caught).

### Status markers

- Backdrop own-clip (`07dff89f8`): unit-only, failed on device.
- Radius-at-dress (`2c3b993b7`): unit-only, failed on device (code kept, it
  is correct as far as it goes).
- Status-bar place marks (`071f8eaef` "draw no place marks in HyprYou at any
  expansion"): **fixed on device, user-confirmed gone.** Do not regress:
  `expandedMarkScale` is a hard HyprYou gate.
- Grid content arc (`dd529630a` + `d5ef45074`): CI-tested
  (`49270599104` success), installed 17:40 and visually verified on the
  live single-pane layout (now7 crops clean); the explicit-bg corner pixel
  proof on device still owes a same-layout re-shoot (see Remaining).
- Sessions pill centred: was clean in `now2`; re-check in verification shots.

### CI

- `49268203378` FAILURE (compile: lossy float->int at
  PaneContentFramePaddingTest line 219) — fixed by `d5ef45074`.
- `49270599104` SUCCESS at HEAD `d5ef45074` (9m22s, all unit tests +
  arm64 staging build). This is the run the install APK came from.
- No local SDK on this tablet and RAM is tight (~900MB free): local gradle
  cannot configure ("SDK location not found"). CI is the test runner.
  Dispatch rule: never dispatch `debug_build.yml` while a feat/build-next
  run is in_progress. Maven 404 flakes = re-dispatch.
- gh repo slug (exact): `Bebebebebebeb-blip/termux-launcher-custom`
  (derive from `git remote get-url origin`; upstream remote is
  PickleHik3/termux-launcher — never push there).

### Install state

- Artifact: `~/install-final/run-49270599104/termux-app_v1.3.0+dev.d5ef450_termux_apt-android-7_arm64-v8a.apk`
- Backup of the 47a9b72 install: `~/install-final/backup-47a9b72.apk`
  (copied via su from the old base.apk path).
- Install etiquette: `pm install -r -t -d` only when foreground
  (topResumedActivity via su dumpsys) is NOT com.termux; 15-minute poll bound
  then install once anyway. The 15-min poll elapsed 2026-12-14 ~17:27 with
  foreground still com.termux, so install proceeded on the bound.
- INSTALLED 2026-12-14 17:40 (lastUpdateTime): the pm install client call
  timed out at 600s on the agent side (then the harness server restarted),
  but the install had completed server-side. Verified after resume:
  versionName=`1.3.0+dev.d5ef450`, firstInstallTime still
  `2026-09-16 20:00:16`, pidof com.termux = 5225, foreground com.termux.
  Lesson: a timed-out `pm install` client does NOT mean a failed install —
  always re-read versionName/lastUpdateTime before retrying.
- Diary seed commit `2fcd3b9d8` was diary-only and skipped CI by the diary
  rule (code tip remains the CI-green `d5ef45074`).
- Device is the developer's daily-driver tablet, actively in use (YouTube,
  then terminal). NO taps/input injection. Device ops via `su -c` on the
  tablet itself (this shell IS the tablet; bare adb sees nothing).

### Device prefs at time of diagnosis (do not change casually)

`surface_rendering_mode=hypr_you`, `surface_material=glass`,
`terminal_corner_radius=16`, `surface_base_corner_radius=16`,
`terminal_pane_gap=12`, `terminal_padding_fill=true`,
`terminal_pane_dim_alpha=0`, `terminal_glass_blur_radius=36`,
`terminal_glass_grain=8`, `surface_glass_rim=hairline`.

### Remaining / owing (in order)

1. Install `d5ef45074` — DONE 2026-12-14 17:40, verified (see Install state).
2. On-device corner verification — DONE PARTIALLY 2026-12-14 ~17:59
   (`~/now7-check.png`, post-install; pre-fix comparison `~/now6-check.png`
   17:20). The user's live layout at capture time was a SINGLE full-width
   pane (frame [18,66][1982,1101], terminal [26,70][1974,1093] — side margin
   8, top 4, bottom 8, exactly the diagnosed geometry), NOT the `now2`
   side-by-side 2-pane tiling. Recreating that layout would have required
   taps into the developer's active session — not done, per the no-input
   rule. What was verified on the live layout:
   - Corner crops `~/now7-tl-zoom.png`, `~/now7-bl-zoom.png`,
     `~/now7-tr-zoom.png`, `~/now7-br-zoom.png` (140px corners, 4x): rim arc
     rounded at every corner; frost band follows the arc; NO square
     coloured layer pokes into any corner in focused or unfocused state.
   - Diagonal pixel profile (frame-rel (t,t) from TL corner): sharp
     wallpaper outside the rim arc crossing between t=4 and t=8 in now2
     (pre-fix), now6 (pre-fix) and now7 (post-fix) alike — measured crossing
     matches R=24 geometry (t ≈ 24 - 24/√2 ≈ 7.0) — then flat frost; no
     square block inside.
   - Top bar in now7: edges clean (no place marks — `071f8eaef` holds),
     sessions pill ("opencode", 1 of 1) centred at the top. No regression.
   - LIMIT, honestly: the live content at capture (a shortcut-list TUI)
     has transparent default cell backgrounds at the corners, so no
     explicit-bg cell corner was present to pixel-prove the cut on device.
     That proof is the CI full-stack test (run `49270599104`, green). A
     same-layout 2-pane re-shoot with an explicit-bg program at a corner
     still owes a device check when the tablet is free.
3. Secondary items — DEFERRED 2026-12-14 (developer actively using the
   tablet in com.termux throughout; nothing injected, no prefs touched):
   Liquid spot-check (needs pref switch + restart), focus chord test
   (needs `su input` injection into the live session). Wallpaper:
   confirmed untouched — now7 shows the same anime wallpaper as now2; it
   was never changed by this task (backup exists).
4. Do NOT start the quick-settings shade or split-screen work from this
   entry; they are separate queued tasks.

### Next steps for whoever continues

- If install/verification was interrupted: check `versionName` first. If it
  is still `1.3.0+dev.47a9b72`, install the APK path above (backup already
  exists). If it is `d5ef450`, go straight to step 2 screenshots.
- If corners STILL look square after `d5ef450`: re-measure `now2-check.png`
  geometry before touching code — the failing layer identification
  (rim arc vs content arc vs cell-run interior corner) is the whole game;
  two fixes already died from clipping the wrong layer.
- Key files: `app/.../terminal/PaneContentFrame.java` (drawChild,
  getContentClipPath, sideInsetPx), `PaneShape.java` (contentRadiusPx),
  `PaneGlassBackdropView.java` (own clip, roundClipPath),
  `PaneGlass.java` (apply), `TerminalPaneController.java`
  (applyPaneShape/clipToOutline), `terminal-view/.../TerminalView.java`
  (grid offsets, drawPaddingFill, setEmulatorForTest).

---

## 2026-12-20 — Queued #1 DONE: Ctrl+Alt+Shift+F is per-window free windows

**Outcome: DONE, CI green, installed, user-verified on device.**

### What was wrong and why it was redone

The first attempt (`1afe5654c`, later in `139a04639..8c1bda2a7`) bundled two
things. The per-window model was right; the chord remap was wrong: it moved
`ctrl+alt+shift+f` onto `pane.toggle_float`, so the chord hit
`TerminalPaneController.toggleFloatActivePane()` → `FLOAT_TOGGLE_SINGLE_PANE`
→ `TerminalActionDispatcher` raised «Floating requires at least two panes» —
the user's «минимум два окна». Everything was rolled back with
`git reset --hard` to `28770c597` and the old APK (`backup-28770c5.apk`)
reinstalled, then redone from there, taking only the correct half.

### What landed (HEAD `63d92ad9f` on feat/build-next)

- Free windows is **per window**, carried by that window's own saved snapshot.
  `TerminalPaneController.toggleFreeWindows()` operates on `mActiveWindow`
  only; `isWindowFree(Window)` / `isActiveWindowFree()` gate the activity.
  No global mode, no lazy conversion on show, no persistence.
- The persisted `pane_window_mode` preference, its constants
  (`KEY_PANE_WINDOW_MODE`, `PANE_WINDOW_MODE_FREE/TILED`,
  `DEFAULT_PANE_WINDOW_MODE`) and the stored-readers in `FreeWindowPolicy`
  are **removed**; nothing in `app/` or `termux-shared/` reads them (grep for
  the literal `pane_window_mode` in `*.java` is empty). The stale
  `pane_window_mode=free` left in the device's
  `com.termux_preferences.xml` is inert and may be ignored.
- The chord **stays** on `TOOL_PANE_TOGGLE_FREE_WINDOWS` = `ctrl+alt+shift+f`
  in `LauncherToolRegistry` (undoing the bad remap). `ctrl+alt+f` stays on
  `pane.toggle_float`. `KeybindHintModel` keeps `{"f","free windows"}`.
  `REQUIRES_SPLITS` only checks the global `isSplitPanesEnabled()`
  (compatibility mode) — never a pane count — so a single pane is free to
  toggle; that is why «минимум два окна» cannot come back this way.
- Tool copy + `docs/en/Panes_Windows_And_Sessions.md` now say *current window*
  and *other windows keep their arrangement*.

### Verification

- CI run `50500998703` green (10171 tests). One test from the old model
  failed first (`TerminalPaneControllerTest:1478`,
  `freeWindows_savedAndRestoredWindowStaysFreeAndExitsCleanly` assumed show
  converts back); fixed to exit through the toggle, re-run green.
- Installed `1.3.0+dev.63d92ad`, `lastUpdateTime=2026-12-19 21:01:48`,
  `firstInstallTime=2026-09-16 20:00:16` preserved (data intact).
  Backup of the base: `~/install-final/backup-28770c5.apk`.
  APK: `~/install-final/run-50500998703/…arm64-v8a.apk`.
- Smoke screenshot `~/now-free-check.png` (build renders, 3 session tabs,
  wallpaper/pane grid intact).
- **User pressed the chord live on 2026-12-20 and confirmed it works**
  («все я протестил работает») — per-window toggle, no min-2 error.

### Owing / next

- Queued #2 — **Quick-settings shade** — NOT STARTED, no subagent sent;
  to be worked in the main session.
- FINAL all-done completion notice is still owed after the shade lands
  (per `--id` convention; `corners-backing-done` and `liquid-stock-done`
  already sent, `perwindow-free-done` sent with this entry).
- Deferred from earlier (device, not blocking): Liquid spot-check, focus
  chord injection, split-screen bounds overlap (OS-level, documented).

## 2026-12-21 — Quick-settings shade: content lands, then the extra tiles

### What landed

- Stage 1 (`b42477739`, `421a4fd16`) — round button trailing the compact top
  row, empty plane, dressed per-mode. Stage 2 (`a16c831c5`, fix
  `b67f67a4e`) — the content copied from the reference screenshot
  `~/storage/downloads/sgtorkasprava.png`: header (date left, user right),
  the 2×3 tile grid, the edit/power/settings row, notification cards from
  `LauncherCtlNotificationStore`, Clear. Shade is the **last child of
  `terminal_root_container`**, so it sits over terminal, dock, drawer,
  palette and sheet. CI `50780384238` green (10171 tests).
- Stage 3 — branch `feat/quicksettings-extra-tiles` (this worktree), adds
  seven tiles: VPN, Auto Brightness, Airplane Mode, Silent, Screen Record,
  Screenshot, Hotspot. Grid grew to 13 tiles over 7 rows of two.

### The two hidden API traps (cost a CI run each)

`NotificationManager.getInterruptionFilter()` and
`Settings.Secure.NIGHT_DISPLAY_ACTIVATED` are **system API** — `javac`
rejects them. Both states are now read over the root lane (`settings get`)
on the `ROOT` executor, posted back to the main looper, held in `mDnd` /
`mNightLight`; anything the system will not answer for reads as off.

### Ladders used by the new tiles

| Tile | Reads | Writes |
|---|---|---|
| Airplane | `settings get global airplane_mode_on` | `settings put` + `am broadcast …AIRPLANE_MODE`, else `Settings.ACTION_AIRPLANE_MODE` |
| Auto Brightness | `settings get system screen_brightness_mode` | `settings put system screen_brightness_mode`, else display settings |
| Silent | `AudioManager.getRingerMode()` (silent **or** vibrate = no sound) | `setRingerMode`, `SecurityException` → DND policy page |
| VPN | `NetworkCapabilities.TRANSPORT_VPN` on the active network | no lane exists → hands off to Settings (chevron, like Internet/Bluetooth) |
| Screen Record | `pidof screenrecord` | detached `screenrecord --time-limit 180 /sdcard/Movies/…`, stop with `pkill -INT` (SIGINT so the index is written) |
| Screenshot | action, says "Capture" | `screencap -p /sdcard/Pictures/Screenshots/…` |
| Hotspot | `dumpsys wifi \\| grep -m1 ROLE_SOFTAP` (verified: present when up, rc=1 when down) | `cmd wifi start-softap` / `stop-softap` |

Probed on the device rather than guessed: `cmd wifi status` does **not**
report AP state (only `dumpsys wifi` does), `svc wifi hotspot` is not a real
subcommand, and `screen_brightness_automatic` is not a key this build reads
(the canonical one is `screen_brightness_mode`).

### Owing / next

- Merge `feat/quicksettings-extra-tiles` into `feat/build-next`. The
  `QuickSettingsView.java` there is a strict superset of the branch's copy,
  so take the worktree file on any conflict.
- Install the merged build, screenshot the open shade, compare against
  `sgtorkasprava.png`.
- FINAL all-done completion notice still owed after the shade lands.
- Device residue from probing: the saved hotspot config is `ProbeAP`
  (applied but **not enabled**); one junk key `system screen_brightness_automatic`
  may exist — delete with `settings delete system screen_brightness_automatic`.
