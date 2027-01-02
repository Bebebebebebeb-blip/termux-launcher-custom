package com.termux.app.quicksettings;

import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.material.color.MaterialColors;
import com.termux.R;
import com.termux.app.chrome.MaterialYouSurface;
import com.termux.app.material.M3;
import com.termux.app.material.MaterialYouTypography;
import com.termux.launcherctl.LauncherCtlNotificationEvent;
import com.termux.launcherctl.LauncherCtlNotificationStore;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The content of the quick settings shade: the header, tile grid, volume control, actions and
 * notifications, laid out to read at a glance.
 *
 * <p>Every tile shows what the system actually reports — the Wi-Fi name, whether Bluetooth is up,
 * whether the night filter is on — read back after a write rather than guessed from the tap, so a
 * control that could not take effect says so instead of lying. The root lane is tried first
 * because it is the one that works without the user leaving the terminal; the platform call is
 * the fallback, and opening the system page is the fallback for that, which is why no tile is
 * ever dead.
 *
 * <p>The launcher-owned states (keep-screen-on) go through {@link Host} because they are its own
 * preferences, not the system's.
 */
public final class QuickSettingsView extends LinearLayout {

    /** The launcher's half: its preferences, and where a control that cannot act should hand off. */
    public interface Host {
        /** The keep-screen-on rule — the idle inhibitor. */
        boolean keepScreenOn();

        void setKeepScreenOn(boolean on);

        /** Hands off to a system page, for a control with no lane of its own. */
        void openSettings(@NonNull String action);
    }

    /** The six tiles, in the order the grid reads. */
    private enum Slot { INTERNET, BLUETOOTH, DARK_MODE, DND, IDLE, NIGHT_LIGHT }

    private static final class Tile {
        final LinearLayout root;
        final TextView title;
        final TextView subtitle;
        final ImageView icon;
        Tile(LinearLayout root, TextView title, TextView subtitle, ImageView icon) {
            this.root = root;
            this.title = title;
            this.subtitle = subtitle;
            this.icon = icon;
        }
    }

    /** One thread for every root call the shade makes: `su` is slow and must never sit on a frame. */
    private static final ExecutorService ROOT = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Legacy inactive tile fill outside the opaque Material You shade. */
    private static final int TILE_IDLE = 0x24FFFFFF;
    private static final int TILE_RADIUS_DP = 14;
    private static final int EXPRESSIVE_TILE_HEIGHT_DP = 80;
    private static final int EXPRESSIVE_CORNER_DP = 28;
    private static final int EXPRESSIVE_CORNER_SMALL_DP = 8;
    private static final int TILE_GAP_DP = 8;
    private static final int ICON_DP = 20;

    @NonNull private final Host mHost;
    @NonNull private final Map<Slot, Tile> mTiles = new EnumMap<>(Slot.class);

    /**
     * The two states the platform has no public way to ask about — Do Not Disturb and the night
     * filter are both behind hidden calls — so they are read back over the root lane on every
     * refresh and held here until the next one. Volatile because the read lands on the main looper
     * from the root thread.
     */
    private volatile boolean mDnd;
    private volatile boolean mNightLight;

    private TextView mDate;
    private TextView mTime;
    private TextView mVolumeValue;
    private SeekBar mVolumeSlider;
    private LinearLayout mNotifications;
    private View mClear;
    @Nullable private View.OnClickListener mCloseListener;

    public QuickSettingsView(@NonNull Context context, @NonNull Host host) {
        super(context);
        mHost = host;
        setOrientation(VERTICAL);
        // The merge root means this view *is* the content, so the card's breathing room lives here.
        int padH = dp(16);
        setPadding(padH, dp(14), padH, dp(16));
        inflate(context, R.layout.quick_settings_view, this);
        bindHeader();
        buildTiles();
        buildActions();
        bindVolumeCard();
        bindClear();
    }

    /** Re-reads every state from the system and repaints. Safe to call whenever something moved. */
    public void refresh() {
        Date now = new Date();
        if (mDate != null) {
            mDate.setText(new SimpleDateFormat("EEE dd MMM", Locale.getDefault())
                .format(now).toUpperCase(Locale.getDefault()));
        }
        if (mTime != null) {
            mTime.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        }
        updateVolume();

        boolean wifi = wifiOn();
        String ssid = wifi ? wifiSsid() : null;
        paint(Slot.INTERNET, wifi, !TextUtils.isEmpty(ssid) ? ssid : onOff(wifi));

        boolean bluetooth = bluetoothOn();
        paint(Slot.BLUETOOTH, bluetooth, onOff(bluetooth));

        boolean dark = darkModeOn();
        paint(Slot.DARK_MODE, dark, onOff(dark));

        boolean dnd = mDnd;
        paint(Slot.DND, dnd, onOff(dnd));

        boolean idle = mHost.keepScreenOn();
        paint(Slot.IDLE, idle, onOff(idle));

        boolean nightLight = mNightLight;
        paint(Slot.NIGHT_LIGHT, nightLight, onOff(nightLight));

        pollStates();
        bindNotifications();
    }

    // ---------------------------------------------------------------- header

    private void bindHeader() {
        TextView title = findViewById(R.id.quick_settings_title);
        mDate = findViewById(R.id.quick_settings_date);
        mTime = findViewById(R.id.quick_settings_time);
        ImageView close = findViewById(R.id.quick_settings_close);
        if (title != null) {
            title.setTextColor(primaryInk());
            MaterialYouTypography.apply(title, getContext(), MaterialYouTypography.Role.DISPLAY,
                1, expressive());
        }
        if (mDate != null) applyTextRole(mDate, MaterialYouTypography.Role.TEXT, 0);
        if (mTime != null) applyTextRole(mTime, MaterialYouTypography.Role.TEXT, 0);
        if (close != null) {
            close.setColorFilter(primaryInk());
            installPressMotion(close, 0.9f);
            close.setOnClickListener(v -> {
                if (mCloseListener != null) mCloseListener.onClick(v);
            });
        }
    }

    public void setCloseListener(@NonNull View.OnClickListener listener) {
        mCloseListener = listener;
    }

    // ------------------------------------------------------------------ tiles

    private void buildTiles() {
        LinearLayout[] rows = {
            findViewById(R.id.quick_settings_tiles_1),
            findViewById(R.id.quick_settings_tiles_2),
            findViewById(R.id.quick_settings_tiles_3),
        };
        Slot[] order = {
            Slot.INTERNET, Slot.BLUETOOTH,
            Slot.DARK_MODE, Slot.DND,
            Slot.IDLE, Slot.NIGHT_LIGHT,
        };
        int[] icons = {
            R.drawable.ic_symbol_wifi, R.drawable.ic_symbol_bluetooth,
            R.drawable.ic_symbol_contrast, R.drawable.ic_symbol_do_not_disturb,
            R.drawable.ic_symbol_timer, R.drawable.ic_symbol_nightlight,
        };
        int[] titles = {
            R.string.quick_settings_tile_internet, R.string.quick_settings_tile_bluetooth,
            R.string.quick_settings_tile_dark_mode, R.string.quick_settings_tile_dnd,
            R.string.quick_settings_tile_idle, R.string.quick_settings_tile_night_light,
        };
        // The first tile in each row keeps the gap; the second runs to the card's padding.
        boolean[] trailing = { false, true, false, true, false, true };

        for (int i = 0; i < order.length; i++) {
            LinearLayout row = rows[i / 2];
            if (row == null) continue;
            Tile tile = makeTile(icons[i], titles[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, LayoutParams.WRAP_CONTENT, 1f);
            if (!trailing[i]) params.setMarginEnd(dp(TILE_GAP_DP));
            row.addView(tile.root, params);
            mTiles.put(order[i], tile);
            wire(order[i], tile.root);
        }
    }

    private Tile makeTile(int iconRes, @StringRes int titleRes) {
        Context context = getContext();
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(VERTICAL);
        root.setGravity(Gravity.START);
        int horizontalPad = dp(14);
        int verticalPad = dp(12);
        root.setPadding(horizontalPad, verticalPad, horizontalPad, verticalPad);
        root.setClickable(true);
        root.setFocusable(true);
        installPressMotion(root, 0.97f);
        if (expressive()) {
            root.setMinimumHeight(dp(EXPRESSIVE_TILE_HEIGHT_DP));
            root.setClipToOutline(true);
        }

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(context);
        title.setText(titleRes);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTextColor(primaryInk());
        MaterialYouTypography.apply(title, context, MaterialYouTypography.Role.DISPLAY, 1,
            expressive());
        top.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        ImageView icon = new ImageView(context);
        icon.setImageResource(iconRes);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        top.addView(icon, new LayoutParams(dp(ICON_DP), dp(ICON_DP)));
        root.addView(top, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        TextView subtitle = new TextView(context);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        subtitle.setTextColor(secondaryInk());
        MaterialYouTypography.apply(subtitle, context, MaterialYouTypography.Role.TEXT, 0,
            expressive());
        LayoutParams subParams = new LayoutParams(
            LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        subParams.topMargin = dp(6);
        root.addView(subtitle, subParams);
        return new Tile(root, title, subtitle, icon);
    }

    /** Sets a tile's subtitle and whether it reads as on. */
    private void paint(@NonNull Slot slot, boolean active, @NonNull String subtitle) {
        Tile tile = mTiles.get(slot);
        if (tile == null) return;
        if (!TextUtils.equals(tile.subtitle.getText(), subtitle)) tile.subtitle.setText(subtitle);

        GradientDrawable background = new GradientDrawable();
        if (expressive()) {
            // HyprYou quick-settings tiles: asymmetric expressive shapes, primaryContainer for
            // enabled controls and surfaceContainer for disabled ones, no glass or shadow.
            float[] radii = active
                ? new float[] {dp(EXPRESSIVE_CORNER_DP), dp(EXPRESSIVE_CORNER_DP),
                    dp(EXPRESSIVE_CORNER_SMALL_DP), dp(EXPRESSIVE_CORNER_SMALL_DP),
                    dp(EXPRESSIVE_CORNER_DP), dp(EXPRESSIVE_CORNER_DP),
                    dp(EXPRESSIVE_CORNER_SMALL_DP), dp(EXPRESSIVE_CORNER_SMALL_DP)}
                : new float[] {dp(EXPRESSIVE_CORNER_DP), dp(EXPRESSIVE_CORNER_DP),
                    dp(EXPRESSIVE_CORNER_DP), dp(EXPRESSIVE_CORNER_DP),
                    dp(EXPRESSIVE_CORNER_SMALL_DP), dp(EXPRESSIVE_CORNER_SMALL_DP),
                    dp(EXPRESSIVE_CORNER_DP), dp(EXPRESSIVE_CORNER_DP)};
            background.setCornerRadii(radii);
            background.setColor(active
                ? M3.primaryContainer(getContext()) : M3.surfaceContainer(getContext()));
        } else {
            background.setCornerRadius(dp(TILE_RADIUS_DP));
            background.setColor(active ? accentContainer() : TILE_IDLE);
        }
        tile.root.setBackground(background);

        int ink = expressive()
            ? (active ? M3.onPrimaryContainer(getContext()) : M3.onSurfaceVariant(getContext()))
            : (active ? onAccentContainer() : secondaryInk());
        if (tile.title.getCurrentTextColor() != ink) tile.title.setTextColor(ink);
        if (tile.subtitle.getCurrentTextColor() != ink) tile.subtitle.setTextColor(ink);
        tile.icon.setColorFilter(ink);
    }

    private void wire(@NonNull Slot slot, @NonNull LinearLayout root) {
        root.setOnClickListener(v -> onTile(slot));
    }

    private void onTile(@NonNull Slot slot) {
        switch (slot) {
            case INTERNET: toggleWifi(); break;
            case BLUETOOTH: toggleBluetooth(); break;
            case DARK_MODE: toggleDarkMode(); break;
            case DND: toggleDoNotDisturb(); break;
            case IDLE: {
                mHost.setKeepScreenOn(!mHost.keepScreenOn());
                refresh();
                break;
            }
            case NIGHT_LIGHT: toggleNightLight(); break;
        }
    }

    // ------------------------------------------------------------- toggles

    private void toggleWifi() {
        boolean on = wifiOn();
        ROOT.execute(() -> {
            boolean ok = execRoot("svc wifi " + (on ? "disable" : "enable"));
            if (!ok) {
                WifiManager manager = wifiManager();
                try {
                    ok = manager != null && manager.setWifiEnabled(!on);
                } catch (SecurityException refused) {
                    ok = false;
                }
            }
            settle(ok, Settings.ACTION_WIFI_SETTINGS);
        });
    }

    private void toggleBluetooth() {
        boolean on = bluetoothOn();
        ROOT.execute(() -> {
            boolean ok = execRoot("svc bluetooth " + (on ? "disable" : "enable"));
            if (!ok) {
                BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                try {
                    ok = adapter != null && (on ? adapter.disable() : adapter.enable());
                } catch (SecurityException refused) {
                    ok = false;
                }
            }
            settle(ok, Settings.ACTION_BLUETOOTH_SETTINGS);
        });
    }

    private void toggleDarkMode() {
        boolean on = darkModeOn();
        ROOT.execute(() -> {
            boolean ok = execRoot("cmd uimode night " + (on ? "no" : "yes"));
            settle(ok, Settings.ACTION_DISPLAY_SETTINGS);
        });
    }

    private void toggleDoNotDisturb() {
        boolean on = mDnd;
        ROOT.execute(() -> {
            boolean ok = execRoot("settings put global zen_mode " + (on ? "0" : "1"));
            if (!ok) {
                // No root lane: the platform call, which only opens if this build was granted
                // Do Not Disturb access on its own system page.
                NotificationManager manager = notificationManager();
                try {
                    if (manager != null && manager.isNotificationPolicyAccessGranted()) {
                        manager.setInterruptionFilter(on
                            ? NotificationManager.INTERRUPTION_FILTER_ALL
                            : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                        ok = true;
                    }
                } catch (SecurityException refused) {
                    ok = false;
                }
            }
            settle(ok, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
        });
    }

    private void toggleNightLight() {
        boolean on = mNightLight;
        ROOT.execute(() -> {
            boolean ok = execRoot("settings put secure night_display_activated " + (on ? "0" : "1"));
            settle(ok, Settings.ACTION_DISPLAY_SETTINGS);
        });
    }

    /** A root lane either took or it hands off; nothing waits on the caller. */
    private void settle(boolean ok, @NonNull String fallbackAction) {
        MAIN.post(() -> {
            if (ok) refresh();
            else mHost.openSettings(fallbackAction);
        });
    }

    private boolean execRoot(@NonNull String command) {
        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true).start();
            return process.waitFor() == 0;
        } catch (Exception refused) {
            return false;
        } finally {
            if (process != null) process.destroy();
        }
    }

    /**
     * The same lane, but for the reads: the setting's value, or null when there is no root, the
     * command refused, or the setting is not there — every one of which the caller reads as "the
     * system is not saying, so say the quiet thing".
     */
    @Nullable private String execRootOutput(@NonNull String command) {
        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true).start();
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()));
            StringBuilder out = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) out.append(line);
            reader.close();
            if (process.waitFor() != 0) return null;
            String value = out.toString().trim();
            return value.isEmpty() || "null".equals(value) ? null : value;
        } catch (Exception refused) {
            return null;
        } finally {
            if (process != null) process.destroy();
        }
    }

    // ---------------------------------------------------------------- state

    @Nullable private WifiManager wifiManager() {
        Context context = getContext().getApplicationContext();
        Object service = context.getSystemService(Context.WIFI_SERVICE);
        return service instanceof WifiManager ? (WifiManager) service : null;
    }

    private boolean wifiOn() {
        WifiManager manager = wifiManager();
        return manager != null && manager.getWifiState() == WifiManager.WIFI_STATE_ENABLED;
    }

    @Nullable private String wifiSsid() {
        WifiManager manager = wifiManager();
        if (manager == null) return null;
        try {
            android.net.wifi.WifiInfo info = manager.getConnectionInfo();
            if (info == null) return null;
            String ssid = info.getSSID();
            if (ssid == null) return null;
            ssid = ssid.replace("\"", "").trim();
            if (ssid.isEmpty() || "<unknown ssid>".equals(ssid)) return null;
            return ssid;
        } catch (SecurityException refused) {
            return null;
        }
    }

    private boolean bluetoothOn() {
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            return adapter != null && adapter.isEnabled();
        } catch (SecurityException refused) {
            return false;
        }
    }

    private boolean darkModeOn() {
        return (getContext().getResources().getConfiguration().uiMode
            & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    @Nullable private NotificationManager notificationManager() {
        Object service = getContext().getSystemService(Context.NOTIFICATION_SERVICE);
        return service instanceof NotificationManager ? (NotificationManager) service : null;
    }

    /**
     * Asks the system for the two states it will not answer for publicly, on the root lane, and
     * repaints their tiles when the answer comes back. Called from every {@link #refresh()}; the
     * tiles show the value read on the previous round in the meantime rather than a guess.
     */
    private void pollStates() {
        ROOT.execute(() -> {
            boolean dnd = zenModeOn(execRootOutput("settings get global zen_mode"));
            boolean nightLight = "1".equals(execRootOutput(
                "settings get secure night_display_activated"));
            MAIN.post(() -> {
                mDnd = dnd;
                mNightLight = nightLight;
                paint(Slot.DND, dnd, onOff(dnd));
                paint(Slot.NIGHT_LIGHT, nightLight, onOff(nightLight));
            });
        });
    }

    /**
     * {@code zen_mode} is 0 for off and 1..3 for the three ways Do Not Disturb can be on; anything
     * else — no root, a refusal, the empty line a missing setting prints — reads as off, which is
     * what the tile says until a poll proves otherwise.
     */
    private static boolean zenModeOn(@Nullable String value) {
        if (value == null) return false;
        String mode = value.trim();
        return "1".equals(mode) || "2".equals(mode) || "3".equals(mode);
    }

    private String onOff(boolean on) {
        return getContext().getString(on ? R.string.quick_settings_on : R.string.quick_settings_off);
    }

    // --------------------------------------------------------------- volume

    private void bindVolumeCard() {
        LinearLayout card = findViewById(R.id.quick_settings_volume_card);
        ImageView icon = findViewById(R.id.quick_settings_volume_icon);
        TextView label = findViewById(R.id.quick_settings_volume_label);
        mVolumeValue = findViewById(R.id.quick_settings_volume_value);
        mVolumeSlider = findViewById(R.id.quick_settings_volume_slider);
        if (card == null || mVolumeSlider == null) return;

        GradientDrawable background = new GradientDrawable();
        if (expressive()) {
            background.setCornerRadii(new float[] {dp(24), dp(24), dp(24), dp(24),
                dp(EXPRESSIVE_CORNER_SMALL_DP), dp(EXPRESSIVE_CORNER_SMALL_DP),
                dp(24), dp(24)});
            background.setColor(M3.surfaceContainer(getContext()));
        } else {
            background.setCornerRadius(dp(18));
            background.setColor(TILE_IDLE);
        }
        card.setBackground(background);
        if (icon != null) icon.setColorFilter(primaryInk());
        if (label != null) {
            label.setTextColor(primaryInk());
            MaterialYouTypography.apply(label, getContext(), MaterialYouTypography.Role.TEXT,
                1, expressive());
        }
        if (mVolumeValue != null) applyTextRole(mVolumeValue, MaterialYouTypography.Role.TEXT, 0);
        mVolumeSlider.setProgressTintList(android.content.res.ColorStateList.valueOf(
            M3.primary(getContext())));
        mVolumeSlider.setThumbTintList(android.content.res.ColorStateList.valueOf(
            M3.primary(getContext())));
        mVolumeSlider.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(
            M3.surfaceContainerHigh(getContext())));
        mVolumeSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                AudioManager audio = audioManager();
                if (audio == null) return;
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                showVolume(progress, Math.max(1, bar.getMax()));
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        updateVolume();
    }

    @Nullable private AudioManager audioManager() {
        Object service = getContext().getSystemService(Context.AUDIO_SERVICE);
        return service instanceof AudioManager ? (AudioManager) service : null;
    }

    private void updateVolume() {
        if (mVolumeSlider == null) return;
        AudioManager audio = audioManager();
        if (audio == null) return;
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int current = Math.min(max, audio.getStreamVolume(AudioManager.STREAM_MUSIC));
        mVolumeSlider.setMax(max);
        mVolumeSlider.setProgress(current);
        showVolume(current, max);
    }

    private void showVolume(int current, int max) {
        if (mVolumeValue == null) return;
        int percent = Math.round(Math.max(0, current) * 100f / Math.max(1, max));
        mVolumeValue.setText(java.text.NumberFormat.getPercentInstance(Locale.getDefault())
            .format(percent / 100f));
    }

    // --------------------------------------------------------- notifications

    private void bindNotifications() {
        mNotifications = findViewById(R.id.quick_settings_notifications);
        if (mNotifications == null) return;
        mNotifications.removeAllViews();

        LauncherCtlNotificationStore store = LauncherCtlNotificationStore.getInstance();
        LauncherCtlNotificationStore.Filter filter = new LauncherCtlNotificationStore.Filter();
        filter.limit = 12;
        List<LauncherCtlNotificationEvent> rows = store.query(filter);

        int shown = 0;
        for (LauncherCtlNotificationEvent row : rows) {
            // The store keeps dismissed rows too; only the live ones are on the shade.
            if (row.removedTime != 0) continue;
            View notification = makeNotification(row);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (shown > 0) params.topMargin = dp(8);
            mNotifications.addView(notification, params);
            if (++shown >= 6) break;
        }
        mNotifications.setVisibility(shown > 0 ? VISIBLE : GONE);
        if (mClear != null) mClear.setVisibility(shown > 0 ? VISIBLE : GONE);
    }

    private View makeNotification(@NonNull LauncherCtlNotificationEvent row) {
        Context context = getContext();
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(VERTICAL);
        int pad = dp(12);
        card.setPadding(pad, dp(10), pad, dp(10));

        GradientDrawable background = new GradientDrawable();
        if (expressive()) {
            background.setCornerRadii(new float[] {
                dp(EXPRESSIVE_CORNER_DP), dp(EXPRESSIVE_CORNER_DP),
                dp(EXPRESSIVE_CORNER_DP), dp(EXPRESSIVE_CORNER_DP),
                dp(EXPRESSIVE_CORNER_SMALL_DP), dp(EXPRESSIVE_CORNER_SMALL_DP),
                dp(EXPRESSIVE_CORNER_DP), dp(EXPRESSIVE_CORNER_DP)});
            background.setColor(M3.surfaceContainer(context));
            card.setClipToOutline(true);
        } else {
            background.setCornerRadius(dp(12));
            background.setColor(TILE_IDLE);
        }
        card.setBackground(background);

        LinearLayout head = new LinearLayout(context);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        String app = !TextUtils.isEmpty(row.appLabel) ? row.appLabel : row.packageName;
        String stamp = new SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(new Date(row.postTime > 0 ? row.postTime : row.messageTime));
        TextView label = new TextView(context);
        label.setText(context.getString(R.string.quick_settings_notification_head, app, stamp));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setTextColor(secondaryInk());
        MaterialYouTypography.apply(label, context, MaterialYouTypography.Role.TEXT, 0,
            expressive());
        head.addView(label, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        ImageView dismiss = new ImageView(context);
        dismiss.setImageResource(R.drawable.ic_symbol_close);
        dismiss.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        dismiss.setAlpha(0.7f);
        dismiss.setPadding(dp(14), dp(14), dp(14), dp(14));
        installPressMotion(dismiss, 0.92f);
        dismiss.setContentDescription(
            context.getString(R.string.quick_settings_notification_dismiss));
        dismiss.setOnClickListener(v -> {
            com.termux.launcherctl.LauncherCtlNotificationListener.dismissNotification(row.key);
            bindNotifications();
        });
        head.addView(dismiss, new LayoutParams(dp(48), dp(48)));
        card.addView(head, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        if (!TextUtils.isEmpty(row.title)) {
            TextView title = new TextView(context);
            title.setText(row.title);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
            title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setTextColor(primaryInk());
            MaterialYouTypography.apply(title, context, MaterialYouTypography.Role.DISPLAY, 1,
                expressive());
            LayoutParams params = new LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(6);
            card.addView(title, params);
        }

        String body = !TextUtils.isEmpty(row.text) ? row.text : row.conversation;
        if (!TextUtils.isEmpty(body)) {
            TextView text = new TextView(context);
            text.setText(body);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            text.setMaxLines(2);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setTextColor(secondaryInk());
            MaterialYouTypography.apply(text, context, MaterialYouTypography.Role.TEXT, 0,
                expressive());
            LayoutParams params = new LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(3);
            card.addView(text, params);
        }
        return card;
    }

    // --------------------------------------------------------------- actions

    private void buildActions() {
        LinearLayout row = findViewById(R.id.quick_settings_actions);
        if (row == null) return;
        addAction(row, R.drawable.ic_symbol_edit, R.string.quick_settings_action_edit,
            v -> mHost.openSettings(Settings.ACTION_SETTINGS));
        addAction(row, R.drawable.ic_symbol_power, R.string.quick_settings_action_power,
            v -> mHost.openSettings("android.intent.action.POWER_MENU"));
        addAction(row, R.drawable.ic_symbol_grid_view, R.string.quick_settings_action_settings,
            v -> mHost.openSettings(Settings.ACTION_DISPLAY_SETTINGS));
    }

    private void addAction(@NonNull LinearLayout row, int iconRes, @StringRes int labelRes,
                           @NonNull OnClickListener onClick) {
        Context context = getContext();
        ImageView button = new ImageView(context);
        button.setImageResource(iconRes);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setColorFilter(primaryInk());
        int pad = dp(9);
        button.setPadding(pad, pad, pad, pad);
        button.setContentDescription(context.getString(labelRes));
        button.setClickable(true);
        button.setFocusable(true);
        installPressMotion(button, 0.92f);
        button.setOnClickListener(onClick);

        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(expressive() ? M3.surfaceContainer(context) : TILE_IDLE);
        button.setBackground(background);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            dp(48), dp(48));
        params.setMarginEnd(dp(8));
        row.addView(button, params);
    }

    private void bindClear() {
        mClear = findViewById(R.id.quick_settings_clear);
        TextView label = findViewById(R.id.quick_settings_clear_label);
        if (label != null) {
            label.setText(R.string.quick_settings_clear);
            label.setTextColor(primaryInk());
        }
        ImageView icon = findViewById(R.id.quick_settings_clear_icon);
        if (icon != null) icon.setColorFilter(primaryInk());
        if (mClear == null) return;
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(16));
        background.setColor(TILE_IDLE);
        mClear.setBackground(background);
        mClear.setOnClickListener(v -> {
            LauncherCtlNotificationStore.getInstance().clearAll();
            bindNotifications();
        });
    }

    // ------------------------------------------------------------------ expressive mode

    private boolean expressive() {
        return MaterialYouSurface.isExpressive(
            TermuxAppSharedPreferences.build(getContext(), false));
    }

    private void applyTextRole(@NonNull TextView view, @NonNull MaterialYouTypography.Role role,
                               int weight) {
        MaterialYouTypography.apply(view, getContext(), role, weight, expressive());
    }

    private void installPressMotion(@NonNull View view, float pressedScale) {
        view.setOnTouchListener((target, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                target.animate().cancel();
                target.setScaleX(pressedScale);
                target.setScaleY(pressedScale);
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP
                || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                target.animate().scaleX(1f).scaleY(1f).setDuration(120L)
                    .setInterpolator(new android.view.animation.PathInterpolator(
                        0.2f, 0f, 0f, 1f)).start();
            }
            return false;
        });
    }

    // ------------------------------------------------------------------ ink

    private int primaryInk() {
        return MaterialColors.getColor(getContext(), com.termux.shared.R.attr.termuxColorOnSurface,
            Color.WHITE);
    }

    private int secondaryInk() {
        return MaterialColors.getColor(getContext(),
            com.termux.shared.R.attr.termuxColorOnSurfaceVariant, 0xCCFFFFFF);
    }

    private int accentContainer() {
        return MaterialColors.getColor(getContext(),
            com.termux.shared.R.attr.termuxColorAccentContainer, 0x597CE2FF);
    }

    private int onAccentContainer() {
        return MaterialColors.getColor(getContext(),
            com.termux.shared.R.attr.termuxColorOnAccentContainer, Color.BLACK);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
