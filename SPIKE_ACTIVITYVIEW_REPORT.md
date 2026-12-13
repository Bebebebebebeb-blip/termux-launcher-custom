# SPIKE REPORT — ActivityView embedding (experiment only, do not land)

Status: **BLOCKED on install-timing gate. Device test NOT performed.**
The spike code is built and CI-green; it was never installed.

## Why no device verdict

Instruction gate: do not install the spike until installed `com.termux`
`versionName` no longer equals `1.3.0+dev.1f26850`, polling up to ~2h, and
not while any CI run on the fork is in progress.

Observed 2026-12-13 20:26 → 22:40 (+06):

- Installed version stayed `1.3.0+dev.1f26850`
  (`firstInstallTime=2026-09-16 20:00:16`, unchanged throughout).
- The other agent's newer mainline build (`feat/build-next`, clock/sessions
  layout) never landed. Its CI failed repeatedly on its own new unit tests
  (e.g. `TopPaneWidgetSlotAlignmentTest`,
  `TerminalHintPanelViewDressTest`) and was immediately re-dispatched:
  runs 49121401679 (ddeef61), 49124707993 (05bd2c684),
  49127834835, 49129112338, 49132322567 (9cab1ce12) — all failure —
  then 49135478489 in progress at cutoff.
- Because a CI run was in progress at essentially every poll, and the
  version gate never cleared within ~2h (extended ~15 min to let the
  then-current run finish; it failed), installing would have violated
  the explicit gate. **Not installed. No verdict on embedding itself.**

Device state at report time: untouched — `versionName=1.3.0+dev.1f26850`,
launcher pid alive (26685), no hidden-api property set
(`getprop | grep -i hiddenapi` empty), no prefs edited, no screenshots
taken (nothing to screenshot — spike activity never ran).

## Spike as built (ready to install when the gate clears)

- Worktree: `/data/data/com.termux/files/home/tl-activityview-spike`
  (isolated; main worktree `forks/termux-launcher-build-next` never edited).
- Branch: `experiment/activityview-embed`, pushed to origin
  (`Bebebebebebeb-blip/termux-launcher-custom`), never merged/pushed to
  `feat/build-next`.
- Commits: `b53bfa413` (probe), `8718d46cc` (fix hidden `UserHandle`
  compile reference). Base `4ec08e565` (≥ `1f268507f`).
- CI: run **49124180097 success** (after two infra/code failures:
  49121661189 Maven-Central 429 on robolectric download; 49122910689
  compile error on `UserHandle.myUserHandle()` — a SystemApi absent from
  the stub, fixed reflectively).
- APK: `/data/data/com.termux/files/usr/tmp/opencode/avspike-evidence/run-49124180097/termux-app_v1.3.0+dev.8718d46_termux_apt-android-7_arm64-v8a/termux-app_v1.3.0+dev.8718d46_termux_apt-android-7_arm64-v8a.apk`
  sha256 `36df9becc7ee495650c5df06dd0202cf7d9ecd63d305a87f297a14c6e40d9cbc`

### What the spike does

`com.termux.app.spike.ActivityViewSpikeActivity` (exported, singleTop,
resizeable, configChanges incl. orientation; **not** HOME, **not**
LAUNCHER, not reachable from normal UI). Layout: small status strip
over a full-screen container.

1. Hidden-API exemption via reflection:
   `dalvik.system.VMRuntime.setHiddenApiExemptions` with `""`,
   `Landroid/app/ActivityView;`, a broader prefix set, and `L` —
   each attempt logged (tag `AVSpike` + on-screen strip).
2. Instantiates `android.app.ActivityView` reflectively
   (`(Context)`, falling back to any declared ctor), dumps its
   ctor/method surface (start/task/release/surface/display/listener)
   and nested classes to logcat.
3. Adds it as a `View`, then after 1.2s (retry at 4.5s) calls
   `startActivity(Intent)` reflectively with the target's launch
   intent (`FLAG_ACTIVITY_NEW_TASK`). Target overridable via extras
   `target`/`component`; default **`com.metrolist.music`**
   (Metrolist Music — present on device; no substitution needed).
   `UserHandle` arg, if needed, is obtained via `Process.myUserHandle`
   reflection (direct compile reference does not exist).
4. Every stage catches `Throwable`, logs to `AVSpike`, and mirrors to
   the status strip — a failure cannot crash home; the screenshot
   alone would show which stage died.

### Device facts gathered (pre-flight, read-only)

- Tablet `wm size 1200x2000`, density 240, Android 12 / SDK 31 target.
- Third-party music app: `com.metrolist.music` (+ `.tap.debug`).
  `pm resolve-activity` → `com.metrolist.android.MainActivityOriginal`
  (many theme aliases); `getLaunchIntentForPackage` will resolve it.
- `getprop | grep -i hidden`: no `dalvik.vm.hiddenapi.*` property set;
  `settings get global hidden_api_policy` = `null`. Root fallback
  (if in-process exemption fails) still to be tried empirically:
  `dalvik.vm.hiddenapi.policy` / `hidden_api_policy` via `su`.

## To finish the test (once the gate clears)

1. Back up current base.apk →
   `/data/data/com.termux/files/usr/tmp/opencode/install-final/backup-prespike.apk`;
   `su -c "/system/bin/pm install -r -t -d <spike apk above>"`;
   verify `firstInstallTime` still `2026-09-16 20:00:16`.
2. `su -c "am start -n com.termux/.app.spike.ActivityViewSpikeActivity"`
   (add `--es target <pkg>` to override). Screenshot; read `AVSpike`
   from `su -c "logcat -d -t 300 *:E | grep -i AVSpike"` (plus status strip).
3. Interact: tap play/pause in embedded Metrolist; compare
   `su -c "dumpsys media_session"` before/after. Tap a search field;
   screenshot for IME. Rotate via
   `su -c "settings put system user_rotation ..."` for resize.
4. If exemption fails, try root hidden-api relaxation, relaunch.
5. **Restore**: reinstall newest mainline artifact matching
   `origin/feat/build-next` HEAD (or dispatch CI if none), verify
   `versionName` + `pidof com.termux`. Never leave spike installed.

## Recommendation

Re-run only steps 1–5 above when the other agent's install has landed
and no CI is running. The probe is ready; the open questions
(exemption works on API 31 targetSdk-28? virtual-display start of a
foreign package permitted? touch/IME/audio through ActivityView?)
remain **unanswered** — no evidence either way yet.
