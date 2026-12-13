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

## Developer (a hand on the phone)

- [ ] Daily feel: open beside from the palette with the in-app keyboard up and down,
  and with split panes already on screen — the pair should still leave a usable
  terminal half, and exiting split (dragging the divider away / recent-apps close)
  should return to the normal fullscreen launcher with sessions intact.
- [ ] A work-profile app's row: normal open still works; its ⧉ chip currently
  refuses with the unavailable notice (profile launches cannot carry options yet).
