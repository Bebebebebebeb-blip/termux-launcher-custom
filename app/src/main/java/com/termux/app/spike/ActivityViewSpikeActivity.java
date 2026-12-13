package com.termux.app.spike;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * SPIKE ONLY — experiment/activityview-embed branch. Must NOT land in any release.
 *
 * Throwaway probe: can a third-party app be embedded inside this launcher via the
 * hidden android.app.ActivityView (virtual display), reached purely by reflection
 * plus an in-process hidden-API exemption? Launched directly with `am start`,
 * never as HOME/LAUNCHER. Every failure is caught, logged (tag AVSpike) and shown
 * in the status strip so a screenshot alone carries the verdict stage.
 */
public final class ActivityViewSpikeActivity extends AppCompatActivity {

    private static final String TAG = "AVSpike";
    public static final String EXTRA_TARGET = "target";
    public static final String EXTRA_COMPONENT = "component";

    private TextView mStatus;
    private FrameLayout mContainer;
    private Object mActivityView;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final List<String> mLines = new ArrayList<>();

    private void log(String msg) {
        Log.i(TAG, msg);
        mLines.add(msg);
        if (mLines.size() > 40) {
            mLines.remove(0);
        }
        if (mStatus != null) {
            StringBuilder sb = new StringBuilder();
            for (String l : mLines) {
                sb.append(l).append('\n');
            }
            mStatus.setText(sb.toString());
        }
    }

    private void logErr(String stage, Throwable t) {
        Throwable cause = (t instanceof InvocationTargetException && t.getCause() != null) ? t.getCause() : t;
        String msg = stage + " FAILED: " + cause.getClass().getName() + ": " + cause.getMessage();
        Log.e(TAG, msg, cause);
        log(msg);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        mStatus = new TextView(this);
        mStatus.setTextColor(Color.YELLOW);
        mStatus.setTextSize(11f);
        mStatus.setBackgroundColor(Color.argb(200, 0, 0, 0));
        mStatus.setPadding(12, 8, 12, 8);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        root.addView(mStatus, statusLp);

        mContainer = new FrameLayout(this);
        mContainer.setBackgroundColor(Color.DKGRAY);
        LinearLayout.LayoutParams containerLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(mContainer, containerLp);

        setContentView(root);
        log("AVSpike onCreate sdk=" + android.os.Build.VERSION.SDK_INT
            + " device=" + android.os.Build.MODEL
            + " targetSdk=" + getApplicationInfo().targetSdkVersion);

        String targetPkg = getIntent().getStringExtra(EXTRA_TARGET);
        if (targetPkg == null || targetPkg.isEmpty()) {
            targetPkg = "com.metrolist.music";
        }
        final String pkg = targetPkg;
        String component = getIntent().getStringExtra(EXTRA_COMPONENT);
        log("target=" + pkg + " component=" + component);

        log("stage=exemptions begin");
        boolean exempted = tryExemptions();
        log("stage=exemptions done ok=" + exempted);

        Object view = null;
        try {
            view = instantiateActivityView();
        } catch (Throwable t) {
            logErr("stage=instantiate ActivityView", t);
        }
        if (view == null) {
            log("stage=instantiate FAILED view==null, giving up");
            return;
        }
        mActivityView = view;
        log("stage=instantiate OK class=" + view.getClass().getName()
            + " isView=" + (view instanceof View));

        try {
            dumpActivityViewApi(view.getClass());
        } catch (Throwable t) {
            logErr("stage=dumpApi", t);
        }

        if (view instanceof View) {
            mContainer.addView((View) view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            log("stage=addView OK");
        } else {
            log("stage=addView FAILED not a View");
            return;
        }

        final String comp = component;
        mHandler.postDelayed(() -> startTarget(pkg, comp), 1200);
        // Second attempt a few seconds later in case the surface/virtual display was not ready.
        mHandler.postDelayed(() -> {
            log("stage=retry startActivity (2nd)");
            startTarget(pkg, comp);
        }, 4500);
    }

    /** Reflective hidden-API exemption, several spellings. Returns true if any call returned normally. */
    private boolean tryExemptions() {
        boolean anyOk = false;
        try {
            Class<?> vmRuntime = Class.forName("dalvik.system.VMRuntime");
            Method m = vmRuntime.getDeclaredMethod("setHiddenApiExemptions", String[].class);
            m.setAccessible(true);
            String[][] attempts = new String[][]{
                {""},
                {"Landroid/app/ActivityView;"},
                {"Landroid/app/ActivityView;", "Landroid/app/IActivityTaskManager;",
                 "Landroid/view/WindowManager;", "Landroid/hardware/display/DisplayManager;"},
                {"L"},
            };
            for (String[] a : attempts) {
                try {
                    Object r = m.invoke(null, new Object[]{a});
                    log("exempt ok prefixes=" + java.util.Arrays.toString(a) + " ret=" + r);
                    anyOk = true;
                } catch (Throwable t) {
                    logErr("exempt prefixes=" + java.util.Arrays.toString(a), t);
                }
            }
        } catch (Throwable t) {
            logErr("exempt lookup VMRuntime", t);
        }
        return anyOk;
    }

    private Object instantiateActivityView() throws Exception {
        Class<?> clazz = Class.forName("android.app.ActivityView");
        log("ActivityView class loaded: " + clazz);
        // Preferred: (Context)
        try {
            Constructor<?> c = clazz.getConstructor(android.content.Context.class);
            c.setAccessible(true);
            return c.newInstance(this);
        } catch (Throwable t) {
            logErr("ctor(Context)", t);
        }
        // Fallbacks: any single-arg Context-ish ctor, then (Context, AttributeSet) via declared.
        for (Constructor<?> c : clazz.getDeclaredConstructors()) {
            try {
                c.setAccessible(true);
                Class<?>[] types = c.getParameterTypes();
                if (types.length == 1) {
                    return c.newInstance(this);
                } else if (types.length == 2) {
                    return c.newInstance(this, null);
                }
            } catch (Throwable t) {
                logErr("ctor " + c, t);
            }
        }
        throw new NoSuchMethodException("no usable ActivityView constructor");
    }

    private void dumpActivityViewApi(Class<?> clazz) {
        StringBuilder ctors = new StringBuilder("ctors:");
        for (Constructor<?> c : clazz.getDeclaredConstructors()) {
            ctors.append(" [").append(c.toString()).append(']');
        }
        log(ctors.toString());
        StringBuilder methods = new StringBuilder("methods:");
        int n = 0;
        for (Method m : clazz.getDeclaredMethods()) {
            if (m.getName().toLowerCase().contains("start")
                || m.getName().toLowerCase().contains("task")
                || m.getName().toLowerCase().contains("release")
                || m.getName().toLowerCase().contains("surface")
                || m.getName().toLowerCase().contains("display")
                || m.getName().toLowerCase().contains("listener")) {
                methods.append(" [").append(m.toString()).append(']');
                n++;
            }
        }
        log("interesting methods(" + n + "):" + methods);
        StringBuilder nested = new StringBuilder("nested:");
        for (Class<?> c : clazz.getDeclaredClasses()) {
            nested.append(" [").append(c.getName()).append(']');
        }
        log(nested.toString());
    }

    private Intent buildLaunchIntent(String pkg, String component) {
        Intent intent;
        if (component != null && !component.isEmpty()) {
            intent = new Intent(Intent.ACTION_MAIN);
            intent.setComponent(android.content.ComponentName.unflattenFromString(component));
        } else {
            intent = getPackageManager().getLaunchIntentForPackage(pkg);
        }
        if (intent == null) {
            intent = new Intent(Intent.ACTION_MAIN);
            intent.setPackage(pkg);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    private void startTarget(String pkg, String component) {
        if (mActivityView == null) {
            return;
        }
        try {
            Intent intent = buildLaunchIntent(pkg, component);
            log("stage=startActivity intent=" + intent + " viewSize="
                + ((View) mActivityView).getWidth() + "x" + ((View) mActivityView).getHeight()
                + " containerSize=" + mContainer.getWidth() + "x" + mContainer.getHeight());
            boolean ok = invokeStartActivity(intent);
            log("stage=startActivity returned ok=" + ok);
        } catch (Throwable t) {
            logErr("stage=startActivity", t);
        }
    }

    private boolean invokeStartActivity(Intent intent) throws Exception {
        Class<?> clazz = mActivityView.getClass();
        Object myUser = null;
        try {
            myUser = android.os.Process.class.getMethod("myUserHandle").invoke(null);
        } catch (Throwable t) {
            logErr("Process.myUserHandle reflective", t);
        }
        // Exact tries, most likely first. (UserHandle obtained reflectively: its
        // myUserHandle() is SystemApi and absent from the compile stub.)
        Object[][] argSets = new Object[][]{
            {intent},
            {intent, myUser},
            {intent, new Bundle()},
            {intent, myUser, null},
        };
        for (Object[] args : argSets) {
            for (Method m : clazz.getDeclaredMethods()) {
                if (!m.getName().equals("startActivity")) {
                    continue;
                }
                Class<?>[] types = m.getParameterTypes();
                if (types.length != args.length) {
                    continue;
                }
                boolean compatible = true;
                for (int i = 0; i < types.length; i++) {
                    if (args[i] != null && !types[i].isInstance(args[i])
                        && !types[i].isAssignableFrom(args[i].getClass())) {
                        compatible = false;
                        break;
                    }
                }
                if (!compatible) {
                    continue;
                }
                try {
                    m.setAccessible(true);
                    m.invoke(mActivityView, args);
                    log("startActivity via " + m + " OK");
                    return true;
                } catch (Throwable t) {
                    logErr("startActivity via " + m, t);
                }
            }
        }
        // Last resort: public lookup.
        try {
            Method m = clazz.getMethod("startActivity", Intent.class);
            m.invoke(mActivityView, intent);
            log("startActivity via public getMethod OK");
            return true;
        } catch (Throwable t) {
            logErr("startActivity public", t);
        }
        return false;
    }

    @Override
    protected void onDestroy() {
        try {
            if (mActivityView != null) {
                for (Method m : mActivityView.getClass().getDeclaredMethods()) {
                    if (m.getName().equals("release")) {
                        m.setAccessible(true);
                        m.invoke(mActivityView);
                        log("release() OK");
                        break;
                    }
                }
            }
        } catch (Throwable t) {
            logErr("release", t);
        }
        super.onDestroy();
    }
}
