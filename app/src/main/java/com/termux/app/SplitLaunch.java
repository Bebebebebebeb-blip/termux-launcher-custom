package com.termux.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.launcher.model.LauncherAppEntry;

/**
 * Opens an installed app beside the terminal in the system's split-screen pair, so the
 * terminal stays on screen in one half and the app runs as a real activity in the other.
 *
 * <p>The windowing mode travels in the launch-options bundle under the framework's own key
 * ({@code android.activity.windowingMode} — the key {@code ActivityOptions} itself writes
 * for {@code setLaunchWindowingMode}). Writing the bundle directly needs no hidden API:
 * {@code ActivityOptions.makeBasic()} and {@code toBundle()} are public, and the system
 * server reads the key back out of whatever bundle arrives. The reflective setter was the
 * fallback sketched for this in the ActivityView spike; the bundle path made it unnecessary
 * on the API 31 tablet, where {@code setLaunchWindowingMode} is not part of the public SDK
 * surface a targetSdk-28 app may call.
 *
 * <p>Every refusal is a {@code false} return, never an exception: the caller owns the
 * notice. A launch the system accepts but then places fullscreen anyway (a vendor that
 * ignores the mode) still returns {@code true} here — there is no synchronous answer from
 * the system server to tell the two apart, so that case is an owed device check, not a
 * silent fallback coded around.
 */
public final class SplitLaunch {

    /** {@code WindowConfiguration.WINDOWING_MODE_SPLIT_SCREEN_PRIMARY}. */
    public static final int WINDOWING_MODE_SPLIT_SCREEN_PRIMARY = 3;
    /** {@code WindowConfiguration.WINDOWING_MODE_SPLIT_SCREEN_SECONDARY}. */
    public static final int WINDOWING_MODE_SPLIT_SCREEN_SECONDARY = 4;

    /** The launch-options key the framework reads the windowing mode back from. */
    static final String KEY_LAUNCH_WINDOWING_MODE = "android.activity.windowingMode";

    /** ActivityInfo.RESIZE_MODE_UNRESIZEABLE: the target refuses every resize. */
    private static final int RESIZE_MODE_UNRESIZEABLE = 0;

    /** What a beside-launch may do, decided without touching Android. */
    public enum Outcome {
        /** Launch beside. */
        OPEN_BESIDE,
        /** The device itself offers no split-screen pair. */
        DEVICE_UNSUPPORTED,
        /** The target activity declares itself unresizeable. */
        TARGET_UNSUPPORTED,
        /** No launch intent could be built for the target. */
        NO_LAUNCH_INTENT
    }

    /** Cached per process: a device does not gain or lose split-screen while the launcher lives. */
    @Nullable private static volatile Boolean sDeviceSupportsSplit;

    private SplitLaunch() {
    }

    /**
     * The whole decision, pure so the mapping is unit-testable without a device.
     *
     * @param targetResizeable the target's resizeable answer, or {@code null} when the package
     *                         manager could not say — unknown is attempted rather than refused,
     *                         because the system server still has the last word at launch
     */
    @NonNull
    static Outcome decide(boolean deviceSupported, @Nullable Boolean targetResizeable,
                          boolean hasLaunchIntent) {
        if (!hasLaunchIntent) return Outcome.NO_LAUNCH_INTENT;
        if (!deviceSupported) return Outcome.DEVICE_UNSUPPORTED;
        if (targetResizeable != null && !targetResizeable) return Outcome.TARGET_UNSUPPORTED;
        return Outcome.OPEN_BESIDE;
    }

    /** The options bundle carrying {@code mode} under the framework key. */
    @NonNull
    static Bundle optionsBundle(int mode) {
        Bundle options = new Bundle();
        options.putInt(KEY_LAUNCH_WINDOWING_MODE, mode);
        return options;
    }

    /** The bundle a beside-launch sends: split-screen primary. */
    @NonNull
    static Bundle besideOptions() {
        return optionsBundle(WINDOWING_MODE_SPLIT_SCREEN_PRIMARY);
    }

    /**
     * Whether this device can hold a split-screen pair at all.
     *
     * <p>Not the package-manager feature list: the Android 12 tablet this was built on
     * reports no split-screen feature there (verified against {@code pm list features}),
     * while the system server itself answers true to
     * {@code cmd activity supports-split-screen-multi-window} — a feature probe would hide
     * the chip on the very device it works on. Split-screen arrived in API 24 and the
     * system server withholds it from low-RAM devices, so the probe is those two gates;
     * a vendor that disables split anyway is caught by the launch refusing, which the
     * caller reports rather than crashes on.
     */
    public static boolean deviceSupportsSplitScreen(@NonNull Context context) {
        Boolean cached = sDeviceSupportsSplit;
        if (cached != null) return cached;
        boolean supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
            && !isLowRamDevice(context);
        sDeviceSupportsSplit = supported;
        return supported;
    }

    private static boolean isLowRamDevice(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        ActivityManager manager =
            (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        return manager != null && manager.isLowRamDevice();
    }

    /**
     * The target activity's resizeable answer: {@code true}/{@code false} when the package
     * manager knows, {@code null} when it does not (no such activity, no answer). A target
     * that is unresizeable only below its own targetSdk still counts as resizeable here —
     * the system server honours the SDK-versioned spellings on a modern device.
     *
     * <p>The answer lives in ActivityInfo's {@code resizeMode} field, which is not in the
     * public SDK (verified against the API 31 framework and the compileSdk stub: no field
     * to compile against), so it is read reflectively and best-effort. Where hidden-API
     * enforcement refuses the read, the answer is unknown and the launch is attempted —
     * the system server still has the last word, and a refusal there is the caller's
     * notice, never a crash.
     */
    @Nullable
    static Boolean targetResizeable(@NonNull PackageManager packageManager,
                                    @Nullable ComponentName component) {
        if (component == null) return null;
        try {
            ActivityInfo info = packageManager.getActivityInfo(component, 0);
            if (info == null) return null;
            try {
                Object mode = ActivityInfo.class.getField("resizeMode").get(info);
                if (mode instanceof Number) {
                    return ((Number) mode).intValue() != RESIZE_MODE_UNRESIZEABLE;
                }
            } catch (Throwable ignored) {
            }
            return null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Opens {@code entry} beside the calling activity in split-screen.
     *
     * <p>The intent is the catalogue's own, built the way the drawer's launch builds it: the
     * explicit component the catalogue names first, the package's launch intent only when
     * the entry carries no activity. Work-profile entries are refused here — their launch
     * goes through LauncherApps and an {@code am start --user} fallback that cannot carry
     * options — and a refusal is a {@code false}, with the caller's notice as the report.
     *
     * @return true when the launch was handed to the system server without refusing or
     *         throwing; false leaves the caller to say split is unavailable
     */
    public static boolean launchBeside(@NonNull Activity activity,
                                       @NonNull LauncherAppEntry entry) {
        if (entry.appRef.clonedProfile) return false;
        PackageManager packageManager = activity.getPackageManager();
        Intent intent = launchIntent(packageManager, entry);
        if (intent == null) return false;
        Boolean resizeable = targetResizeable(packageManager, intent.getComponent());
        if (decide(deviceSupportsSplitScreen(activity), resizeable, true) != Outcome.OPEN_BESIDE)
            return false;
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            activity.startActivity(intent, besideOptions());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** The catalogue's launch intent for an entry, or null when the entry names no activity. */
    @Nullable
    private static Intent launchIntent(@NonNull PackageManager packageManager,
                                       @NonNull LauncherAppEntry entry) {
        String activityName = entry.appRef.activityName;
        if (!TextUtils.isEmpty(activityName) && activityName.startsWith(".")) {
            activityName = entry.appRef.packageName + activityName;
        }
        if (!TextUtils.isEmpty(activityName)) {
            Intent explicit = new Intent(Intent.ACTION_MAIN);
            explicit.addCategory(Intent.CATEGORY_LAUNCHER);
            explicit.setComponent(new ComponentName(entry.appRef.packageName, activityName));
            return explicit;
        }
        return packageManager.getLaunchIntentForPackage(entry.appRef.packageName);
    }
}
