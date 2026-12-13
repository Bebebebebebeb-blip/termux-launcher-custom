# Expanded HyprYou bar — device checks

Branch `feat/build-next`. All three items are HyprYou-only and expanded-bar-only; every other
mode and the compact HyprYou bar keep their previous reading.

- [ ] Expanded HyprYou bar: no place marks at the side edges — no terminal/home tile beside
  the clock and no neighbour fragments peeking past either edge — and no dead gap where the
  home tile stood. Places still switch from the extra-keys row's place switches.
- [ ] Expanded HyprYou bar: the clock pill is centred on the bar. With media playing, the
  pill must not overlap the media row; on a run too narrow for both, the pill stands as near
  the centre as the media row's least run allows (noted, not hidden).
- [ ] Expanded HyprYou bar: the circle left of the window pills shows the current session's
  one-based number (create a second session, switch, and watch it change; remove it again).
  Tapping the circle still opens the session switcher.
- [ ] Compact HyprYou bar unchanged: neighbours peek at both edges and are still tappable.
- [ ] Non-HyprYou expanded/compact bars unchanged.
