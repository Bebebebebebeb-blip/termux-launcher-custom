# Device checks — open beside (split-screen launch)

Checks for the palette's ⧉ open-beside chip (`SplitLaunch`). Kept separate from
`device-checks.md` while the Material You removal is in flight in the same tree.
An item is deleted here once seen.

## Pre-flight on device (Lenovo TB128FU, Android 12 / API 31)

- `su -c "cmd activity supports-split-screen-multi-window"` answers `true`, while
  `pm list features` carries no split-screen feature — the capability probe therefore
  does not use a PackageManager feature (it would hide the chip on this tablet).

## Agent (drivable over adb/su)

- Seen on device (2026-12-14, installed `1.3.0+dev.9bc7b60`): palette query
  "Metrolist" → ⧉ chip on the `com.metrolist.music` row opened Metrolist in a
  system split pair — dumpsys: Metrolist task `split-screen-primary visible=true`
  bounds `Rect(0, 0 - 993, 1200)`, terminal task `split-screen-secondary
  visible=true` and still the resumed activity. Screenshots + dumpsys under
  `/data/data/com.termux/files/usr/tmp/opencode/splitlaunch-evidence/`
  (`pal4.png`, `split_fast.png`, `split_slow.png`, `dump_after_chip.txt`).
  Cleanup verified: force-stop left the terminal fullscreen, resumed, sessions
  intact (`split_final.png`).
  Finding: the secondary task's bounds came back `Rect(170, 0 - 2000, 1200)` —
  overlapping the primary instead of starting at x=993 — so the terminal window
  covered the primary's right part and only a ~170px strip of Metrolist stayed
  visible; a divider drag from the visible seam did not resize the pair, and a
  tap on the strip did not focus Metrolist (terminal stayed resumed). The pair
  itself formed correctly; the bounds overlap is a home-task/WMS quirk to look
  at before calling the halves fully usable. Music-control/media-session
  evidence is still owed (nothing was playing; controls sat under the overlap).

- [ ] A non-resizeable target tapped on its ⧉ chip shows
  "Split screen isn't available for this app or device" and opens nothing
  (no fullscreen fallback). Tested/untested is recorded in the feature report.
- Half assignment (probed 2026-12-14 via `am start --windowingMode` from the
  fullscreen launcher, dumpsys bounds + screenshots in
  `/data/data/com.termux/files/usr/tmp/opencode/splitlaunch-evidence/`):
  mode 3 (split-screen-primary) puts the launched app in the primary half
  (Metrolist `Rect(0, 0 - 993, 1200)`) and the terminal in the secondary half —
  both interactive. Mode 4 (secondary) from a fullscreen caller creates no
  pair at all (launched task lands hidden fullscreen behind the launcher),
  so primary is the only one-launch path and the constant stays.

- Re-reproduced on `1.3.0+dev.2871dda` (2026-12-14) with the palette-chip
  equivalent (`am start --windowingMode 3 -f 0x10200000`, the same bundle
  key + flags `SplitLaunch.launchBeside` sends; dumpsys + screenshots in
  `~/verify-split/`): identical overlap. Fresh dumpsys narrows it:
  the organizer's secondary **root** task bounds are correct —
  `RootTask #3 type=home mBounds=Rect(1007, 0 - 2000, 1200)` — and the
  primary root is `Rect(0, 0 - 993, 1200)`, but the resumed Termux
  activity's **override configuration** stays `Rect(170, 0 - 2000, 1200)`
  (w1220dp, low/old seq), and its window is laid out from that. The same
  stale `Rect(170, …)` override sits on the other home/recents activities
  in that root, while stopped standard activities in the same root report
  a correct `CurrentConfiguration` of `Rect(1007, 0 - 2000, 1200)`. So the
  pair forms correctly and only the home-type activities' override configs
  are not recomputed when the organizer reuses the home root task as the
  secondary root — the 170 may be a leftover from an earlier probe session
  (divider-drag probes) that WMS never rewrites. Ruled out on device:
  launching the target as secondary (mode 4) creates no pair; a divider
  swipe from the seam changes neither root nor activity bounds. Exit is
  clean (force-stop of the target returns the same home task fullscreen,
  sessions intact). App-side there is no seam left to pull: `SplitLaunch`
  sends only the windowing mode, and the `am` equivalent reproduces the
  same bounds, so this is organizer/home-root behaviour, not launch-code
  behaviour. Owing, not blocking: a WMS-level look (why the home root's
  activities keep a stale override; whether a fresh boot/recreate clears
  it) before calling the halves fully usable. Music controls stay
  unreachable under the overlap, so the media-session check above remains
  owed too.

## Developer (a hand on the phone)

- [ ] Daily feel: open beside from the palette with the in-app keyboard up and down,
  and with split panes already on screen — the pair should still leave a usable
  terminal half, and exiting split (dragging the divider away / recent-apps close)
  should return to the normal fullscreen launcher with sessions intact.
- [ ] A work-profile app's row: normal open still works; its ⧉ chip currently
  refuses with the unavailable notice (profile launches cannot carry options yet).
