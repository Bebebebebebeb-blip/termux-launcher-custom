# Device checks still owing — tiling pane corners

Context: the rim-geometry fix (`e2c9aa86b`, test fix `d33ac8759`) was
verified on device at `1.3.0+dev.d33ac87` — focused (glass) and unfocused
corners show the rim's inner arc parallel to the fill's clip arc (straight
width vs corner-diagonal radial width within ~0.1px, no black gap band).
The items below were reasoned from code or not exercisable on the day; none
blocked that check.

## Developer (a hand on the phone)

- **Plain (non-glass) focus border on device.** Glass was active at check
  time, so the focused pane wore the glass rim. The plain stroke now shares
  the same concentric math and passed a native-graphics drawing test in CI
  (run 49135478489), but it has not been seen on the phone: turn glass off,
  focus a split pane, and confirm the green stroke hugs its fill around a
  corner, straight and diagonal alike.
- **Attention glow.** `PaneAttentionGlow` offset rings are concentric by
  construction (inset `i` at radius `R-i`), but no pane was asking for
  attention during the check. Trigger one (a bell in another pane) and
  confirm the corner rings stay parallel to the rim.
- **Floating panes.** No float was on screen. Floats clip to the same
  outline radius, so they should inherit the fix, but one corner crop of a
  focused float would close this out.

## Agent (drivable over adb)

- **Unfocused gradient rim at fractional densities.** The unfocused style
  rim (`GradientRimDrawable`, not part of the corner fix) sizes its stroke
  with `round(dpToPx(1))` while the fill clip uses the exact float width,
  so at density 1.5 the two disagree by up to 0.5px — sub-pixel, but the
  same class of mismatch. Fix belongs with whoever owns that drawable and
  its caller; re-check an unfocused corner crop afterwards.

## Notes, not checks

- **Docked divider edges** draw straight half-thickness rectangles along a
  pane's own edges; there is no corner arc to misalign, and `paneDocked()`
  is always false in the live activity, so nothing was owed there.
