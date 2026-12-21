package com.termux.app.quicksettings;

import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.material.color.MaterialColors;
import com.termux.R;
import com.termux.launcherctl.LauncherCtlNotificationEvent;
import com.termux.launcherctl.LauncherCtlNotificationStore;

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
 * The content of the quick settings shade: the header, the tile grid, the action row and the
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
        /** Who is signed in, for the header. */
        @NonNull String userName();

        /** The keep-screen-on rule — the idle inhibitor. */
        boolean keepScreenOn();

        void setKeepScreenOn(boolean on);

        /** Hands off to a system page, for a control with no lane of its own. */
        void openSettings(@NonNull String action);
    }

    /** The thirteen tiles, in the order the grid reads. */
    private enum Slot {
        INTERNET, BLUETOOTH, DARK_MODE, DND, IDLE, NIGHT_LIGHT,
        VPN, AUTO_BRIGHTNESS, AIRPLANE_MODE, SILENT, SCREEN_RECORD, SCREENSHOT, HOTSPOT
    }

    private static final class Tile {
        final LinearLayout root;
        final TextView subtitle;
        Tile(LinearLayout root, TextView subtitle) { this.root = root; this.subtitle = subtitle; }
    }

    /** One thread for every root call the shade makes: `su` is slow and must never sit on a frame. */
    private static final ExecutorService ROOT = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Inactive tile over glass. Light enough to read as a surface, not so much it glows. */
    private static final int TILE_IDLE = 0x24FFFFFF;
    private static final int TILE_RADIUS_DP = 14;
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
    private volatile boolean mAirplaneMode;
    private volatile boolean mAutoBrightness;
    private volatile boolean mSilent;
    private volatile boolean mScreenRecord;
    private volatile boolean mHotspot;
    private volatile boolean mVpn;

    private TextView mDate;
    private TextView mUser;
    private LinearLayout mNotifications;
    private View mClear;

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
        bindClear();
    }

    /** Re-reads every state from the system and repaints. Safe to call whenever something moved. */
    public void refresh() {
        if (mDate != null) {
            mDate.setText(new SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault())
                .format(new Date()));
        }
        if (mUser != null) mUser.setText(mHost.userName());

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

        boolean vpn = vpnOn();
        mVpn = vpn;
        paint(Slot.VPN, vpn, onOff(vpn));

        boolean silent = silentOn();
        mSilent = silent;
        paint(Slot.SILENT, silent, onOff(silent));

        // A capture takes a picture of whatever is up; it is an action, so it says what it does
        // rather than claiming a state it does not have.
        paint(Slot.SCREENSHOT, false,
            getContext().getString(R.string.quick_settings_tile_capture));

        boolean recording = mScreenRecord;
        paint(Slot.SCREEN_RECORD, recording, getContext().getString(recording
            ? R.string.quick_settings_tile_record_stop : R.string.quick_settings_tile_record_start));

        boolean hotspot = mHotspot;
        paint(Slot.HOTSPOT, hotspot, onOff(hotspot));

        pollStates();
        bindNotifications();
    }

    // ---------------------------------------------------------------- header

    private void bindHeader() {
        mDate = findViewById(R.id.quick_settings_date);
        mUser = findViewById(R.id.quick_settings_user);
    }

    // ------------------------------------------------------------------ tiles

    private void buildTiles() {
        LinearLayout[] rows = {
            findViewById(R.id.quick_settings_tiles_1),
            findViewById(R.id.quick_settings_tiles_2),
            findViewById(R.id.quick_settings_tiles_3),
            findViewById(R.id.quick_settings_tiles_4),
            findViewById(R.id.quick_settings_tiles_5),
            findViewById(R.id.quick_settings_tiles_6),
            findViewById(R.id.quick_settings_tiles_7),
        };
        Slot[] order = {
            Slot.INTERNET, Slot.BLUETOOTH,
            Slot.DARK_MODE, Slot.DND,
            Slot.IDLE, Slot.NIGHT_LIGHT,
            Slot.VPN, Slot.AUTO_BRIGHTNESS,
            Slot.AIRPLANE_MODE, Slot.SILENT,
            Slot.SCREEN_RECORD, Slot.SCREENSHOT,
            Slot.HOTSPOT,
        };
        int[] icons = {
            R.drawable.ic_symbol_wifi, R.drawable.ic_symbol_bluetooth,
            R.drawable.ic_symbol_contrast, R.drawable.ic_symbol_do_not_disturb,
            R.drawable.ic_symbol_timer, R.drawable.ic_symbol_nightlight,
            R.drawable.ic_symbol_vpn, R.drawable.ic_symbol_auto_brightness,
            R.drawable.ic_symbol_airplane_mode, R.drawable.ic_symbol_silent,
            R.drawable.ic_symbol_screen_record, R.drawable.ic_symbol_screenshot,
            R.drawable.ic_symbol_hotspot,
        };
        int[] titles = {
            R.string.quick_settings_tile_internet, R.string.quick_settings_tile_bluetooth,
            R.string.quick_settings_tile_dark_mode, R.string.quick_settings_tile_dnd,
            R.string.quick_settings_tile_idle, R.string.quick_settings_tile_night_light,
            R.string.quick_settings_tile_vpn, R.string.quick_settings_tile_auto_brightness,
            R.string.quick_settings_tile_airplane_mode, R.string.quick_settings_tile_silent,
            R.string.quick_settings_tile_screen_record, R.string.quick_settings_tile_screenshot,
            R.string.quick_settings_tile_hotspot,
        };
        // The first tile in each row keeps the gap; the second runs to the card's padding.
        boolean[] trailing = { false, true, false, true, false, true,
            false, true, false, true, false, true, false };

        for (int i = 0; i < order.length; i++) {
            LinearLayout row = rows[i / 2];
            if (row == null) continue;
            // Internet, Bluetooth and VPN lead to a page of their own, so they carry the chevron;
            // the rest change something and stay where they are.
            Tile tile = makeTile(icons[i], titles[i],
                i == 0 || i == 1 || order[i] == Slot.VPN);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, LayoutParams.WRAP_CONTENT, 1f);
            if (!trailing[i]) params.setMarginEnd(dp(TILE_GAP_DP));
            row.addView(tile.root, params);
            mTiles.put(order[i], tile);
            wire(order[i], tile.root);
        }
    }

    private Tile makeTile(int iconRes, @StringRes int titleRes, boolean chevron) {
        Context context = getContext();
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(HORIZONTAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(12);
        root.setPadding(pad, pad, pad, pad);
        root.setClickable(true);
        root.setFocusable(true);

        LinearLayout body = new LinearLayout(context);
        body.setOrientation(VERTICAL);
        body.setGravity(Gravity.START);

        ImageView icon = new ImageView(context);
        icon.setImageResource(iconRes);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        body.addView(icon, new LayoutParams(dp(ICON_DP), dp(ICON_DP)));

        TextView title = new TextView(context);
        title.setText(titleRes);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTextColor(primaryInk());
        LayoutParams titleParams = new LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = dp(9);
        body.addView(title, titleParams);

        TextView subtitle = new TextView(context);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        subtitle.setTextColor(secondaryInk());
        LayoutParams subParams = new LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        subParams.topMargin = dp(2);
        body.addView(subtitle, subParams);

        root.addView(body, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        if (chevron) {
            ImageView arrow = new ImageView(context);
            arrow.setImageResource(R.drawable.ic_symbol_chevron_right);
            arrow.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            arrow.setAlpha(0.6f);
            root.addView(arrow, new LayoutParams(dp(14), dp(14)));
        }
        return new Tile(root, subtitle);
    }

    /** Sets a tile's subtitle and whether it reads as on. */
    private void paint(@NonNull Slot slot, boolean active, @NonNull String subtitle) {
        Tile tile = mTiles.get(slot);
        if (tile == null) return;
        if (!TextUtils.equals(tile.subtitle.getText(), subtitle)) tile.subtitle.setText(subtitle);

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(TILE_RADIUS_DP));
        background.setColor(active ? accentContainer() : TILE_IDLE);
        tile.root.setBackground(background);

        int ink = active ? onAccentContainer() : secondaryInk();
        if (tile.subtitle.getCurrentTextColor() != ink) tile.subtitle.setTextColor(ink);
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
            case VPN: toggleVpn(); break;
            case AUTO_BRIGHTNESS: toggleAutoBrightness(); break;
            case AIRPLANE_MODE: toggleAirplaneMode(); break;
            case SILENT: toggleSilent(); break;
            case SCREEN_RECORD: toggleScreenRecord(); break;
            case SCREENSHOT: toggleScreenshot(); break;
            case HOTSPOT: toggleHotspot(); break;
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

    private void toggleAirplaneMode() {
        boolean on = !mAirplaneMode;
        ROOT.execute(() -> {
            // The setting is what ConnectivityService watches; the broadcast is what tells the
            // rest of the system the icon moved. The exit code belongs to the setting.
            boolean ok = execRoot("settings put global airplane_mode_on " + (on ? 1 : 0)
                + " && am broadcast -a android.intent.action.AIRPLANE_MODE --ez state "
                + (on ? "true" : "false") + " >/dev/null 2>&1");
            settle(ok, Settings.ACTION_AIRPLANE_MODE);
        });
    }

    private void toggleAutoBrightness() {
        boolean on = !mAutoBrightness;
        ROOT.execute(() -> {
            boolean ok = execRoot("settings put system screen_brightness_mode " + (on ? 1 : 0));
            settle(ok, Settings.ACTION_DISPLAY_SETTINGS);
        });
    }

    private void toggleVpn() {
        // Nothing here can connect or drop an arbitrary VPN — the tile reports whether one is
        // carrying the network and hands the driving to the page that owns that.
        mHost.openSettings(Settings.ACTION_SETTINGS);
    }

    private void toggleSilent() {
        boolean on = !mSilent;
        try {
            AudioManager audio = audioManager();
            if (audio != null) {
                audio.setRingerMode(on
                    ? AudioManager.RINGER_MODE_SILENT : AudioManager.RINGER_MODE_NORMAL);
                refresh();
                return;
            }
        } catch (SecurityException refused) {
            // A Do Not Disturb rule can refuse the change; that page is where the rule is fixed.
        }
        mHost.openSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
    }

    private void toggleScreenRecord() {
        boolean on = !mScreenRecord;
        ROOT.execute(() -> {
            if (on) {
                // Detached: --time-limit would otherwise hold this thread, and with it every later
                // root call the shade makes, for as long as the recording runs.
                boolean ok = execRoot("mkdir -p /sdcard/Movies && nohup screenrecord"
                    + " --time-limit 180 /sdcard/Movies/ScreenRecord-$(date +%s).mp4"
                    + " >/dev/null 2>&1 &");
                settle(ok, Settings.ACTION_SETTINGS);
            } else {
                // SIGINT rather than KILL: screenrecord writes its index on the way out, and
                // without that write the file it just made will not play.
                execRoot("pkill -INT screenrecord");
                settle(true, Settings.ACTION_SETTINGS);
            }
        });
    }

    private void toggleScreenshot() {
        ROOT.execute(() -> {
            boolean ok = execRoot("mkdir -p /sdcard/Pictures/Screenshots && screencap -p"
                + " /sdcard/Pictures/Screenshots/Screenshot-$(date +%s).png");
            settle(ok, Settings.ACTION_SETTINGS);
        });
    }

    private void toggleHotspot() {
        boolean on = !mHotspot;
        ROOT.execute(() -> {
            boolean ok = execRoot(on
                ? "cmd wifi start-softap Termux open termux-hotspot"
                : "cmd wifi stop-softap");
            settle(ok, Settings.ACTION_WIFI_SETTINGS);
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

    @Nullable private AudioManager audioManager() {
        Object service = getContext().getSystemService(Context.AUDIO_SERVICE);
        return service instanceof AudioManager ? (AudioManager) service : null;
    }

    /**
     * No sound is getting out: silent and vibrate both leave the ringer quiet, and that is what
     * the tile promises.
     */
    private boolean silentOn() {
        AudioManager audio = audioManager();
        if (audio == null) return false;
        try {
            return audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL;
        } catch (SecurityException refused) {
            return false;
        }
    }

    /**
     * Whether a VPN is carrying the active network right now. The platform offers no way to ask a
     * VPN to come up or go down, so this is the whole honest answer: it is on, or it is not.
     */
    private boolean vpnOn() {
        try {
            Object service = getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if (!(service instanceof ConnectivityManager)) return false;
            ConnectivityManager connectivity = (ConnectivityManager) service;
            Network active = connectivity.getActiveNetwork();
            NetworkCapabilities caps = active == null ? null
                : connectivity.getNetworkCapabilities(active);
            return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
        } catch (Exception refused) {
            return false;
        }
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
            boolean airplane = "1".equals(execRootOutput("settings get global airplane_mode_on"));
            boolean autoBrightness = "1".equals(execRootOutput(
                "settings get system screen_brightness_mode"));
            boolean recording = execRootOutput("pidof screenrecord") != null;
            boolean hotspot = execRootOutput("dumpsys wifi | grep -m1 ROLE_SOFTAP") != null;
            MAIN.post(() -> {
                mDnd = dnd;
                mNightLight = nightLight;
                mAirplaneMode = airplane;
                mAutoBrightness = autoBrightness;
                mScreenRecord = recording;
                mHotspot = hotspot;
                paint(Slot.DND, dnd, onOff(dnd));
                paint(Slot.NIGHT_LIGHT, nightLight, onOff(nightLight));
                paint(Slot.AIRPLANE_MODE, airplane, onOff(airplane));
                paint(Slot.AUTO_BRIGHTNESS, autoBrightness, onOff(autoBrightness));
                paint(Slot.HOTSPOT, hotspot, onOff(hotspot));
                paint(Slot.SCREEN_RECORD, recording, getContext().getString(recording
                    ? R.string.quick_settings_tile_record_stop
                    : R.string.quick_settings_tile_record_start));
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
            mNotifications.addView(makeNotification(row));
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
        background.setCornerRadius(dp(12));
        background.setColor(TILE_IDLE);
        card.setBackground(background);

        LinearLayout head = new LinearLayout(context);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        String app = !TextUtils.isEmpty(row.appLabel) ? row.appLabel : row.packageName;
        String stamp = new SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(new Date(row.postTime > 0 ? row.postTime : row.messageTime));
        TextView label = new TextView(context);
        label.setText(context.getString(R.string.quick_settings_notification_head, app, stamp));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setTextColor(secondaryInk());
        head.addView(label, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        ImageView dismiss = new ImageView(context);
        dismiss.setImageResource(R.drawable.ic_symbol_close);
        dismiss.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        dismiss.setAlpha(0.7f);
        dismiss.setPadding(dp(4), dp(4), dp(4), dp(4));
        dismiss.setContentDescription(
            context.getString(R.string.quick_settings_notification_dismiss));
        dismiss.setOnClickListener(v -> {
            com.termux.launcherctl.LauncherCtlNotificationListener.dismissNotification(row.key);
            bindNotifications();
        });
        head.addView(dismiss, new LayoutParams(dp(20), dp(20)));
        card.addView(head, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        if (!TextUtils.isEmpty(row.title)) {
            TextView title = new TextView(context);
            title.setText(row.title);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setTextColor(primaryInk());
            LayoutParams params = new LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(6);
            card.addView(title, params);
        }

        String body = !TextUtils.isEmpty(row.text) ? row.text : row.conversation;
        if (!TextUtils.isEmpty(body)) {
            TextView text = new TextView(context);
            text.setText(body);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            text.setMaxLines(2);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setTextColor(secondaryInk());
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
        addAction(row, R.drawable.ic_settings, R.string.quick_settings_action_settings,
            v -> mHost.openSettings(Settings.ACTION_SETTINGS));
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
        button.setOnClickListener(onClick);

        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(TILE_IDLE);
        button.setBackground(background);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            dp(36), dp(36));
        params.setMarginEnd(dp(10));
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
