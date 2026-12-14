# Expanded HyprYou bar — device checks

Branch `feat/build-next`. All three items are HyprYou-only; every other mode keeps its
previous reading.

> **Correction («убери везде»).** The place marks are gone in HyprYou at *every* expansion —
> compact included — not only in the expanded bar. The earlier reading below ("compact
> neighbours peek and stay tappable", and the compact checkbox) is superseded: on device the
> compact peeks showed as half-drawn tiles at the bar's left/right edges, and the developer
> asked for the marks removed everywhere in HyprYou. The gate is
> `StatusBarLensPolicy.expandedMarkScale` (HyprYou → 0), so no mark is drawn and no tap
> target survives; Liquid Glass and the legacy Material You keep the stock marks (pinned by
> `StatusBarLensPolicyTest`). Places still switch via the extra-keys row's place switches
> (`ExtraKeyEligibility.placeSwitchTarget` → `TerminalActionDispatcher` → wall), wall swipe,
> window chips and the sessions indicator.

- [ ] Expanded HyprYou bar: no place marks at the side edges — no terminal/home tile beside
  the clock and no neighbour fragments peeking past either edge — and no dead gap where the
  home tile stood. Places still switch from the extra-keys row's place switches.
- [ ] Expanded HyprYou bar: the clock pill is centred on the bar. With media playing, the
  pill must not overlap the media row; on a run too narrow for both, the pill stands as near
  the centre as the media row's least run allows (noted, not hidden).
- [ ] Expanded HyprYou bar: the circle left of the window pills shows the current session's
  one-based number (create a second session, switch, and watch it change; remove it again).
  Tapping the circle still opens the session switcher.
- [ ] Compact HyprYou bar: no place marks either — no home tile, no neighbour fragments at
  either edge, no dead lens cell; the clock pill stands at its normal gutter-led position.
- [ ] Non-HyprYou expanded/compact bars unchanged.
