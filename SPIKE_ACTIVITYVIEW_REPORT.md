# SPIKE REPORT — ActivityView embedding (experiment only, do not land)

Status: **DEVICE TEST PERFORMED 2026-12-13 ~22:59 (+06) — VERDICT: IMPOSSIBLE on this device.**
`android.app.ActivityView` does not exist in this tablet's Android 12 (API 31)
framework, so no third-party app can be embedded via ActivityView here,
regardless of hidden-API exemption or root. Spike was installed, run,
photographed, and **mainline was restored the same evening** (see
"Device test" below). The earlier blocked-on-gate history is kept in
"Why no device verdict (first attempt)" further down.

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

## Device test (2026-12-13, second attempt) — verdict: impossible here

Foreground gate passed on the first poll: resumed activity was
`com.termux/.app.TermuxActivity` (not merely installed — actually the
launcher). Pre-install state: `versionName=1.3.0+dev.d33ac87`,
`firstInstallTime=2026-09-16 20:00:16`; fork CI latest run
49135478489 `success`, none in progress (re-checked with
`gh run list --repo Bebebebebebeb-blip/termux-launcher-custom --limit 3`).

1. Backed up the then-current base.apk to
   `/data/data/com.termux/files/usr/tmp/opencode/install-final/backup-prespike.apk` (55 MB).
2. Installed the spike APK (CI run 49124180097) with
   `su -c "/system/bin/pm install -r -t -d …"`. Verified
   `versionName=1.3.0+dev.8718d46`, `firstInstallTime` preserved
   (`2026-09-16 20:00:16`), launcher pid alive. (The harness server
   restarted mid-install both times this evening; each install
   completed anyway and was verified after the restart.)
3. Launched `su -c "am start -n com.termux/com.termux.app.spike.ActivityViewSpikeActivity"`
   (manifest `.app.spike.ActivityViewSpikeActivity`). The spike became
   the resumed activity. Screenshot:
   `/data/data/com.termux/files/usr/tmp/opencode/avspike-evidence/test2-20261213/avspike1.png`
   Full AVSpike logcat:
   `…/test2-20261213/logcat-avspike-full.txt`.

Status strip in the screenshot, verbatim stage lines:

```text
AVSpike onCreate sdk=31 device=Lenovo TB128FU targetSdk=28
target=com.metrolist.music component=null
stage=exemptions begin
exempt prefixes=[] FAILED: java.lang.NullPointerException: null receiver
exempt prefixes=[Landroid/app/ActivityView;] FAILED: …
exempt prefixes=[Landroid/app/ActivityView;, Landroid/app/IActivityTaskManager;, Landroid/view/WindowManager;, Landroid/hardware/display/DisplayManager;] FAILED: …
exempt prefixes=[L] FAILED: …
stage=exemptions done ok=false
stage=instantiate ActivityView FAILED: java.lang.ClassNotFoundException: android.app.ActivityView
stage=instantiate FAILED view==null, giving up
```

Key logcat lines (tag `AVSpike`, pid 19472):

```text
12-13 22:59:18.226 19472 19472 I AVSpike : exempt prefixes=[] FAILED: java.lang.NullPointerException: null receiver
12-13 22:59:18.228 19472 19472 I AVSpike : stage=exemptions done ok=false
12-13 22:59:18.236 19472 19472 E AVSpike : stage=instantiate ActivityView FAILED: java.lang.ClassNotFoundException: android.app.ActivityView
12-13 22:59:18.236 19472 19472 E AVSpike : Caused by: java.lang.ClassNotFoundException: Didn't find class "android.app.ActivityView" on path: DexPathList[[zip file "/data/app/~~Ae90-U91oSZlrTbK8fnI9Q==/com.termux-4dD9kngtqG5BCS10XRJB0Q==/base.apk"],nativeLibraryDirectories=[…]]
12-13 22:59:18.236 19472 19472 I AVSpike : stage=instantiate FAILED view==null, giving up
```

Two distinct failures; only the second is fatal to the idea:

- **Probe bug (exemption stage):** every exemption call threw
  `NullPointerException: null receiver` at
  `ActivityViewSpikeActivity.java:160` — the probe calls
  `Method.invoke(null, …)` on `VMRuntime.setHiddenApiExemptions`,
  which is an *instance* method (must invoke on
  `VMRuntime.getRuntime()`). So the in-process exemption was never
  actually attempted by this build. Fixing that one line would be
  needed to test the exemption question in isolation.
- **Fatal (instantiate stage): the class is not in the ROM.**
  `Class.forName("android.app.ActivityView")` → `ClassNotFoundException`.
  To distinguish hidden-API denial from genuine absence, the boot
  jars were searched directly: byte-count of `ActivityView` in the
  dex entries of `/system/framework/framework.jar` is **0** (sanity
  controls in the same dex: `Landroid/app/Activity;` ×7,
  `VirtualDisplay` ×36), and across **all** `/system/framework/*.jar`
  the total is **0**. The class was removed from the framework in
  Android 12; no exemption (in-process or root-relaxed
  `hidden_api_policy`) can conjure a class that is not in the dex.
  For that reason the report's earlier "try root hidden-API
  relaxation and relaunch" fallback was **not** run — it cannot
  change this outcome. No hidden-API property/setting was changed
  at any point (verified after: `dalvik.vm.hiddenapi.policy` empty,
  `settings get global hidden_api_policy` = `null`, no `hidden`
  props).

Interaction probes (tap play/pause, IME/search field, rotation,
audio) were **not applicable**: no ActivityView instance ever
existed, so `startActivity` was never reached and nothing was
embedded to tap. `dumpsys media_session` before vs after is
identical — the only session is the pre-existing paused
`com.metrolist.music.tap.debug` session (state=2, position=61159,
speed=0.0), untouched by the spike. Touch/IME/audio through
ActivityView remain formally untested, but moot for this route on
API 31. Target compatibility note: the default target
`com.metrolist.music` is present, but the live session is from
`com.metrolist.music.tap.debug`.

**Restore (done before this report was written):** `origin/feat/build-next`
was still `f570f994a` (docs-only beyond `d33ac87`, fetched read-only
in the main worktree), so the existing mainline artifact from run
49135478489 was reinstalled:
`su -c "/system/bin/pm install -r -t -d /data/data/com.termux/files/usr/tmp/opencode/install-final/run-49135478489/termux-app_v1.3.0+dev.d33ac87_termux_apt-android-7_arm64-v8a.apk"`.
Verified on device afterwards: `versionName=1.3.0+dev.d33ac87`
(**not** the spike), `firstInstallTime=2026-09-16 20:00:16`
preserved, `pidof com.termux` alive (24132), launcher
`com.termux/.app.TermuxActivity` resumed. **The spike is not left
installed.** The pre-spike backup at `backup-prespike.apk` is no
longer needed for rollback but is kept in tmp.

## Recommendation

Do not pursue ActivityView embedding on Android 12+ devices: the
class is absent from the API 31 framework (removed in Android 12),
so the route is dead before hidden-API policy even matters — and
this probe additionally shows targetSdk-28 processes have no other
leverage here. Any future "embed a third-party app" work would need
a different mechanism (e.g. a privileged/virtual-display
implementation of one's own via the shell/privileged lane), not
`android.app.ActivityView`. If the exemption question itself is ever
revisited on an older ROM where the class exists, first fix the
probe's `invoke(null, …)` receiver bug (`VMRuntime.getRuntime()`).

