# TermYou

**Your terminal. Your home screen.** TermYou is a personal fork of
[PickleHik3/termux-launcher](https://github.com/PickleHik3/termux-launcher), itself a fork of
[termux/termux-app](https://github.com/termux/termux-app): the terminal is the Android home
screen, dressed in the look you choose.

<p align="center">
  <a href="https://github.com/Bebebebebebeb-blip/termux-launcher-custom/releases"><b>Releases</b></a> ·
  <a href="https://github.com/Bebebebebebeb-blip/termux-launcher-custom/issues"><b>Issues</b></a> ·
  <a href="https://github.com/PickleHik3/termux-launcher"><b>Upstream launcher</b></a> ·
  <a href="https://github.com/termux/termux-app"><b>Termux</b></a>
</p>

> [!NOTE]
> This is an independent personal fork, not affiliated with the Termux project or with
> PickleHik3/termux-launcher. Report issues [here](https://github.com/Bebebebebebeb-blip/termux-launcher-custom/issues),
> not to Termux.

A live shell session sits in the middle of the screen, with an app dock and drawer, a widgets
page, status chrome and an embedded keyboard drawn around it. Split and floating panes,
workspaces and an optional X11 display let several programs share the home screen; every
surface — blur, opacity, grain, corner radius, edge gap — is themable on its own.

## Screenshots

Captured on a Lenovo TB128FU running this fork (1.3.0+dev), with a live video wallpaper and
the Material You Light look:

<p align="center">
  <img src="screenshots/01-home-terminal.png" alt="Home terminal: a fastfetch pane floating over a live video wallpaper, app tiles on the left, clock, music and GitHub widgets on the right, under the Material You Light top bar" width="100%">
</p>

<p align="center">
  <img src="screenshots/02-hypryou-top-bar.png" alt="Close view of the Material You Light top bar: window chip, new-window button, CPU and RAM pills" width="100%">
</p>

<p align="center">
  <img src="screenshots/05-terminal-pane.png" alt="Terminal pane close-up: fastfetch output over the dimmed live wallpaper" width="78%">
</p>

<p align="center">
  <img src="screenshots/03-widgets.png" alt="Home widgets over the live wallpaper: a music player card and a contribution-graph widget" width="36%">
</p>

<p align="center">
  <img src="screenshots/06-audio-visualizer.png" alt="A terminal audio visualizer pane floating over the live wallpaper" width="100%">
</p>

## Features

**The home screen**

- A live terminal as the actual Android home app, with a dock, a full app drawer (search,
  categories, folders, A–Z index) and a status bar with session/window chips, CPU and RAM and
  weather
- A widgets page with Android widgets, first-party widgets and app-icon tiles you can pin to the
  grid; notification dots, pinned notification cards and shell notifications
- Split panes, layouts and saved workspaces; free-window mode (Ctrl+Alt+Shift+F) floats windows
  over the pinned Home desktop, and a per-pane dim slider controls how much shows through

**The terminal**

- Kitty graphics and Sixel images, the kitty keyboard/hyperlink/clipboard protocols, Nerd Font
  support with the in-app font picker
- Mouse-aware touch for desktop TUIs, a searchable command palette for actions and apps,
  scrollback search and copy mode
- `launcherctl` to launch apps, open and arrange panes and windows, notify and set wallpapers
  from the shell — for you, or for an agent running beside you
- An in-app X11 display: graphical Linux apps install from Termux's `x11-repo` and open from the
  app drawer

**Typing and voice**

- A built-in terminal keyboard (based on [Unexpected Keyboard](https://github.com/Julow/Unexpected-Keyboard)),
  with editable layouts; the system keyboard is a setting away
- On-device voice dictation and read-aloud with downloadable models — audio never leaves the
  phone — plus local OpenAI/Ollama-compatible endpoints. Nothing needs a model to work

**Looks — two independent visual languages**

- **Material You Light** — frosted glass with a desktop-bar top strip and Material 3 surfaces, on Hyprland's
  motion curves; the default look
- **Material You Expressive** — flat, opaque colour roles: capsule shapes, larger
  soft corners on floating cards, system themed icons in your accent colour, an opaque keyboard
  and flat panes with an outline hairline instead of blur
- Switch between them at the top of the Appearance editor. All Look sliders stay live in both
  modes, and switching back to Material You Light brings your glass values back exactly as you left them
- **Live video wallpapers**, picked in the theme picker (Ctrl+Alt+T) or with
  `launcherctl wallpaper set`, playing through glass panes and the widgets page
- The Appearance editor tunes every surface separately: blur, opacity, grain, corner radius and
  edge gap, with inheritance from a shared base
- Themes carry their own icon packs and config files (e.g. a fastfetch config), applied together;
  every keybind announces itself on a pill as it runs, and the `?` hint panel lists every bind
- `tlstore`, the built-in tool store for companion apps made for this launcher (dawn notes,
  fastfetch with animated logos, btop, terminal-browser, agent skills, Claude Code, Codex,
  opencode): `tlstore shell` starts with a fish setup in your wallpaper's colours

## Installation

Download the **arm64-v8a** APK from [Releases](https://github.com/Bebebebebebeb-blip/termux-launcher-custom/releases),
install it, then choose TermYou as your home app (Settings → Apps → Default apps → Home app).
The first launch downloads the Termux bootstrap, so it needs a network connection once.
[Get started](docs/en/Get_Started.md) walks through the first launch.

Upgrading keeps your data: install the new APK over the existing build and your files, settings
and sessions carry over.

> [!WARNING]
> This build uses the `com.termux` package name, so it **replaces** official Termux on your
> device. Because its version code is higher than official Termux's, going back to official
> Termux afterwards means uninstalling first (which deletes your Termux home) — copy `~` to
> shared storage before you switch.

[Obtainium](https://github.com/ImranR98/Obtainium) can also install and update TermYou from
this repository — add the repo URL and filter APKs by `_termux_`.

## Build from source

Development happens on `feat/build-next` and `feat/m3-expressive-complete`. Builds use the
checked-in Gradle wrapper and need an Android SDK and a compatible JDK (the code targets Java
11); see [AGENTS.md](AGENTS.md) for the full reference.

```sh
./gradlew :app:assembleStaging   # shrunk, debuggable test-signed build — what CI ships
./gradlew assembleDebug          # fast local iteration build
./gradlew testDebugUnitTest      # JVM unit tests
```

## Documentation

In-repo guides live in [docs/en/](docs/en/):

- [Get started](docs/en/Get_Started.md) and [Learn the launcher](docs/en/Learn_The_Launcher.md)
- [Command palette and actions](docs/en/Command_Palette_And_Actions.md),
  [custom keybindings](docs/en/Custom_Keybindings.md), [keyboard](docs/en/Keyboard.md)
- [Voice input](docs/en/Voice_Input.md), [text to speech](docs/en/Text_To_Speech.md),
  [on-device AI](docs/en/On_Device_AI.md)
- [Programs and agents inside the terminal](docs/en/Programs_Inside_The_Terminal.md) — read this
  before assuming stock Termux behaviour from a script or an agent in a pane
- [Glossary](docs/GLOSSARY.md) and the [developer specs](project-docs/README.md)

## Releases

Release APKs are published on the [Releases page](https://github.com/Bebebebebebeb-blip/termux-launcher-custom/releases).
Every build shares the same test signing key, so an upgrade installs straight over a previous
build. Nightly builds from CI are attached to workflow runs under Actions.

## Credits and license

TermYou began as a fork of [termux-app](https://github.com/termux/termux-app) (the Termux
project), was developed into a home launcher by [PickleHik3/termux-launcher](https://github.com/PickleHik3/termux-launcher)
(inspired by [TEL](https://github.com/t-e-l/tel) and built partly on
[termux-monet](https://github.com/Termux-Monet/termux-monet)), and this repository is a personal
fork adding Material You Light and Material You Expressive looks, live video wallpapers, free windows and theme packs.
All credit for the foundations belongs to the Termux, TEL, Termux:Monet and upstream launcher
developers and contributors; [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) lists exactly what
is included or adapted (Unexpected Keyboard, kitty's terminal protocols, Termux:X11, Noctalia
theme templates and more).

This project is released under the **GNU General Public License v3.0** — see [LICENSE](LICENSE),
with the exceptions recorded in [LICENSE-EXCEPTIONS.md](LICENSE-EXCEPTIONS.md). Bundled
third-party components keep their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
It is an independent fork with no affiliation to the official Termux project.
