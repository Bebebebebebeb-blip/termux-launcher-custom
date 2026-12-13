# Device checks — About screen and update check

Separate from `project-docs/device-checks.md` on purpose: the About/update-check
agent was asked not to edit that file. These items owe an on-device pass
(install was explicitly out of scope for that agent; check is interactive).

## Settings → About & help

- [ ] **About row reads well.** The "About Termux Launcher" row shows its one-line
  summary; tapping it opens a dialog with the description sentence, the
  "Based on Termux … and Termux Launcher …" credit, "Licensed under the GNU
  General Public License v3", "Fork by Bebebebebebeb-blip", and the version line.
  Dialog text fits at 1.3× font scale (no clipped lines made the row unreadable).
- [ ] **Version row shows the build.** "Version and build" summary reads
  "Version <versionName> · build <versionCode>" for the installed build; tapping
  still opens the existing version/build report.
- [ ] **Licenses entry.** Summary names GPLv3 ("GNU GPLv3 and other open-source
  licenses"); tapping opens the existing license texts screen.
- [ ] **Project links.** "Source code" opens this fork
  (Bebebebebebeb-blip/termux-launcher-custom); "Based on Termux Launcher" opens
  PickleHik3/termux-launcher; "Based on Termux" opens termux/termux-app.
- [ ] **Russian locale.** With the app language set to Русский, the same rows,
  summaries and the About dialog are fully in Russian (no English fallbacks).

## Check for updates

- [ ] **Online, no newer release.** Tap "Check for updates" with connectivity:
  the row disables and shows "Checking for updates…", then a dialog says the
  installed version is the latest available (or, if the fork has no published
  release yet, the "Could not check" dialog — expected until a release exists).
- [ ] **Offline.** Airplane mode on, tap the row: same temporary "Checking…"
  state, then "Could not check for updates / Check your connection and try
  again." The row is tappable again afterwards.
- [ ] **Newer release available.** Once the fork has a release newer than the
  installed core version: dialog names the release, and its positive button
  ("Open release page") opens that release in the browser. Cancel closes without
  opening anything. Nothing auto-installs (verify no download starts).
- [ ] **Dev build of the latest core.** A `<versionName>+dev.<sha>` build of the
  latest released core reports "Up to date" (comparison is by numeric core).
