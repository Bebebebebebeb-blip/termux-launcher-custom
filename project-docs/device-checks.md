# Device checks owed

Built, merged, not yet seen on a device. The list a drop or a cut is checked against first.

**Agent** items can be driven over adb: the emulator, or pong with the developer's go-ahead.
**Developer** items need a hand on the phone: feel, frame timing, a lock screen, taste.

One line per item: date · commit or PR · what to look at · what passes · how (device, route).
Verified items are **deleted**, never ticked; the PR, the commit or a bug is the record. An item
lands here in the same commit or PR as the change it belongs to, whenever a hand-over still owes
a device check. Before a drop or a cut, work through the Agent list and hand the Developer list
over; an item two releases old is re-judged and dropped if nothing rides on it. The file stays
under twenty items; past that, the oldest are re-judged first.

## Agent
- 2026-12-13 · branch feat/build-next · On the tablet: the Appearance panel's rendering
  toggle shows exactly two segments, **Liquid Glass | HyprYou**; a device whose stored
  rendering mode was Material You lands in HyprYou on its own after the update (no tap
  needed); in HyprYou with the live video wallpaper active, Home stands transparent
  over the moving video; Home tiles and dock icons render monochrome in the palette
  accent in HyprYou · tablet over su `pm install -r`, screenshots.
- 2026-12-13 · branch feat/build-next · On the tablet in HyprYou: execute a bound chord
  (e.g. open a new pane) and open the `?` table under the prefix · passes when the keybind
  hint panel still shows on every executed bind with no edge of its background showing at its
  top corners — both arcs parallel the terminal's own corner at the panel's inset, no square
  leading corner — in the strip and the wide table, HyprYou and Liquid glass, keyboard up
  and down. With media playing and the bar expanded, the clock's pill and the media strip
  keep their gap and the date hairline stops at the pill; with several windows open the
  centred sessions badge leaves the window chips readable in their half of the row, stats
  shown or hidden; a vertical (column) bar keeps the badge at its top with no spacer showing
  · the tablet over su with the developer's go-ahead for screenshots, or pong.
- 2026-12-12 · branch fix/widgets-live-video · On pong: **warn the developer before taking
  any screenshot** (he complained about unannounced screenshots). With the rain-loop video
  set on Home · passes when the moving rain shows on the Widgets screen behind the widgets
  (readable, dimmed by the page's shipped dim), still shows in the gaps when the Widgets
  page stands pinned as the free windows' desktop (no page dim there; the floating panes
  at Pane dim 0 stay clear over the widgets), a foreground/background cycle, a page slide
  to and from Widgets and the keyboard up and down keep it moving, and a still photo
  brings back the frosted widgets screen exactly as it was · pong over adb, with the
  developer's go-ahead and a warning before any screenshot.
- 2026-12-12 · branch fix/live-visible-through-panes · On pong: **warn the developer before
  taking any screenshot** (he complained about unannounced screenshots). With the rain-loop
  video set on Home (Appearance › Wallpaper › Live video, or `launcherctl wallpaper set`) at
  Pane dim 44, Terminal Opacity 57 and wallpaper Dim 87 · passes when the moving rain is
  clearly visible through the tiled panes (not a dark wash), the wallpaper Dim still darkens
  the video around the panes, a foreground/background cycle and a CLI re-set keep it visible,
  Pane dim 0 leaves only the pane tint, free windows still show the Home desktop through the
  windows at Pane dim 0 with frost/grain down, a still photo looks as it did (dim 88 look,
  frosted glass), and the same holds with the keyboard up and down · pong over adb, with the
  developer's go-ahead and a warning before any screenshot.
- 2026-12-12 · branch feat/live-library · On pong: open the theme picker (`theme.pick`, e.g.
  Ctrl+Alt+T) · passes when the newest videos from the media library stand as cards under the
  **Live video** chooser card, each with a still from its first frame and its file name —
  `boykisser-rain.mp4` and the Teto Halloween meme among them — with the one set on Home
  saying so under its name; searching a name (e.g. `teto`) leaves that card standing, and
  `live`/`video` still surface the chooser card; tapping the Teto card sets it on Home at
  once, plays there, and puts the terminal back in front with no Appearance surface reopened;
  removing a video file takes its card away on the next open; the same with the keyboard up
  and down, in Liquid glass and in Material You. The open question this settles: whether the
  media library is readable under this app's storage grant on pong's Android · pong over adb,
  with the developer's go-ahead.
- 2026-12-12 · branch feat/theme-livevideo · On pong (or the emulator): open the theme picker
  (`theme.pick`, e.g. the developer's Ctrl+Alt+T bind) · passes when a **Live video** card
  stands second, after **random**, saying under its name whether a video is set on Home;
  typing `live` (and `video`) leaves it standing; choosing it by tap and by arrow keys +
  Enter dismisses the picker, opens the system video chooser, and a picked short mp4 plays
  on Home at once with the terminal back in front and no Appearance surface reopened;
  cancelling the chooser changes nothing; Esc still closes the picker; the same with the
  keyboard up and down, in Liquid glass and in Material You · pong over adb, with the
  developer's go-ahead.
- 2026-12-12 · branch feat/m3-expressive · On the emulator or pong: Appearance editor, flip
  Surface to **Material You** — the dock repaints flat tonal at once (Docked square,
  Floating a rounded card), the preview follows live, Done keeps it, and Undo/Discard bring
  Liquid glass back exactly; switching while the in-app keyboard is up must not disturb the
  keyboard's reveal, and terminal panes are unchanged either way. With Material You on and
  the themed-icons setting off, dock (and drawer) icons render monochrome-tinted to the
  palette; flip back to Liquid glass and the original icons return (the themed-icons
  preference decides again); change the wallpaper palette with Material You on and the tint
  follows without a restart · emulator or pong over adb, with the developer's go-ahead.
  Phase 1b (`feat/m3-consume`) adds, same route: with Material You on and the dock set to
  **Floating**, the dock and status cards stand noticeably rounder than in Liquid glass and
  a floating (capsule) keyboard rounds with them, keyboard up and down; Docked stays square
  at rest in both modes; opening and closing the Appearance editor feels emphasized —
  quicker off the line, softer landing — and flipping back to Liquid glass restores the
  previous corner roundness and motion exactly. Screenshot checks need the developer
  warned first · emulator or pong over adb, with the developer's go-ahead.
- 2026-12-12 · branch feat/free-move · In free windows on the emulator or pong: drag each free
  window by its top strip (anywhere along it, not only the top-leading corner) and by the
  centred pill, resize by the bottom-trailing corner, tap the pill and press its expanded
  buttons, and tap, scroll and long-press on the terminal text below the strip, with the
  keyboard up and down · passes when strip and pill drags move the window, a pill drag does
  not pop its actions open on the lift, a plain pill tap still opens them, a button press acts
  as before without the window having moved first, the corner still resizes, and nothing below
  the strip is swallowed · emulator or pong over adb, with the developer's go-ahead.
- 2026-12-12 · branch feat/livewall-picker · On pong: Appearance › Wallpaper, Home card,
  **Live video** picks a short H.264 video and it plays on Home at once and shows through the
  pane glass; swiping to the Lock card and back hides and restores the row with nothing clipped
  or jumping; a still photo set afterwards takes the video away (frosted glass back); a pick
  the phone cannot read leaves the wallpaper alone with a "Could not use that video" toast;
  keyboard up and down, Docked and Floating unaffected · pong over adb, with the developer's
  go-ahead.
- 2026-12-12 · branch feat/build-next (feat/build-all + feat/free-windows combined) · On the
  emulator or pong: `Ctrl+Alt+Shift+F` (and the palette's Free windows) switches every pane of
  the window between movable free windows and the tiled layout it had, the mode survives a
  restart, a pane opened while free floats in, and closing panes while free refocuses then
  closes the window cleanly with no shell lost; in free mode `Ctrl+Shift+Arrow`, the two-finger
  flick and the corner tab swap nothing (and a maximised or lone tiled pane still offers no
  swap), with the keyboard up and down · emulator or pong over adb, with the developer's
  go-ahead.
- 2026-12-12 · branch feat/free-desktop · On the emulator or pong: Free windows on, and the
  Home desktop — widgets and app shortcuts — stands behind the floating windows: a widget in
  a gap between windows takes taps and long-presses, a window still drags and resizes from
  its corners, and swiping or a place tile no longer pages away while free; Free windows off
  puts the tiled terminal page back exactly as it was. Keyboard up and down over the free
  windows leaves the desktop readable above the dock, and a live video wallpaper still shows
  behind the desktop where Home shows it (frosted through the desktop's own glass, live
  through a pane's when pane passthrough is on) · emulator or pong over adb, with the
  developer's go-ahead.
- 2026-12-12 · branch feat/free-desktop · On pong: set the Pane dim to its strongest, then
  Free windows on · passes when the desktop behind the windows is no darker than Home itself
  (widgets and wallpaper undimmed — only the little floating panes carry the dim), and a
  single floated pane or the scratchpad in a tiled window pins no desktop (the terminal page
  stays behind them as before) · pong over adb, with the developer's go-ahead.
- 2026-12-12 · branch feat/build-next (feat/pane-dim merged in, then feat/pane-dim-zero) · On
  pong with a short H.264 video set on Home: Appearance › Look › Custom, Terminal tapped,
  **Pane dim** at 0, at the starting level and at the strongest · passes when the panes darken
  at once at each stop (the video undimmed through the pane at 0 — text may be hard to read
  over it, and that is the user's choice — the old floored look back at the start, fully dark
  at the strongest), text stays readable at the start and the strongest, the dim holds one
  pane and split and with the keyboard up and down, and Done then a reopen finds the same stop ·
  pong over adb, with the developer's go-ahead.
- 2026-12-12 · branch feat/pane-dim-each · On pong with a video wallpaper set on Home and two
  panes as **Free windows** over it: raise **Pane dim** to the strongest · passes when only the
  little windows darken and the video between and around them stays at full brightness (the
  Docked frame sheet behind the desktop is separately owed a look here), text stays readable in
  the windows, toggling back to tiled restores the tiled ground, and the keyboard up and down
  changes neither · pong over adb, with the developer's go-ahead.
- 2026-12-12 · branch fix/free-desktop-pin · On pong or the emulator with the Widgets page
  switched off (`app_launcher_widget_pane_enabled=false`): turn **Free windows** on · passes
  when the Home desktop — widgets and app shortcuts — stands behind the floating windows
  anyway (built lazily on first need), swiping or a place tile still cannot page anywhere
  while free and the Widgets page is no place to swipe to with free windows off either, a
  widget in a gap takes taps and long-presses, and Free windows off puts the tiled terminal
  page back exactly as it was; in the terminal-only mode free windows show no desktop
  (wallpaper only) and build no Widgets page · emulator or pong over adb, with the
  developer's go-ahead.
- 2026-12-12 · branch fix/free-desktop-pin · On pong with a video wallpaper set on Home:
  **Pane dim** at 0, at the starting level and at the strongest, in tiled panes and in
  **Free windows**, keyboard up and down · passes when at 0 the video shows undimmed through
  a free window (its own tint aside) while a tiled pane keeps its tint and measured contrast
  over a still picture, any amount above 0 darkens the floating windows live and by the
  setting alone, in free mode neither the desktop nor the wallpaper between the windows
  darkens at any stop — Docked style included, where the joined frame sheet steps aside
  while free windows are on and returns on toggle-off — and the tiled look at the starting
  level is unchanged · pong over adb, with the developer's go-ahead.
- 2026-12-12 · branch fix/dim-widgets-through · On pong (or the emulator): **Free windows** on
  with the Home desktop pinned behind them, **Pane dim** at 0, at the starting level and at
  the strongest, with a transparent-background terminal theme, keyboard up and down · passes
  when at 0 the desktop widgets are visible through the little windows themselves, not only
  in the gaps between them (under the Terminal Opacity tint alone — at the default opacity
  that tint still stands, and at Opacity 0 the view through is fully clear), any dim above 0
  darkens only the windows over the desktop showing through them while the desktop in the
  gaps stays undimmed, and back in tiled panes the starting level looks exactly as before ·
  pong over adb, with the developer's go-ahead.
- 2026-12-12 · branch feat/build-tiles (feat/livewall-icons + feat/pane-swap combined) · On pong
  with a short H.264 video set on Home and Themed icons on: the video shows through the pane
  glass with text readable at the floored veil, one pane and split, keyboard up and down,
  Docked and Floating dock styles, and each style's icons take the current palette while the
  video plays; a split pane's corner-tab swap pad shows only the arrows with a neighbour plus
  Back and `Ctrl+Shift+Arrow` swaps that way (the old `Ctrl+Alt+Space` leader is gone: Android
  eats it for IME/language switching),
  a lone or maximised pane offers no swap and a floating pane swaps nothing, with the keyboard
  up and down · pong over adb, with the developer's go-ahead.
- 2026-12-12 · branch feat/appearance-upgrade (Appearance hub + elements) · On the emulator or
  pong: Appearance › Layout › Elements lists every hideable element for the orientation shown,
  at 360dp wide too, and hiding/showing AZ, Apps, Status and Extra keys lands at once and
  survives Done, Undo and a reopen (and Hidden tiles still agrees); rotating keeps each
  orientation's own states. Appearance › Overview's Look/Layout/Icon pack row shrinks the
  wallpaper cards a little (tightest in landscape) and each button opens its page, keyboard up
  and down. Appearance › Icon pack's Themed icons switch shows the Settings state, flips the
  pref, and the icons retint on closing the editor (Docked and Floating) · emulator or pong over
  adb, with the developer's go-ahead.
- 2026-12-12 · branch feat/livewall-icons (live video wallpaper, pane-glass passthrough, themed
  icons) · On pong with a short H.264 video set on Home: the video plays behind the panes and
  shows through their glass (poster frost and grain skipped) while text stays readable at the
  floored veil, one pane and split, keyboard up and down, Docked and Floating; leaving to
  another app freezes the poster, returning resumes the video; setting a still picture swaps
  the video out and the frosted glass is back; Themed icons on over the playing video retints
  dock and drawer icons in the current palette in both dock styles, off restores the stock
  artwork at once · pong over adb, with the developer's go-ahead.
- 2026-12-12 · commits "feat(icons): tint rendered icons from the theme primary" and "feat(icons):
  themed icons follow the current colours" · On pong (Android 16, so monochrome layers exist):
  Settings › Icon appearance › Themed icons on: dock and drawer icons take the current palette's
  colour, stay recognisable, and keep their shadow, clone/Linux badges and size in both dock
  styles with the keyboard up and down; an app that ships a monochrome layer shows its glyph solid
  in the colour, an app without one shows its artwork tinted; changing the wallpaper (Material
  You), switching wallpaper colours off for a Termux:Styling scheme, and a light/dark flip each
  retint the icons without a restart, and scrolling the drawer retints each row once; Themed icons
  off restores the stock artwork at once; `scripts/perf-baseline.sh memory` before and after the
  toggle shows no budget moved (reasoned from the code: the same rendered bitmaps, the raw store
  untouched) · pong over adb, with the developer's go-ahead.
- 2026-12-12 · feat/pane-swap (ae25b4bb9..61a110986) · the corner-tab swap pad and the
  `Ctrl+Shift+Arrow` bind · passes when a split pane's pad
  shows only the arrows with a neighbour plus Back, an arrow swaps and the tab follows the
  shell, Back swaps nothing, a lone pane's tab has no swap, a maximised pane's tab drops it,
  and `Ctrl+Shift+Arrow` swaps without tripping the IME/language switch the old
  `Ctrl+Alt+Space` leader did · pong over adb
  with the go-ahead, or emulator tl16.
- 2026-11-01 · rel/1.2.2 backport · Seen on emulator tl16 2026-11-01: fresh 1.2.1 to 1.2.2 upgrade,
  Nix fresh bootstrap, segmented pills, dock hold and unpin, drawer folder pull, hardware keys in
  search, punctuation-free selection. Still owed: two extra-key pages turn one page per swipe;
  Chromium opens from the drawer and a missing command toasts (needs a distro); a GPU load the
  #191 guard skips refuses with the skip reason (needs a GPU and a model) · emulator, or pong by hand.
- 2026-10-25 · commit "fix(display): phones whose ABI has no X server never offer or start the display"
  · An armeabi-v7a or x86 emulator image with the universal or split APK: open the launcher and
  Settings; there is no Display entry or Display page, no Linux apps, and no crash (libXlorie.so
  is shipped for arm64-v8a and x86_64 only). On arm64-v8a the Display page still opens.
- 2026-10-25 · commit "fix(x11): bump the installer so the new benchmark script is written" · On a
  pacman Termux, `x11-gpu-setup.sh` runs in pacman mode ("Package manager: pacman"), installs the
  Vulkan wrapper (repacked, `pacman -U` accepts it), and the virgl run reports a virgl renderer,
  not Zink · pong over adb, with the developer's go-ahead.
- 2026-10-12 · PR #65 · The widget picker opens without closing the launcher on Android 10 and 11
  (#62) · an API 29 or 30 emulator, or the reporter on the next drop.
- 2026-10-12 · commit "feat(keyboard): paste a fresh screenshot from the paste key" · **Failed on
  the emulator 2026-10-15:** with a fresh screenshot waiting, paste with a latched or held Ctrl or
  Alt still typed the screenshot's path; plain paste should give the clipboard text while the photo
  keeps showing (`~/reports/devcheck-2026-10-15/k2g_row.png`, `k2h_term.png`). The glyph swap,
  the path paste and the return to the paste glyph passed · emulator.
- 2026-10-13 · commit "fix(launcher): scale an icon pack as one, not icon by icon" · Still owed:
  an app's notification icon with a pack (needs a real app posting one; `cmd notification post`
  shows a system icon); a pack with no margin looks as it always did · emulator, Arcticons from
  `https://mirror.cyberbits.eu/fdroid/repo/com.donnnno.arcticons_1570.apk`.
- 2026-10-13 · commit "feat(tai): plan a load on the typical measured drop, not the largest" · E4B
  GPU cleanup is admitted with about 3.8–4 GB free (`tai logs`: `load_ok … gpu ctx=2048`, no
  `load refused`), and any refusal reads `needs X MB + 768 MB floor = Y MB free, Z MB available`
  with the GPU's figure. Seen loading from 6.4 GB free on 2026-10-15 (`ctx=4096`); the low-memory
  case is still unseen · pong with the go-ahead, a 0.25 s MemAvailable watchdog that unloads
  below 2 GB.
- 2026-10-14 · commit "feat(keyboard): edit, reset and create layouts in Settings › Layouts" ·
  Still owed: TalkBack reads the 48dp icons (force-stop TalkBack's tutorial first, then relaunch
  the app) · emulator.
- 2026-10-14 · commit "fix(keyboard): readable rebuilt layouts, no fallback flash on a first
  swap" · A later swap to a new user layout showed it at once, 2026-10-15; still owed: the very
  first swap right after creating the layout and adding it to the cycle, captured from the tap ·
  emulator.
- 2026-10-15 · PR #75 · Touch light on a sheet card row. The terminal action sheet's Kill process
  row is a flat light list with a grey press highlight, no rim light or glow (2026-10-15,
  `~/reports/devcheck-2026-10-15/a9holdcrop.png`); find a sheet whose rows are centred glass
  cards (the `GlassPress` overload's callers) and hold one: the nearest rim lights, a faint glow
  sits under the finger, both fade within a quarter second. Nothing lights under Reduce motion,
  lazy mode or battery saver · emulator.
- 2026-10-15 · PR #75 · Edge clarity on the Widgets and Display pages under Mist, and with RTL on
  (`debug.force_rtl` did not mirror the app; use the developer option or an RTL locale): the bent
  edge shows a clearer wallpaper, the frost inside is unchanged, corners and hairlines clean. The
  pane slab under Floating at Clear passed, also at font scale 1.3 · emulator.
- 2026-10-15 · commit "feat(glass): draw the rim as a hairline and bend on Haze's edge profile" ·
  Clear, Mist and Tint at their shipped values (an install on the old Looks re-adopts them on
  launch) on the `glass-city` and `glass-flowers` wallpapers: crop a pane corner (one pane and
  split) and the dock's top edge (Docked and Floating, keyboard up and down). Passes when the rim
  is a faint hairline, lit along the top edge and fading round the corners; the picture is
  continuous with the wallpaper outside at the outline; the bend is a narrow ring and the face
  inside it stays flat; no milky band anywhere; Clear shows a faint red/blue glint at the corners
  only; a small pane shows no picture from its opposite edge; no line on a seam (keyboard over
  the strip under the pill, status over the window bar); Solid unchanged · emulator.
- 2026-10-15 · commits "fix(terminal-view): resolve symbol_map and fallback faces inside scaled
  text" and "fix(terminal-view): spread a wide icon across the blanks after it in scaled text" ·
  `/tmp/launcher-scaled-symbols-2026-10-15/scaled-icon-cases.sh` (run with `bash`): no tofu at
  any scale; a default-width (w=0) scaled icon, e.g. `66;s=2;<icon> `, stays one scaled column
  wide and centred in it (each character is its own block, so it does not spread); an explicit
  `66;s=2:w=2;<icon><space>` block, the form dawn's ribbon uses, draws the icon spread over both
  columns, centred, about letter height; plain-size icons and Latin in a scaled block are
  unchanged · emulator.
- 2026-10-15 · commits "feat(appearance-editor): Depth alone in the Glass group, Looks on the
  hairline" and "feat(appearance-editor): Depth as the global set's last slider, no Surface |
  Glass toggle" · Look › Custom with nothing tapped has no toggle in its heading row; Depth is the
  seventh, last slider after Corner radius, its legend whole and every column whole (also at font
  scale 1.3 on a 360dp screen). Depth is absent from every element's set, and absent from All
  surfaces in Lazy mode or with no wallpaper set from the launcher. After a drag the
  readout matches `fancier_glass_bend`/`_edge_width` (`run-as` the prefs) and no other key moves.
  Clear, Mist and Tint picked from the stops read Depth 90/80/70, and a Depth nudge and back lands
  on the Look's stop again. Drag Depth to 92 on Clear, tap an element and back to All surfaces: it
  still reads 92; pick a Look and it reads that Look's position. A Custom saved with the old six values (e.g.
  13/32/60/20/20/90) opens without changing any key until Depth moves · emulator, with a
  wallpaper set from the launcher.
- 2026-10-16 · commit "test(surfaces): pin the first run on Clear, on Depth's curve" (glass plan
  Round 0) · Fresh install (`ad clear`, then a wallpaper set through the picker): the Look page
  shows Clear selected and Depth reads 90, and `run-as` the prefs holds `fancier_glass_bend` 27
  and `fancier_glass_edge_width` 18; one Depth step down writes 26/17 and the dock's bend ring
  narrows by a step, not to a third. Fails if the page says Custom with Depth 34: something wrote
  a preference before the first-run check, and the install was taken for an upgrade · emulator.
- 2026-10-16 · commit "feat(glass): the gathered light is the only glass edge" (glass plan Round
  1, always on) · Android 13+, wallpaper set from the picker, Clear, Mist and Tint: every glass
  surface shows one edge, the wallpaper's colour brightened, brightest top-left and faint all
  round, and no white line or gradient stroke beside it. Crop each: the dock (Docked and capsule,
  where the capsule must still clip to its rounded outline), the under-pill strip, the keyboard,
  the window bar capsule, a Floating pane with the border on (one edge, no rim), a split's focused
  pane (its active colour still shows), a wall page's corner tab (now lit), the frame gutter in a
  joined Docked frame (no glow along the screen's edges). No bright line on a seam (keyboard over
  the strip, status over the window bar). Over a pale sky the edge stays blue, not white or cyan.
  With no Look (Fancier Glass off, a wallpaper not set from the picker) the dock and the strip
  still show the gathered edge and no rim under it, and the other surfaces keep their rims ·
  emulator, `glass-city` and `glass-flowers` and a pale-sky wallpaper, Docked and Floating,
  keyboard up and down.
- 2026-10-16 · commit "feat(glass): the gathered light is the only glass edge" · Android 12 (or a
  forced plain draw) looks exactly as on `pre`: every rim, the dock's rim under its glass, the
  panes' gradient rim · an API 31/32 emulator.
- 2026-10-17 · commit "fix(glass): every edge follows the glass on screen, not the rule" · The
  window bar capsule: one edge on a cold start (no rim beside the gathered light on the first
  frame after the frost lands), and its stroke back the moment the frost goes (Fancier Glass off,
  status blur radius 0, the bar moved onto the dock's plank and back). The dock: its rim under the
  glass shows while a blur is in flight on a fresh wallpaper and goes once the glass is up. A
  Floating pane: its rim shows while its slab is plain (a fresh blur in flight, a corner-masked
  page) and goes when the slab refracts · emulator, logcat clean.
- 2026-10-16 · commit "feat(glass): the gathered light is the only glass edge" · Settings › Theme
  & fonts has no Adaptive glass row and nothing else on the page moved (crop the page before and
  after) · emulator.
- 2026-10-16 · commit "feat(glass): the gathered light is the only glass edge" ·
  `GlassRefractionAgslInstrumentationTest` passes, `aPaleSkysOutlineKeepsItsBlue` and the lit
  top-left corner included (only a device proves the AGSL compiles) · emulator.
- 2026-10-16 · commit "feat(keyboard): a touch engine that learns where your taps land" ·
  A swipe that starts in a moved border strip keeps its own key's swipe legend: with Adaptive
  touch accuracy past its warm-up and a border moved (the low strip of `b` typing a space), swipe
  up from that strip and get `b`'s upward legend, never the space bar's; a plain tap there still
  types a space · emulator, warm-up driven with scripted taps.
- 2026-10-16 · commit "feat(keyboard): a touch engine that learns where your taps land" · A forced drift pause shows in Settings and resume restarts the warm-up: set
  `"state":2` under `"engine"` in `files/keyboard-tap-model.json` (`run-as`, before any
  force-stop), reopen Settings → Keyboard → Typing: the status row reads Paused with the taps
  learned; tap it: Learning, and the file's `"wt"` is 0 · emulator.
- 2026-10-16 · commit "feat(keyboard): a touch engine that learns where your taps land" · The status row reads whole at font scale 1.3 in all three states (Learning, Active,
  Paused), its summary wrapping rather than clipping, and dims with the switch off · emulator,
  `font_scale 1.3`, force-stop after the change.

- 2026-10-17 · branch feat/glass-controls-unify, "feat(glass): one set of glass controls in Look › Custom" · Look ›
  Custom from Clear, then Mist, then Tint: Tint 0→100 adds visible accent each time (Mist light
  theme too); Hue Secondary/Tertiary changes the tint; Glass 0→100 goes clear→frosted with
  no sandy grain; Vibrancy 0.7x/1.5x changes the glass colour but not the bare wallpaper beside
  it; the global heading row shows "All surfaces" with Hue beside it, whole at 360dp and at Large
  text; Contrast moves with wallpaper colours off; Glass released at 5 reads 5 on reopening; no
  Shade column anywhere; Undo puts all of it back · emulator tl16, dark and light theme,
  screenshots before/after per control.
- 2026-10-17 · same branch · Migration: an install on Clear, Mist, Tint and Solid from the pre build
  keeps its stop and its colour after the update (Clear and Tint change blur and grain by design);
  a Custom with Tint 40 on Mist comes up at Tint 0 and the same colour; a saved Custom applies as it
  looked · emulator, a pre-build store per Look.
- 2026-10-17 · same branch · Edge outline: the gathered edge on dark Mist (60%, gain 2.25), light
  Mist (35%), the dock, sheets and Solid reads about as strong as on Clear, never white-clipped,
  on a pale and a dark wallpaper ·
  emulator tl16 (Android 13+), screenshots of each surface.
- 2026-10-17 · same branch, "fix(glass): the terminal's ink follows the face its panes are drawn
  with" · Light theme, wallpaper on, Terminal colours dynamic: Solid shows dark terminal text on its
  near-white panes, after switching to it from Clear and after a fresh start; a Clear-derived Custom
  dragged Opacity 0→100 in the editor flips the text to dark within a moment of release (and back to
  pale at 0), with the keyboard shown and hidden first; dark theme unchanged · emulator tl16,
  screenshots before/after.
- 2026-10-17 · same branch, "feat(glass): Edge is a slider" · Look › Custom, glass edge drawn
  (Android 13+): the global set reads Glass, Opacity, Tint, Edge, Vibrancy, Depth, whole at 360dp
  and Large text; Clear opens at Edge 40 and looks exactly as before (compare a `pre` crop), Mist
  and Tint at 0. Edge 0, 40, 70, 100 on Clear and on Mist, both themes: each step a plainly
  stronger split; seams (keyboard over strip, status over window bar) show no line · emulator
  tl16, top-edge and corner crops per value. On pong the first bold edge read as a red band on a
  dark wallpaper, and its successor as a separate yellow-green border just inside every
  surface under a gold Look; "fix(glass): Edge past 40 splits the rim's light" replaces both.
  Recheck Clear, Mist and a gold-tinted Look at Edge 100 over Celestial Field (dark) and a pale
  wallpaper: every edge of the dock, panes, status band and keyboard wears a cyan-blue px on the
  outline itself and an orange one right against it (about 1.5 dp in all), no gap and no line
  further in, both visible on the dark and the pale wallpaper, the cool side cyan-blue (not
  green) under the gold tint, the edge as a whole not redder or bluer than at 40, nothing
  white-clipped; Edge 40 identical to before (same crop boxes as `codex-emu4/sheets`).
- 2026-10-17 · same branch, "feat(glass): retire Shade" · An install whose store or saved Custom
  had Shade 60 comes up with the face as at Shade 0 and no Shade column; the chrome, terminal, A-Z
  and key legends readable on Clear and Mist over a pale and a dark wallpaper, both themes ·
  emulator tl16, a store with `surface_glass_shade` set (`run-as`, before the force-stop).
- 2026-10-17 · same branch, "feat(keyboard): a Keys slider" · Keyboard selected in Look › Custom:
  Glass, Opacity, Tint, Keys, Radius, Spacing whole at 360dp and Large text; Keys stands at the
  theme's cap opacity on a fresh store; Keys 0, 50, 100 over the dark grass and a pale wallpaper,
  both themes: every legend (letters, Ctrl, Alt, Fn, gear, Shift, Backspace, Enter, arrows)
  legible on its cap, at 0 on the glass itself; a Look stop and Undo put the theme's value back ·
  emulator tl16, keyboard crops per value. **Failed on the emulator 2026-10-17:** light theme,
  keyboard Glass 20, Opacity 35, Keys 0 over the dark grass: dark legends, Ctrl, Alt, 123+, arrows
  and Enter nearly invisible, the number row faint (Glass 75 read). Two causes: the keyboard's rows
  were measured off the dock's frame (its 25 dp blur mixed the lit grass into the bottom rows),
  and the function legends are drawn secondary (toward mid grey, black as #404040) but were judged
  as the full tone. "fix(keyboard): legends at Keys 0 judged on the keyboard's own frame, as drawn"
  reads the rows at the keyboard's radius and chooses (and veils for) the secondary rendition.
  Recheck that route at Glass 20 and 75, Keys 0, then Keys 50: every legend legible on every row
  (a light veil rising where needed, not milky past that); dark theme the same route; the theme's
  own key opacity over dark grass and a pale wallpaper unchanged in look.
- 2026-10-17 · same branch, "fix(keyboard): legends re-judged when the keyboard's own frame
  lands" · Light theme, keyboard card, Keys 0, Opacity 10, Tint 0 over the dark grass: tap and
  drag Glass 20→0, release, capture at once and again 1 s later: the second capture shows every
  legend (letters, Ctrl, Alt, Fn, 123+, Shift, arrows, Backspace, Enter, the number row) legible,
  with no further edit: pale legends with no milky veil ("fix(keyboard): legend tone chosen on the
  bare face"), the same tone a fresh start on those settings shows; Ctrl, Alt and the arrows are
  #BFBFBF at best and may read a little under 4.5:1 there (unit model 3.96). A pale wallpaper
  takes dark legends, no veil; a mid grey takes the better tone with the least veil; a face near
  the line does not flicker between tones while Glass or Opacity is dragged.
  The same in the editor's live preview; no flicker or repeated repaint after the release
  (gfxinfo flat once settled) · emulator tl16, two crops per step.
- 2026-10-17 · same branch, "feat(looks): Mist is 35% on light glass" · Light theme: picking Mist
  shows Opacity 35 and the stop reads Mist; switching the theme dark→light→dark with Mist on moves
  it 60→35→60 and the stop stays Mist; a Custom at 50 keeps 50 across the switch · emulator tl16,
  editor screenshots per theme.
- 2026-10-17 · same branch, "feat(editor): a Hue picked at Tint 0" · From Clear, Custom: pick
  Secondary in the Hue pill and the Tint column jumps to 40 with the colour showing; at Tint 15 a
  Hue pick leaves 15; Undo returns to the open state · emulator tl16, editor screenshots.
- 2026-10-17 · same branch, "fix(glass): keyboard-area labels" and "fix(glass): keyboard legends
  are chosen on every row's face" · **Failed on the emulator 2026-10-17 before the row fix:** light
  theme, Celestial Field, Custom from Solid at Opacity 10 and 0: the keyboard's Ctrl, Alt, Fn, gear
  and right-hand cluster stayed dark on their see-through chips over the near-black grass under the
  bottom row (Mist light about 2.5:1); Opacity 100 light and Opacity 10 dark passed. Recheck that
  route at Opacity 0, 10, Mist and 100: every keyboard legend legible on every row, a light veil on
  the keyboard where no legend tone reads otherwise. The A-Z letters stay pale there: the row under
  them averages 0.01-0.03 luminance on that screenshot, so pale is the measured answer; judge by
  eye. Then the first round: dark wallpaper, Opacity 100 dark labels, 10 pale; dark theme on a pale
  wallpaper the mirror; the A-Z bar on the plank and its own capsule · emulator tl16, row crops.
  **After the row fix, 2026-10-17:** Opacity 36 and dark theme passed, no veil loop; Opacity 0 and
  9 light still failed (Ctrl, Alt, Fn, gear, Shift, Backspace, right cluster dark grey on dark
  grass; 16 readable). Cause: the keyboard draws a cap's gradient with the fill's alpha on the
  paint too, so a 124/255 function chip shows about 0.23 of its colour (measured off those
  screenshots), not the 0.49 the legend was chosen on. "fix(glass): function legends on the chip
  as drawn" chooses them on the drawn chip and raises the function fill where no tone reads.
  Recheck light theme over the dark grass at Opacity 0, 9, 16 and 36: function legends legible
  (pale at 0, or on a fuller chip), letter keys as before, no milky keyboard; dark theme at 0 and 9.
- 2026-10-17 · same branch, "feat(glass): Tint colours the glass across its range, Clear
  included" · Clear, Custom: Tint 0, 40, 100, dark and light theme, a grey-ish and a colourful
  wallpaper: each step is plainly more accent-coloured behind every glass surface (dock, status,
  keyboard, panes with blur), the bare wallpaper beside the panes unchanged, no white lift; Mist and
  Solid at Tint 100 a strong accent face, readable text; the Tint Look stop renders as before
  (compare against a `pre` screenshot) and still reads Tint; terminal, A–Z, extra keys and key
  legends readable at Tint 100 on Clear, Mist, Tint and Solid, both themes; Hue pick at Tint 0
  shows 40 with visible colour on Clear. Migration: a format-1 store on the Tint Look comes up on
  the Tint stop at 35, same colour; a Custom with Tint 100 comes up at 35 · emulator tl16
  (Android 13+), screenshots per value.
- 2026-10-17 · same branch, "fix(editor): choosing a Look resets every surface to it" · Look ›
  Custom, keyboard tapped: move Glass, Opacity, Tint and Keys well off; tap Clear: the keyboard's
  glass and caps are Clear's at once (compare a fresh Clear crop); back at Custom the keyboard
  card shows the moved values again (this visit's Custom comes back); Undo puts back the look the
  editor opened on. Same with the dock's Glass · emulator tl16, keyboard crops before/after.
- 2026-10-17 · same branch, "fix(editor): Custom comes back whole after a Look is saved" · Look ›
  Custom: keyboard Glass 0, Opacity 90, Tint 100, Keys 0, terminal Glass 0, Opacity 90, Tint 100;
  Done. Reopen, tap Clear, Done; force-stop the app, reopen the editor: it opens on Clear; tap
  Custom: every card shows those values again and the keyboard and terminal look as they did
  (compare crops); tap Clear: all of Clear at once. Undo after a Custom edit puts back the look
  and the Custom the editor opened with · emulator tl16, crops before/after.
- 2026-10-17 · same branch, "fix(glass): never recycle a wallpaper frame a surface was handed" ·
  With an X11 pane showing on the wall, set a wallpaper from the in-app picker, then another with
  `launcherctl wallpaper set <file>`; repeat both with the Look editor open, and once with a
  widget pane showing: no crash (`adb logcat -b crash` empty, no `Cannot create BitmapShader for
  recycled bitmap`), and the panes' glass shows the new picture after it lands · emulator tl16,
  release build, screenshots before/after each set.
- 2026-10-17 · same branch, "fix(wallpaper): a new wallpaper re-styles in place, no recreate" ·
  With wallpaper mode on and the Look editor open, `launcherctl wallpaper set <file>`: the editor
  stays open on the same page with its state, its preview shows the new picture, and logcat has no
  `Recreating activity`; turning wallpaper mode off and on (Settings) still restyles the theme ·
  emulator tl16. Then on pong: Firefox running in an X11 display pane, set a wallpaper from the
  in-app picker, then with `launcherctl wallpaper set`: the display keeps running, Firefox still
  drawn and answering touch, no `Recreating activity` · pong with the go-ahead.
- 2026-10-17 · same branch, "fix(wallpaper): launcherctl wallpaper set runs the picker's in-place
  apply" · **Failed before it on the emulator:** with the mode on and the Look editor open,
  `launcherctl wallpaper set` left the pid but changed the window (4→5→6) and closed the editor.
  Now: run `adb logcat -b events -c`, then the same set twice with two pictures of different
  colours: the editor stays open, the window id holds, and `adb logcat -b events | grep -E
  'am_relaunch|wm_relaunch|am_destroy'` shows nothing for TermuxActivity. If a relaunch still
  shows there, repeat it with the in-app picker from the Overview: a relaunch on both is Android
  restyling for the new wallpaper colours, not our code · emulator tl16.
- 2026-10-17 · same branch, "fix(appearance): the surface and its editor session survive a
  configuration relaunch" · Open Look through the Overview, tap the keyboard in the frame, move a
  slider (Undo shows), then `launcherctl wallpaper set` with a picture of different colours. When
  `am_relaunch`/`wm_relaunch` shows for TermuxActivity, the editor comes back on Look under a
  short colorSurface cover (no hop from the Overview), keyboard still selected, Undo still shown;
  Undo puts back the look at the first open; Back goes to the Overview. Repeat from a corner
  tab's Layout door (Back then closes) and once with dark mode toggled (`cmd uimode night yes`)
  · emulator tl16.
- 2026-10-17 · same branch, "fix(x11): a relaunch's destroy never reads as the display stopping"
  · Firefox in the Display place: `launcherctl wallpaper set` (and dark mode toggled) relaunches
  the activity; the Display place comes back drawing Firefox and answering touch, the place bar's
  display dot stays on, a new terminal session still has `DISPLAY` set. If the display still
  stops, note whether `pgrep -f termux-x11` still lists the server and whether Firefox's process
  is alive: the launcher side lets go of nothing but its own view · pong with the go-ahead.
  Seen on pong (release 2f5596e2b): Firefox survived, but `printenv DISPLAY` in a pane opened with
  `launcherctl pane open` after the relaunch was empty. Re-check on the build with "fix(x11): new
  sessions' DISPLAY follows the server, not the activity": after the wallpaper change and after the
  dark-mode toggle, a new pane prints `:0` (the opt-in on); then Stop the display and a new pane
  prints nothing; and with the display stopped first, a relaunch neither starts it nor gives a new
  pane `DISPLAY` · pong with the go-ahead, emulator first.
- 2026-10-18 · same branch, "fix(x11): the Linux app runner outlives a configuration relaunch"
  · Firefox on the X11 display (from the drawer), then set a wallpaper of different colours from
  the in-app picker, again with `launcherctl wallpaper set <file>`, and once with a theme switch
  (dark mode toggled): after each, Firefox's pid is the same (`pgrep -f firefox` before/after),
  its window is drawn and answers touch on the Display place, and logcat has no
  `X11LinuxAppRunner: firefox exited with`. If it still dies, that line's code is the lead: 143
  or 137 is a signal (look for a sender), 0 is Firefox closing itself (look for a close or quit
  reaching it). Also: an Xfce desktop running, relaunch, tap Xfce again (only shows it), tap
  another desktop (asks first) · pong with the go-ahead, release build.
- 2026-10-18 · same branch, "fix(x11): a relaunched activity's Display page hears its display
  runs" · (The in-app picker case passed on pong 2026-10-18 at 2f5596e2b.) Firefox on the X11
  display, resting on the Display place: `launcherctl wallpaper set <file>` with a picture of
  different colours, then once with dark mode toggled. After each the Display place
  is still on the wall and draws Firefox (no "Start display" empty state), answers touch, the
  place bar's display dot is on, and the window chips list Firefox. Also once relaunched from the
  terminal place, then swipe to Display: same. Then stop the display, relaunch: the page shows
  its empty state, nothing restarts · pong with the go-ahead, release build.
- 2026-10-18 · commit "fix(widgets): a relaunch no longer hands a widget's saved Bundle to
  another view (#83)" · With two or more app widgets on Home (widget ids that are small numbers,
  as on a fresh install), several panes open, the Appearance editor open and the Display page
  showing, relaunch the activity with `adb shell cmd uimode night yes` then `no`, and with
  `launcherctl wallpaper set <file>` twice: no crash and no "Wrong state class" in logcat; the
  editor reopens where it was and the widgets come back. Repeat on Android 12 (API 31) if an image
  is at hand · emulator.

### Living glass (10-19)
- 2026-10-19 · feat(glass) living glass · Fancier Glass on, pane glass, Living glass on: a chip-tap
  window switch, a seam fling, a pane swap (FLIP move) and a float drag released quickly each show
  the slab's rim bending more on the edge that leads and less on the one behind while it moves,
  then rocking back once (perhaps a faint second time) as it lands, flat again within about 400 ms;
  a slow divider or float drag barely changes the rim. No band of light runs anywhere.
  Screenrecord, frames at the quarters and 400 ms after landing · emulator (AGSL needs API 33+).
- 2026-10-20 · feat(glass) no dent under a press · Holding a finger on a terminal pane no longer
  dents the glass: no dip or spread under the finger while held and no bump on release (the
  "ripple" the user disliked). The pane still tips on its press rig and the slab follows it (the
  rim away from the finger thickens a little, the face swims about 1.5 dp) and lies flat again
  after the lift; starting a scroll, a body swipe or a border drag still works · emulator.
- 2026-10-19 · feat(glass) living glass · The shader compiles on the device: the glass still
  refracts after the update (no fall back to the plain frost, no "Glass refraction shader failed"
  in logcat) · emulator, then pong.
- 2026-10-19 · feat(glass) living glass · Each of these keeps every case above at the resting look:
  Look › Fancier Glass › Living glass off; Developer options' animator scale off (animations
  removed); General › Motion › Animation speed Off; lazy mode; battery saver. Slower and Faster
  stretch and shorten the settle · emulator.
- 2026-10-19 · feat(glass) living glass · At rest nothing draws: `dumpsys gfxinfo` over 30 s
  untouched after a window switch matches the build before (5 frames in 30 s on pong's baseline),
  i.e. the springs stop asking for frames once settled (about half a second after landing) ·
  emulator for the count's shape.
- 2026-10-19 · feat(glass) living glass · Settings › Look shows Fancier Glass › Living glass (on by
  default; an install that had Motion light off keeps it off), a search for "living glass" lands
  on it; below Android 13 the category is hidden · emulator, API 33+ and an API 31 or 32 image.

### Tilted glass (10-20)
- 2026-10-20 · feat(glass) tilted glass · Fancier Glass on, Living glass on, two wall pages with
  glass: drag slowly between pages and hold mid-way (planks tipped, up to 18°): the picture inside
  each slab sits a few dp off the wallpaper in the gap beside it, carried toward the edge going
  away, a little larger on the near half; the near edge's rim bends more and is brighter, the far
  edge's thins and dims. Released, it slides back as the pages lie flat, and the settled glass
  matches a screenshot taken before the drag pixel for pixel. No fold, mirror strip or tear at
  any slab edge, corners included. Screenrecord, frames at a quarter, half and landing ·
  emulator (AGSL needs API 33+).
- 2026-10-20 · feat(glass) tilted glass · Hold a wall page's left or right border until it sinks
  (6° press tip): the same displacement and rim lean, toward the held side, while held; lifting
  brings it back to flat. A finger on a terminal pane (the 1.1° press rig): the rim on the edge
  away from the finger thickens a little and the face swims about 2 dp as the pane tips and
  untips · emulator.
- 2026-10-20 · feat(glass) tilted glass · Living glass off, animator scale off, reduced motion,
  lazy mode and battery saver each keep tipped slabs drawing exactly as flat ones (the plank
  still tips; the glass in it does not swim). After a held press on a tipped pane is let go and
  everything settles, `dumpsys gfxinfo` over 30 s shows no extra frames against the build before
  (the slab stops asking for frames once its tilt is flat or has held still six draws) · emulator.

### Glass perception (10-20)
- 2026-10-20 · feat(glass) glass perception · The shader still compiles on the device (no
  "Glass refraction shader failed" in logcat; panes, dock, bars and the keyboard host still
  refract) · emulator, then pong.
- 2026-10-20 · fix(glass) the glint is motion only · Rest look, Fancier Glass on, Clear and Mist,
  the same wallpaper: a still pane's top-left corner and the dock's top-left corner pixel-match
  the build before 894dd56c1 (the travelling glint), crop both at 48 dp round the corner and
  diff; the bars and the keyboard host likewise. No bright wallpaper-coloured spot at any
  top-left corner at rest · emulator.
- 2026-10-20 · fix(glass) the glint is motion only · Living glass on, a wall page dragged and held
  at the planks' 18°: the top-left light narrows into a brighter glint as the page tips, slides
  round its corner toward the edge rising toward you, with a faint one bottom-right; released, it
  fades back to the wide rest light as the page lies flat, with no snap at the end, and the
  settled glass matches the pre-drag screenshot pixel for pixel. A finger held on a terminal pane
  (1.1°) shows only a faint hint of it. Screenrecord, frames at a quarter, half, landing and
  500 ms after · emulator (AGSL needs API 33+).
- 2026-10-20 · feat(glass) glass perception · A chip-tap window switch and a seam fling: the glint
  appears while the pane moves, leans a little toward the edge that leads and fades out as it
  lands; it never moves or shows while the pane is still · emulator (AGSL needs API 33+).
- 2026-10-20 · feat(glass) glass perception · The same 18° hold: the face's picture now swims
  less as a whole (about 7 dp, was 10) and is visibly larger toward the near edge and smaller
  toward the far one; no fold, mirror strip or tear anywhere, small panes and corners included.
  On Clear, while a pane moves, its rim's picture is sharper than at rest and settles back to the
  rest look; the text area of the pane never sharpens · emulator.


### Living glass (10-19)
- 2026-10-19 · feat(glass) living glass · Taste on pong, on a dark and on a pale wallpaper, under
  Clear and Mist: does a moving pane read as glass with weight (the rim thickening ahead, thinning
  behind, rocking back once on landing) and a press as a rigid pane tipping, with nothing rippling
  under the finger, rather than as an effect laid on top; and is the glass at rest exactly as
  before (screenshot before and after a slide, pixel-compare the rim) · pong, by hand (ask first).
- 2026-10-19 · feat(glass) living glass · Frame time of a seam fling and a chip-tap window switch,
  glass on, two panes, Living glass on against off (`scripts/perf-frametime.sh`): it adds two
  uniform writes per moved frame, three samples instead of one on a pixel whose bend changed, and
  up to about half a second of slab redraws after landing; report any p90 worse than off by more
  than the noise, per docs/agents/performance.md · pong, by hand (ask first).

### Tilted glass (10-20)
- 2026-10-20 · feat(glass) tilted glass · Taste on pong, dark and pale wallpaper, Clear and Mist:
  does a page drag (18°), a held border (6°) and a press on a terminal pane (about 1°) each read
  as the wallpaper refracting through a tipped plate of glass — clearly at the press, strong but
  not torn at the plank's full tip — rather than as a shimmer or a picture sliding about? If the
  press reads too faint or the plank too strong, the knobs are `TILT_SHIFT_DP`/`TILT_SOFT` (face)
  and `TILT_LEAN_GAIN`/`TILT_LIGHT` (rim) in GlassRefraction · pong, by hand (ask first).
- 2026-10-20 · feat(glass) tilted glass · Frame time of a page drag held and released, two
  panes, Living glass on against off (`scripts/perf-frametime.sh`): it adds one uniform write per
  tipped frame and the rim's live path on tipped slabs, one face sample as before; report any p90
  worse than off by more than the noise · pong, by hand (ask first).
### Flick on a mouse-tracking TUI (10-20)
- 2026-10-20 · fix(terminal) a flick is a scroll, not also a tap · Emulator, landscape, a
  mouse-tracking program (`printf '\033[?1049h\033[?1000h\033[?1006h'; cat`): a flick of under a
  row (29 px drag, then a fling) logged onScroll, onFling, onUp with the scroll delivered, sent
  only wheel reports (`^[[<65;61;9M` x7), no click, and the keyboard stayed down · emulator.
  (`adb shell input swipe` under ~60 ms can arrive with no move at all, which is a tap: don't
  read that as the bug.)

## Developer
### Theme packs and configs (12-13)
- 2026-12-13 · branch feat/theme-packs-configs · On pong, by hand: in `~/.termux/themes/NAME/`
  put an `icon-pack.txt` naming an installed pack (the theme picker's held-card choice writes
  it too) and `configs/fastfetch/config.jsonc`, apply that theme from the picker, then a bare
  theme, then the first again · passes when the theme's pack stands on the drawer, dock,
  Widgets grid and suggestions with it applied and the settings' own resolution is back with
  the bare theme (and restored on switching back); running `fastfetch` shows this theme's
  config after applying it, the bare theme leaves that file in place as documented, and
  switching back restores this theme's bytes exactly; the theme card says what it carries
  under its name, keyboard up and down · pong, by hand.
- 2026-12-13 · branch feat/theme-packs-configs · On pong, by hand: hold a folder theme's card
  in the picker and choose each icon option in turn (Use my current icon pack, Original
  icons, System icons, Glass icons, an installed pack), then apply the theme · passes when
  each choice lands at once in the picker's list and only takes over the home screen's icons
  with the theme applied (editing the choice of the already-active theme moves them at once),
  a loose picture's card offers no choice and applies as a bare picture exactly as before ·
  pong, by hand.
### App-icon tiles on the Widgets page (12-13)
- 2026-12-13 · feat/home-grid-icons · Add a tile: long-press an empty part of the Widgets page,
  "Add app icon", pick an app — does it land in the first free cell of the page on screen, does
  a full page answer "No room on this page." without placing anything, and does the tile's icon
  arrive (quiet tile fading in) rather than popping or staying blank · pong, by hand.
- 2026-12-13 · feat/home-grid-icons · Tap a tile: does it launch its app through the usual path
  (work-profile and cloned-profile apps included), long-press it: does edit mode open with a
  move drag and a remove chip but no resize handles and no settings cog, and does removing it
  take it off the page for good · pong, by hand.
- 2026-12-13 · feat/home-grid-icons · Restart the launcher, switch glass/plain/Material You and
  the Look, and turn the phone: tiles stay put, keep their page and cell, and redress with the
  page (label colour/type following the built-in widgets) · pong, by hand.
- 2026-12-13 · feat/home-grid-icons · Uninstall a tiled app: the tile stays as a dimmed
  placeholder under its old name, tapping it says the app isn't installed any more, and
  reinstalling the app brings the tile back without re-adding · pong, by hand.
- 2026-12-13 · feat/home-grid-icons · Font scale 1.3×: tile labels ellipsize to one line, no
  clipping or overlap with the icon, and the "Add app icon" list stays readable · pong, by hand
  (`wm font_scale 1.3`, force-stop after changing it).
### Material You chrome and keybind pills (12-13)
- 2026-12-13 · branch feat/m3-chrome-binds · With Material You rendering on: run a few bound
  chords (a pane split, a `--label` bind if you have one, a multi-action bind of two map lines,
  a send-text/send-key bind) and confirm each raises the short pill naming what ran, rapid
  repeats coalesce into one pill instead of stacking, and plain typing never raises it ·
  pong, by hand.
- 2026-12-13 · branch feat/m3-chrome-binds · Material You restyle at a glance: the dock (apps
  row included), the status strip, the Widgets page frame and its tab, the `?` hint panel, and
  a notice pill read as flat tonal surfaces from the palette — the notice pill a capsule — while
  Docked still rests square at the screen edges and Floating keeps its card corners ·
  pong, by hand.
- 2026-12-13 · branch feat/m3-chrome-binds · Toggle Material You off again (back to Liquid
  glass) and confirm dock, status, Widgets, hint panel and pill return to the glass look
  exactly, with no leftover flat fill or square pill · pong, by hand.
- 2026-12-13 · branch feat/m3-chrome-binds · Material You with the in-app keyboard up and
  down: the dock lift, the flush-dock absorption and the status strip's edge all behave as in
  glass, and the held-prefix hint strip and `?` table still list every configured bind ·
  pong, by hand.
### Liquid everywhere (12-13)
- 2026-12-13 · branch feat/liquid-everywhere · On pong with a live video wallpaper set on
  Home: Appearance › Surface, Material You → Liquid Glass · passes when the playing video
  shows through the terminal panes and the Widgets page at once (no blurred first frame, no
  double dim), with a still photo and in Material You exactly as before, keyboard up and
  down · pong, by hand.
- 2026-12-13 · branch feat/liquid-everywhere · On pong in Liquid Glass (Docked and Floating,
  keyboard up and down): open the theme picker (`theme.pick`) and raise a notice · passes
  when both stand transparent with the wallpaper blurred behind them, text still legible,
  the picker's corners rounded with nothing square poking out, and the pill's radius follows
  a two-line notice; in Material You both keep their old opaque dress exactly · pong, by hand.

### Free windows feel (12-12)
- 2026-12-12 · feat/free-windows on feat/build-next · On pong with two and three panes: do
  freshly freed panes cascade somewhere readable, are the move handle and resize corner easy
  thumb targets with the keyboard up and down, and does the corner tab behave sensibly on a
  free pane · pong, by hand.
- 2026-12-12 · branch feat/free-desktop · On pong with the desktop behind free windows:
  does the Home page showing through the gaps feel like the same Home (widgets at their
  usual brightness, nothing dimmed over the desktop), are the windows easy to pick up and
  put down over the widgets without the desktop's long-press menus firing, and does turning
  Free windows off land back on the terminal page exactly where the thumb expects it ·
  pong, by hand.

### Themed icons taste (12-12)
- 2026-12-12 · commit "feat(icons): themed icons follow the current colours" · Taste on pong with
  Themed icons on: apps without a monochrome layer are their screened artwork mapped into the
  palette, which can turn a white-plated icon into a pale tinted plate — judge at arm's length
  whether the drawer still reads app by app, and whether the solid monochrome glyphs sit well
  beside them · pong, by hand.

### Material You system themed icons (12-13)
- 2026-12-13 · branch feat/m3-system-icons · Taste on pong (Android 16) with Surface set to
  Material You and Themed icons off: apps that ship a monochrome layer (Google/system apps,
  mostly) show that glyph solid in the wallpaper accent on the dock, in the drawer grid, in
  drawer search results and in folder minis — at the same size and shadow as before — while
  apps without one keep their original colours untouched next to them; change the wallpaper
  colour and flip light/dark at arm's length: the glyphs follow the new accent without a
  restart, icons keeping originals do not move, and the mixed dock (glyphs + originals +
  an icon-pack app) still reads app by app in Docked and Floating with the keyboard up and
  down; back in Liquid glass the themed-icons preference decides again exactly as shipped
  (off: originals; on: tinted composites and solid glyphs) · pong, by hand.
- 2026-12-13 · branch feat/m3-system-icons · On pong with Material You on: apply a
  Termux:Styling scheme so the scheme drives chrome (wallpaper colours off) · passes when the
  monochrome glyphs follow the scheme's tint like the dock fill does — never the wallpaper
  accent showing through over a scheme dock — and removing the scheme (wallpaper colours back
  on) returns them to the wallpaper accent at once; also with wallpaper colours off and no
  scheme: note which colour the glyphs take (the static baseline today) and whether it sits
  well on the dock · pong, by hand.
- 2026-12-13 · branch feat/m3-system-icons · On pong with Material You on, pick a few
  PNG-based adaptive apps (bitmap foregrounds): note whether their monochrome glyph appears
  or the original icon shows — the retained-artwork shrink currently flattens oversized
  bitmap layers, which can lose the monochrome layer, so this settles how much of the
  catalogue the feature actually reaches; and with an icon pack selected, pack artwork keeps
  its own colours in Material You (only system glyphs recolour) · pong, by hand.
- 2026-12-13 · branch feat/m3-system-icons · On pong: `scripts/perf-baseline.sh memory`
  before and after switching to Material You and scrolling the drawer through a full
  catalogue cycle · passes when no budget moved (reasoned from the code: same bounded
  rendered store, same retained artwork, only the treatment folded into the existing render
  changed) and a fling down and back up does not re-render continuously · pong over adb,
  with the developer's go-ahead.

### Pane swap pad feel (12-12)
- 2026-12-12 · feat/pane-swap · On pong with two and three panes: is the swap button's
  two-arrow mark obvious next to Move, are the pad's arrows easy thumb targets in every
  corner, and does swap sit where you expect between Move and Maximise · pong, by hand.

### Hardware keyboard shortcuts (10-25)
- 2026-10-23 · #148 (commit "fix(keys): Ctrl+Shift+V pastes…") · a Bluetooth keyboard on the
  Surface: copy text in another app, Ctrl+Shift+V in a terminal window pastes it (confirmation
  notice if the tool asks for one, then the text in the shell); Ctrl+Alt+V still pastes with
  splits off and splits with them on · Surface, hand on the keyboard.

### Graphics setup leaves your display alone (10-24)
- 2026-10-24 · fix(display) graphics setup uses a private headless display · On pong, run
  `termux-x11-gpu-setup --yes`: (1) with the Linux display on and an app open, it stays connected
  with no reset and the glass is kept; (2) with the display off, `pgrep -af termux-x11` and
  `ls $PREFIX/tmp/.X11-unix` show nothing left afterwards; (3) the Vulkan wrapper is downloaded,
  tested and removed again if it lost (kept if it won), and a wrong checksum is refused · pong,
  by hand.

### Flick on a mouse-tracking TUI (10-20)
- 2026-10-20 · fix(terminal) a flick is a scroll, not also a tap · On pong with opencode running,
  in landscape and portrait: repeated short and long flicks scroll it and never raise the
  keyboard; a still tap still raises it; a slow drag under a row still clicks · pong, by hand.

### Glass perception (10-20)
- 2026-10-20 · feat(glass) glass perception · Taste on pong, dark and pale wallpaper, Clear and
  Mist: does a page drag (18°), a held border (6°), a press on a terminal pane (about 1°) and a
  window switch now read as glass without looking for it: the glint travelling round the corner
  with the tip and fading as it settles, the picture bending rather than sliding? And at rest: is
  every surface back to the old light, with no bright smear in the top-left corner (dock and bars
  included)? Is the glint at a press on a pane (about 1°, an eighth of it) enough, or too little?
  Knobs in GlassRefraction: `glintWeight` (how much glint a pose gives), `Look.LIVE_KEY_EXPONENT`/
  `KEY_PEAK` (glint), `Look.COUNTER`, `Look.LIVE_EDGE_SHADE`, `KEY_LIGHT_RISE` (how far the glint
  travels), `TILT_MAG`/`TILT_MAG_MAX_DP` (gradient), `TILT_SHIFT_DP`/`TILT_SOFT` (shift),
  `LIVE_CLARITY`/`LIVE_CLARITY_REACH` (live rim) · pong, by hand (ask first).
- 2026-10-20 · feat(glass) glass perception · Frame time of a page drag held and released and of
  a seam fling, Living glass on against off (`scripts/perf-frametime.sh`): at rest the program
  runs the old light, nothing more; while live, four more `pow` per pixel within 10 dp of an
  outline, no new samples anywhere; report any p90 worse than the build before by more than the
  noise · pong, by hand (ask first).

- 2026-10-17 · commit "feat(motd): a rounded welcome card in the wallpaper's colours" · On a fresh
  session the card reads well over a light wallpaper as well as a dark one, and tapping "Tap to
  read the docs" opens the guide · pong, release build.
- 2026-10-17 · same branch · Taste: light-theme Mist at 35% no longer milky; the edge gain cap at
  2.25 (dark Mist now gets its full ratio) · pong.
- 2026-10-17 · same branch, "feat(glass): Tint colours the glass across its range" · Taste on
  pong: Clear at Tint 100 reads as tinted glass, not neon and not milky; the frame-tint caps
  (`GlassFrameTint.MAX_STRENGTH` 0.42, `MAX_CHROMA` 0.6, fade-out at Opacity 45) are the knobs. A
  Tint or Opacity drag stays smooth, the glass behind catches up once after release (one re-blur) ·
  pong.
- 2026-10-17 · same branch, "feat(glass): Edge is a slider" (replaces the Prism rows: on pong
  Glint and Prism looked alike) · Taste at arm's length, dark and light, Celestial Field: Edge 100
  on Clear, on Mist and on a warm/gold Look reads as light splitting at the glass rim, a crisp
  spectral edge on the outline itself (cyan-blue on the outer px, orange right inside), never a
  separate coloured border, on a dark and a pale wallpaper, and the edge does not read red
  overall; compare against the 10-17 shot of the old one, Edge 100 on a gold Look over the cat
  wallpaper, where a yellow-green line ran inside every edge:
  `/tmp/claude-1000/-home-amalvajdan-Projects-termux-launcher-app-termux-launcher/ff00a939-66f3-41a9-acb3-82df73313d71/scratchpad/pong-edge100.png`
  (dock crop `pong-edge100-dock.png` beside it; /tmp, so copy it out before a reboot). 40 is
  Clear's glint as before; the slider feels even from 40 to 100; Edge drags stay smooth. Knobs:
  `Look.BOLD_MIX` 0.4 (how far a fringe's peak mixes toward its colour per unit of the cover
  gain, the strength), `BOLD_LOBE_DP` 0.3 and `BOLD_CENTRE` 2 (width and where the two meet),
  `BOLD_WARM`/`BOLD_COOL` (the two colours) · pong.

- 2026-10-16 · commit "feat(glass): the gathered light is the only glass edge" · The edge reads
  as light, not an outline, on every surface; on Mist and Solid (and the sheet and chip, floored
  near opaque) note how faint the outline gets under their tint, for phase B's opacity scaling.
  Also record whether floating panels still stand apart from a white wallpaper: that is Round 5's
  gate · pong, release build.
- 2026-10-16 · commit "feat(keyboard): a touch engine that learns where your taps land" ·
  The touch engine's pass bar, under the round 2 take-back rule: take-backs into space drop by
  30% or more from the warm-up's rate to the corrected rate, no other key's rate rises, and aiming
  at the space bar and landing on `b` or `v` types a space · pong, a few days of normal typing
  from the 2026-10-16 install of 1dbeda5b1 (learning restarted from zero there). Read it with
  `project-docs/verification/touch-engine-passbar.py --pong`, which prints a verdict per layout
  grid; until it says PASS or FAIL it reports how much data is still missing. A FAIL, a paused
  engine, or the developer reporting misses that still go to `b` or `v` sends the next session to
  the spec's Round 2 section before any change.
- 2026-10-15 · commit "feat(settings): make the Low-memory preset a switch" · Turning it on and off
  returns the look you had (material, opacity, effects, parallax), and Reduce idle activity follows
  the switch both ways without leaving the page · pong, Settings → App behavior.

- 2026-10-15 · stronger glass edges · The same three Looks on pong with a photo wallpaper: the
  edge reads at a glance on the dock, the keyboard and the panes, and is not too strong (no
  smeared or mirrored band that distracts, no glare on a pressed key or under a finger) · pong, by
  eye.
- 2026-10-15 · voice edit keeps the cleanup's marks · Dictate a sentence the cleanup changes, tap the text to edit: the changed and added words stay in the accent colour and the struck removed words are gone. Type inside a marked word, before it and after it, delete across a mark's edge, press ✓: the marks moved with the text (typing inside grows the mark, at its edges stays plain) and the committed text is exactly what was shown · pong, by voice.
- 2026-10-15 · Low-memory preset · Settings → App behavior → Low-memory preset, Apply: back on the launcher it is the Solid look with an opaque terminal, no cursor trail, no effect, and the Reduce idle activity switch is on; picking another look in Appearance brings the old look back · pong, by hand.
- 2026-10-15 · Cursor trail Off · Appearance editor → Terminal → Cursor trail: Off stops the trail at once, a style turns it back on, Cancel restores the earlier state, and Settings shows the same on/off · pong, by hand.
- 2026-10-12 · PR #64 · App chips on a light chip (light theme or a light Look): the icon's ring is
  the dark one, not the white one; on the emulator the light chip's ring was only faintly pale
  (2026-10-14) · pong, by hand, night mode off.
- 2026-09-27 · voice panel · Keyboard → Voice input → Mic sensitivity (Normal, High): soft speech at
  arm's length is picked up on both; High lets in more of a nearby voice or video, Normal fewer;
  keyboard clicks, a fan or air conditioning alone never open a phrase on either · pong, by hand.
- 2026-10-12 · fix(appearance): Custom starts from the Look on screen (with no Custom saved;
  a saved one now comes back instead) · On pong, apply Clear,
  Done, reopen the editor, tap Custom: the sliders show Clear's numbers and the look does not
  change. Tweak Blur, tap Mist, tap Custom: the tweak is back. Undo: Clear again · pong, by hand.
- 2026-10-12 · PR #63 · The resting look at Clear and Mist on pong: the outer ~2 dp of every rim
  now mirrors the wallpaper (quarter-circle bevel along the true normal); it should read as a
  thick glass edge, not a double line. If it reads wrong, the profile in `GlassRefraction` is the
  dial, not the Looks.
- 2026-10-12 · PR #63 · Frame timing with Bend 30 and Dispersion 100 on pong: page slides and
  keyboard up/down at 90 Hz, no frame over 11 ms · `scripts/perf-baseline.sh`.
- 2026-10-12 · PR #63 · Dispersion fringing shows on the city wallpaper between 50 and 100%; on
  a blue test picture it was only measurable, not visible.
- 2026-10-12 · PR #67 · Export settings, then Import settings on pong as the default home: the
  launcher comes back as home within a few seconds with the same look, layout and terminal font
  size, and nothing asks to pick a home app.
- 2026-10-12 · PR #64 · The chip strip with your real usage on pong: Shizuku, Solid Explorer and
  the keyboard types as named chips, and typing "s" pins Shizuku.
- 2026-10-12 · commit "feat(agent-skills): pack the launcher and speech skills for tlstore" · With
  both tarballs from `scripts/pack-agent-skills.sh` unpacked into `~/.agents/skills/` and each
  linked from `~/.claude/skills/`, Claude Code and Codex each: open a pane beside the shell and
  wait on it; answer "how do I change the terminal font" from the docs, naming the settings path;
  with the speech skill, read one answer aloud and stop when told · pong, by hand.
- 2026-10-13 · commit "fix(dock): let a lone pinned-apps row's icons fill its bar" · The pinned
  apps alone on their dock or plank (no A–Z row, no extra keys), Docked and Floating, Icon size at
  its smallest, the default and its largest, with 5 and 10 apps, keyboard up and down: the bar is
  as tall as before and the icons fill it, centred between the ticks and the far rim; 10 apps
  never touch; an A–Z scrub's matches in that row are the same size; the Icon size slider reads
  the bigger icon, and adding an A–Z row in Layout shrinks the icons back to today's size · pong,
  by hand.
- 2026-10-15 · commit "perf(terminal): replay the grid between row crossings of a smooth scroll"
  · Drag, fling and let settle a long transcript in the normal buffer, one pane and split, with a
  transparent frame and an opaque one, keyboard up and down: every frame looks as before (no
  blank or stale grid, the row coming in at the bottom and leaving at the top is whole, the find
  overlay and the padding fill track the text); output arriving and the cursor blinking mid-scroll
  show at once; a pane snapshot (split reveal) mid-fling is whole; on Android 10 the
  `Terminal.scrollCache.draw` frames in a trace cost one node draw, not a render · pong, by hand.
- 2026-10-15 · commit "perf(terminal): keep a scrolled row's recording, record only the rows that
  came in" · Fill the transcript with mixed content (bold, 256 colours, a URL with underlines on,
  a kitty image if easy, and a few text sizing blocks: `printf '\e]66;s=2;Big\a\n'`, no probe
  exists in project-docs/verification), then drag and fling through it, one pane and split: every
  row lands where it did before, rows under a text block and the block itself stay whole and in
  place (also with the block's anchor just above the top edge), the cursor row looks right when it
  scrolls back in, and the row entering at the bottom is whole · pong, by hand.
- 2026-10-15 · PR #75 · The natural glass on pong at Clear, Mist and Tint: the rim reads lit from
  above and softer below, the band brightens toward the lit rim and the edge shows the wallpaper
  more clearly than the frost; it should read as real glass, not a double line or a halo. Frame
  timing with the Looks' values: page slides, keyboard up/down and a dock tap at 90 Hz, no frame
  over 11 ms · `scripts/perf-baseline.sh`, pong, by hand.
- 2026-10-15 · voice, by voice only (nothing over adb can start a dictation; the agent routes
  through the API passed on 2026-10-15) · In one sitting on pong: tap the waiting text on the
  dictation card to edit it (caret where tapped, keyboard under the card, ✓ inserts the edit, Undo
  and Redo, a 7-line scroll does not open the editor); a Polished list shows on its own lines and
  pastes whole in a shell with bracketed paste; a 90-second dictation with E2B on the GPU shows
  `cleanup early` lines in logcat while listening and the cleaned text lands 1–2 s after Pause,
  with `lang=en sent=N/M` lines and no `fallback:context_echo`; with a multilingual Whisper model
  Voice language Auto-detect names a non-English language on the card; an "um" is struck through
  and changed words are in the accent, Undo gives the as-heard text; the screen stays on while
  listening and sleeps after about 3 minutes untouched (timeout 30 s); the grab handle moves pill
  and panel, a sideways swipe never discards, a double tap returns it to the top-right · pong, by
  hand.
- 2026-10-13 · commit "feat(tai): stop a model that runs the phone under 448 MB free" and "fix(tai):
  book a memory stop as a stop, not a crash" · Start an E4B GPU load at about 3.7 GB free with a
  memory hog beside it: `tai logs` shows `oom_guard … stopped the model to keep the phone
  responsive`, the runtime goes away, the launcher and Shizuku stay up, and the Model centre and
  `tai logs` book it as a stop, not a crash. Not run by the agent: the 2 GB watchdog would unload
  first and a load like this froze the phone once · pong, by hand, with everything saved.
- 2026-10-14 · commit "feat(keyboard): slide a layout row's buttons open beneath it" · On pong the
  row opened in about 0.3 s with animations on, ripple included (`~/reports/devcheck-2026-10-15-pong/03-row-open-anim1.mp4`);
  judge whether that reads as the intended ~200 ms. TalkBack reads "name, second line, actions
  hidden" and offers Show/Hide. Typing in the layout editor with the phone's keyboard shrinks the
  XML field above it · pong, by hand.

### Theme icon-pack token vs the Material You render mode (12-13)
- 2026-12-13 · Agent (follow-up glue commit owed) · A theme's stored icon style does not yet
  drive the render mode by itself: the renderer follows the global Material You switch, so a
  theme saved with Glass icons still monochromises while Material You is on, and a theme saved
  with System icons draws stock artwork while it is off. The morning follow-up wires the active
  theme's pack kind into the icon mode decision (system → monochrome layer, glass → tinted,
  original → off, none → today's behaviour); check on pong that each theme's icons follow the
  theme across drawer, dock, Widgets grid and suggestions, in both global looks.

### Morning-after Home fixes (12-13)

- 2026-12-13 · commit "fix(terminal): answer TalkBack's stale palette ids with dead nodes" ·
  On pong with TalkBack on: open the command palette and type until the rows rebuild under
  the reader (shrink the result list, drop a call chip, shrink the keycap strip) — no crash,
  nothing extra spoken, and the live rows, chips and keycaps still activate exactly as a tap
  would · pong, by hand.

### Russian language and the Liquid preset (12-13)

- 2026-12-13 · branch feat/build-next · Settings root shows a **Language** row (Русский /
  English by their own names) above App behavior: until a choice is pinned it names the
  device locale the interface is drawn in; picking Русский redraws the whole interface in
  Russian — every Settings page included — and English brings it back, the pin surviving a
  restart of the launcher; in the command palette `paste`, `вставить` and `зфыеу` (the same
  word typed on the wrong layout) all find Paste in either interface language, keyboard up
  and down · tablet/pong, by hand (warn before any screenshot).
- 2026-12-13 · branch feat/build-next · Appearance › Look gains **Liquid** between Solid and
  Custom: over a still photo and a live video the glass reads wet — a resting glint on the
  outline, the edge's gathered light a touch stronger, colour boosted with shadows held
  back — and bending further when a pane moves; back on Clear, Mist or Tint the resting
  look is exactly as before, Docked and Floating, keyboard up and down · tablet/pong, by
  hand (warn before any screenshot).
- 2026-12-13 · branch feat/build-next · Appearance's rendering toggle gains **HyprYou**
  beside Liquid Glass and Material You: picking it pins the desktop recipe (flat frost at
  85% face, grain 5, vibrancy 130, no wet edge; Corners 16, Margin 12), cards pop in from
  60% on md3 curves, the editor sheet and overlays layer-slide at 333 ms, and floating
  panes stand on a deeper, quarter-black shadow; Undo brings the old mode and numbers
  back, and switching to Liquid Glass or Material You afterwards keeps their own dress ·
  tablet/pong, by hand (warn before any screenshot).
- 2026-12-13 · branch feat/build-next · In HyprYou mode the top strip is HyprYou's bar:
  one flat MD3 ground (`colorBackground`, no rim, no frost) with the sessions chip as a
  flat `surfaceContainer` pill and the window pills round — the active window filled
  `secondaryContainer`, idle numbers dimmed `onSurfaceVariant`, a coloured rim only while
  a window works or asks; the app dock stays at the bottom · tablet/pong, by hand
  (warn before any screenshot).
- 2026-12-13 · branch feat/build-next · The HyprYou bar, maximal: the row window pills now
  sit as workspaces in ONE `surfaceContainer` container pill (active pill
  `secondaryContainer`, labels semibold, no watermark glyph/icon behind them); the
  sessions chip is a full pill with 10dp side padding; the stats/marks stand in their own
  `surfaceContainer` applet pills; the media strip is a round `surfaceContainer` pill with
  `surfaceContainerHigh` transport buttons and a `secondaryContainer` play disc; the clock's
  mono faces draw sans-medium; background-process rows are flat opaque pills; the bar stays
  flat where it joins the dock or stands on the plank · tablet/pong, by hand (warn before
  any screenshot).

### Material You Expressive (12-31)

- 2026-12-31 · branch feat/m3-expressive-complete · **Agent** — Material You mode: the
  Appearance editor's rendering toggle shows **Liquid glass | HyprYou | Material You**;
  picking Material You dresses status bar, A–Z scrub, dock (Docked and Floating), extra
  keys, keyboard capsule/keys/under-pill strip, pane canvas (flat surfaceContainerLowest
  slab with outlineVariant hairline, no frost/tint/grain), X11 pane corner mask (flat arcs
  no wallpaper frame), floating pane content background (surfaceContainerHigh), drawer
  plane/command palette/terminal sheet (flat surfaceContainerLow sheets, scrim from M3),
  and removes glass blur cache at rest (D4) · passes when switching to Liquid glass restores
  blur frames fresh, and all glass settings are byte-identical on return · tablet/pong over
  adb, screenshots.
- 2026-12-31 · branch feat/m3-expressive-complete · **Agent** — Material You: verify no
  clipped or wrapped text at any font scale (1.0, 1.3, 1.5) on phone, foldable, tablet and
  desktop layouts; status bar clock, dock pills, music widget, workspaces 1–10, tray all
  fit · pong over adb, screenshots.
- 2026-12-31 · branch feat/m3-expressive-complete · **Developer** — Material You feel:
  keyboard capsule and keys (surfaceContainerHigh capsule/card, container ladder keys,
  primaryContainer pressed, onSurface legends, forced opaque -1), floating keyboard card
  (surfaceContainerHigh, outlineVariant hairline, no shadow), drawer plane/command
  palette/terminal sheet motion (enter quick, land soft), editor card raise/lower
  (emphasized decelerate 400ms / accelerate 300ms) · pong by hand.
- 2026-12-31 · branch feat/m3-expressive-complete · **Agent** — Glass/HyprYou
  byte-identity: with Material You mode never entered, a full desktop cycle (open/close
  dock, panes, drawer, command palette, keyboard, theme change, wallpaper change) keeps
  every glass surface's behaviour pixel-identical to pre-branch · pong over adb.
