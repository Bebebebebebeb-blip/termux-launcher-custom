# Quick settings

A round button trailing the compact top row opens a launcher-side quick-settings surface:
Wi-Fi and Bluetooth toggles, a media block, and a few entries that hand off to the system
panel. It is chrome, not an app screen — the terminal stays live behind it.

Recorded from the queue entry in `project-docs/agent-diary.md` (2026-12-14). Open while the
work is in flight; moves to `project-docs/reference/` once it lands.

## Words (from `docs/GLOSSARY.md`)

- **Chrome** — everything drawn around a page: status bar, dock, keyboard, borders, corner tabs.
  This feature is chrome.
- Do **not** call anything here *Panel* (that is the dictation card's body), *Surface* (a
  `SurfaceSlot` of settable glass), *Slab* (a pane's glass sheet) or *Pill* (the dictation card).
  The system's notification shade is a different thing and is never intercepted — a press in
  Android's own strip at the top still pulls it down (glossary, **Status swipe**).
- Classes are `QuickSettings*`. The button is the **quick settings button**.

## Shape

```
terminal_status_row  (StatusRowLayout, the compact top row)
└── terminal_status_widgets            ← existing end widgets (AI, mouse), never hidden as a whole
    └── terminal_status_quick_settings ← NEW round button, last child, so it trails the row
```

Adding it inside `terminal_status_widgets` (rather than as a sibling of it) is deliberate:
`TermuxActivity.statsClusterBounds()` reserves the row's end by `terminal_status_widgets`'s
left edge, so the centred stats cluster already keeps clear of the button with no change to
that geometry. Reordering in `applyStatsClusterArrangement()` only touches the stats cluster's
own children, so a child of the end-widgets container is never moved.

The surface itself is a focusless view inside the activity — the same rule the command palette
and the sheet follow (a dialog window would take focus and summon the system IME). It is
registered in `OverlayRegistry` so Back, HOME, rotation and `onStop` close it through the one
derived chain.

## Controls

| Control | Behaviour |
|---|---|
| Wi-Fi | Root lane preferred (`svc wifi enable/disable`), state read back; falls back to the API/panel when root is not granted. |
| Bluetooth | Same, `svc bluetooth`. |
| Internet, Airplane, VPN | Panel-open fallbacks: we do not drive them, we hand off to the system panel. |
| Player | Reuses the existing `MediaWidgetView` / `TopPaneFeed` pipeline (its listener is already granted). |
| LocalSend | Conditional open only — the app is not installed on this device, so the entry is hidden unless it resolves. |

Every toggle shows its **actual** state, read back after the write, never an optimistic guess.
A control that cannot read its state is hidden rather than shown stale.

## Dressing

Per-mode, through a `GlassSurfaceFactory` fork, so the surface wears whatever the current mode
wears (blur, opacity, grain, tint, corner radius, side gap) exactly as the status bar and dock
do — not a hand-picked colour that drifts from the mode. Inherited surfaces follow Base; an
override is honoured.

## Text

Product copy only — what the user gets, no mechanism. `«Liquid Glass»` stays untranslated in
the RU locale (pinned).

## Permissions and editions

Manifest additions, additive and identical on all three editions (no applicationId, ABI,
placeholder or signing impact — so no identity decision is needed, only the record that none is):

`ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `BLUETOOTH`, `BLUETOOTH_ADMIN`.

`targetSdkVersion` stays 28 on every edition (AGENTS.md — the SELinux domain rule). The root
lane is preferred precisely because at this targetSdk the legacy Bluetooth/Wi-Fi paths are the
ones available; the API fallback must be written against what 28 actually exposes.

## Stages

1. Button + empty surface: opens/closes, Back closes it, dressed per-mode. Green build.
2. Wi-Fi and Bluetooth toggles with the root lane and read-back; API fallback.
3. Media block, LocalSend, and the hand-off entries.
4. Permissions, strings, docs; move this file to `project-docs/reference/`.

## Open

- Whether the button is always present or only on places that show the status bar (decide from
  `isStatusBarCompact()` / the place, and mirror it in the way out — a one-way door is a bug).
- Whether the surface needs its own `SurfaceDirtyLedger.FrostRect` entry for the wallpaper frost,
  as the command palette has.
