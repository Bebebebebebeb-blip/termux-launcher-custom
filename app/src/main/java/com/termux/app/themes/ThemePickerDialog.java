package com.termux.app.themes;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ContentUris;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;
import com.termux.app.chrome.LiveWallpaperFiles;
import com.termux.app.launcher.data.IconPackRepository;
import com.termux.app.launcher.data.LauncherAppDataProvider;
import com.termux.app.launcher.data.LauncherIconResolver;
import com.termux.app.launcher.model.IconPackInfo;
import com.termux.app.terminal.TerminalHost;
import com.termux.launcherctl.DeviceControlRoutes;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The theme picker: a search field over a grid of cards (preview and name), a "random" card
 * first and a "Live video" card second, then the newest videos from the media library
 * ({@link LiveVideoLibrary}) and the themes. Type to filter, arrow keys move the highlight,
 * Enter or a tap applies, Esc closes. Choosing Live video dismisses the dialog and hands off
 * to the host's video picker for Home; choosing a library video dismisses it and hands that
 * file's Uri to the host instead, down the same pipeline. Plain Android views, no layout
 * files. Opened by the {@code theme.pick} action. Which cards exist and what a search keeps
 * is {@link ThemePickerEntries}; this class only draws and dispatches them.
 */
public final class ThemePickerDialog {

    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Random RANDOM = new Random();
    private static final int THUMB_PX = 480;
    private static final int ACCENT = 0xFF7AA2F7;

    private ThemePickerDialog() {}

    public static void show(@NonNull Activity activity, @NonNull TerminalHost host) {
        final List<ThemeStore.Theme> themes = ThemeStore.list();
        final float density = activity.getResources().getDisplayMetrics().density;

        final Dialog dialog = new Dialog(activity,
            android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        final Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        }
        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_ESCAPE && event.getAction() == KeyEvent.ACTION_UP) {
                dialog.dismiss();
                return true;
            }
            return false;
        });

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(density, 14), dp(density, 14), dp(density, 14), dp(density, 14));
        // Liquid Glass: the panel is the shared blurred wallpaper frame under a translucent
        // tint, clipped to its own rounded rect — the dialog window behind it is already
        // transparent, so the blur is the wallpaper the launcher is showing, not a flat fill.
        // The seam answers null in Material You mode, off wallpaper passthrough, and while no
        // frame is resident; every one of those keeps the opaque panel exactly as it drew.
        android.graphics.drawable.Drawable glassBackground = activity instanceof com.termux.app.TermuxActivity
            ? ((com.termux.app.TermuxActivity) activity).liquidGlassPanelBackground(
                panel, 0xC8121216, dp(density, 12), 0, 0)
            : null;
        if (glassBackground != null) {
            panel.setBackground(glassBackground);
            final float panelRadius = dp(density, 12);
            panel.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(),
                        panelRadius);
                }
            });
            panel.setClipToOutline(true);
        } else {
            GradientDrawable panelBackground = new GradientDrawable();
            panelBackground.setColor(0xF2101216);
            panelBackground.setCornerRadius(dp(density, 12));
            panel.setBackground(panelBackground);
        }

        if (themes.isEmpty()) {
            // No themes to pick from, but Live video below needs none: it stays reachable
            // beside this hint instead of the picker being a dead end.
            TextView empty = new TextView(activity);
            empty.setText("No themes yet. Put a picture in ~/themes, or a folder with "
                + "wallpaper.png in ~/.termux/themes/NAME.");
            empty.setTextColor(0xFFCCCCCC);
            empty.setPadding(dp(density, 8), dp(density, 8), dp(density, 8), dp(density, 8));
            panel.addView(empty);
        }

        final List<ThemePickerEntries.Entry> all = ThemePickerEntries.build(themes,
            activity.getString(R.string.wallpaper_picker_live_video),
            liveVideoSet(activity), RANDOM);
        final List<ThemePickerEntries.Entry> shown = new ArrayList<>(all);
        final int[] selected = {0};

        final EditText search = new EditText(activity);
        search.setHint("Search / Choose Theme");
        search.setHintTextColor(0xFFB0B4B8);
        search.setTextColor(0xFFFFFFFF);
        search.setSingleLine(true);
        search.setGravity(Gravity.CENTER);
        search.setImeOptions(EditorInfo.IME_ACTION_DONE);
        search.setPadding(dp(density, 12), dp(density, 10), dp(density, 12), dp(density, 10));
        GradientDrawable searchBackground = new GradientDrawable();
        searchBackground.setColor(0xFF2A2F35);
        searchBackground.setCornerRadius(dp(density, 8));
        search.setBackground(searchBackground);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchParams.bottomMargin = dp(density, 10);
        panel.addView(search, searchParams);

        LinearLayout box = new LinearLayout(activity);
        box.setPadding(dp(density, 10), dp(density, 10), dp(density, 10), dp(density, 10));
        GradientDrawable boxBackground = new GradientDrawable();
        boxBackground.setColor(Color.TRANSPARENT);
        boxBackground.setStroke(dp(density, 2), ACCENT);
        boxBackground.setCornerRadius(dp(density, 8));
        box.setBackground(boxBackground);

        final GridView grid = new GridView(activity);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(density, 150));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(density, 10));
        grid.setVerticalSpacing(dp(density, 10));
        final EntryAdapter adapter = new EntryAdapter(activity, shown, selected, density);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) ->
            choose(activity, dialog, shown.get(position), themes, host));
        // A theme card held a moment offers its icon choice instead of applying: the folder
        // themes are the ones with somewhere to store it, a loose picture keeps its bare card.
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            ThemePickerEntries.Entry entry = shown.get(position);
            if (entry.kind != ThemePickerEntries.Kind.THEME || entry.theme == null
                || entry.theme.directory == null) return false;
            chooseIconPack(activity, entry.theme, adapter::notifyDataSetChanged);
            return true;
        });
        box.addView(grid, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        panel.addView(box, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                shown.clear();
                shown.addAll(ThemePickerEntries.filter(all, s.toString()));
                selected[0] = 0;
                adapter.notifyDataSetChanged();
                grid.setSelection(0);
            }
        });
        search.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN || shown.isEmpty()) return false;
            int columns = Math.max(1, grid.getNumColumns());
            int target = selected[0];
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_RIGHT: target++; break;
                case KeyEvent.KEYCODE_DPAD_LEFT: target--; break;
                case KeyEvent.KEYCODE_DPAD_DOWN: target += columns; break;
                case KeyEvent.KEYCODE_DPAD_UP: target -= columns; break;
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    choose(activity, dialog, shown.get(selected[0]), themes, host);
                    return true;
                default:
                    return false;
            }
            selected[0] = Math.max(0, Math.min(shown.size() - 1, target));
            adapter.notifyDataSetChanged();
            grid.smoothScrollToPosition(selected[0]);
            return true;
        });
        search.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE && !shown.isEmpty()) {
                choose(activity, dialog, shown.get(selected[0]), themes, host);
            }
            return true;
        });

        // The library's newest videos join the cards once read, off the path that opens the
        // dialog: until then (and whenever there are none to read) the grid is exactly what it
        // was. The read's answer is merged under whatever the search and arrows have done
        // since, keeping the highlighted card itself selected.
        IO.execute(() -> {
            final List<ThemePickerEntries.Video> videos = LiveVideoLibrary.discover(activity);
            if (videos.isEmpty()) return;
            MAIN.post(() -> {
                if (!dialog.isShowing() || activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                ThemePickerEntries.Entry kept = shown.isEmpty() ? null
                    : shown.get(Math.max(0, Math.min(shown.size() - 1, selected[0])));
                ThemePickerEntries.insertVideos(all, videos);
                shown.clear();
                shown.addAll(ThemePickerEntries.filter(all, search.getText().toString()));
                selected[0] = kept == null ? 0 : Math.max(0, shown.indexOf(kept));
                adapter.notifyDataSetChanged();
                grid.setSelection(selected[0]);
            });
        });

        dialog.setContentView(panel);
        dialog.show();
        sizeWindow(activity, window, 0.85f, 0.8f);
        search.requestFocus();
    }

    private static void sizeWindow(@NonNull Activity activity, @Nullable Window window,
                                   float widthFraction, float heightFraction) {
        if (window == null) return;
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        int height = heightFraction <= 0f ? ViewGroup.LayoutParams.WRAP_CONTENT
            : (int) (metrics.heightPixels * heightFraction);
        window.setLayout((int) (metrics.widthPixels * widthFraction), height);
        window.setGravity(Gravity.CENTER);
    }

    private static void choose(@NonNull Activity activity, @NonNull Dialog dialog,
                               @NonNull ThemePickerEntries.Entry entry,
                               @NonNull List<ThemeStore.Theme> themes,
                               @NonNull TerminalHost host) {
        if (entry.isLiveVideo()) {
            // Dismiss first: the host's document picker is another activity, and must come
            // up over the launcher, not over this dialog.
            dialog.dismiss();
            host.pickLiveVideoForThemePicker();
            return;
        }
        if (entry.isLiveVideoFile() && entry.video != null) {
            // Dismiss first, as the chooser card does: the host sets this file on Home down
            // the same pipeline a pick takes, staying on the terminal.
            dialog.dismiss();
            host.applyLiveVideoForThemePicker(ContentUris.withAppendedId(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, entry.video.id));
            return;
        }
        if (themes.isEmpty()) return;
        ThemeStore.Theme theme = entry.kind == ThemePickerEntries.Kind.RANDOM
            ? themes.get(RANDOM.nextInt(themes.size())) : entry.theme;
        if (theme == null) return;
        apply(activity, dialog, theme);
    }

    /**
     * Whether a live video is set on Home, for the Live video card's state line: the same read
     * the Appearance Overview makes ({@code LiveWallpaperFiles.currentFile}), which that class
     * documents as one scan of known names that runs on arrival — cheap beside the directory
     * scans {@link ThemeStore#list()} already does to build this dialog, and no part of the
     * worker-thread slot read it would be wrong to borrow here.
     */
    private static boolean liveVideoSet(@NonNull Activity activity) {
        try {
            return LiveWallpaperFiles.currentFile(activity) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void apply(@NonNull Activity activity, @NonNull Dialog dialog,
                              @NonNull ThemeStore.Theme theme) {
        dialog.dismiss();
        Toast.makeText(activity, "Applying " + theme.name + "...", Toast.LENGTH_SHORT).show();
        final Context app = activity.getApplicationContext();
        IO.execute(() -> {
            final boolean ok = DeviceControlRoutes.applyWallpaperFile(app,
                theme.wallpaper.getAbsolutePath());
            // The wallpaper landed: the theme's icons and configs follow in the same moment.
            // Best-effort by design — a failure here is logged and the apply stands.
            if (ok) applyThemeExtras(app, theme);
            MAIN.post(() -> {
                Toast.makeText(activity,
                    ok ? "Theme: " + theme.name : "Could not apply " + theme.name,
                    Toast.LENGTH_SHORT).show();
                // The launcher re-dresses itself lazily after a wallpaper change, which leaves the
                // terminal blank until the next configuration change; recreate to force it.
                if (ok && !activity.isFinishing() && !activity.isDestroyed()) {
                    MAIN.postDelayed(activity::recreate, 400);
                }
            });
        });
    }

    /**
     * What a landed theme carries with it, on the apply's own background thread: the active
     * theme the resolver follows, its config payloads written to their mapped targets, and
     * the artwork caches told — the picker's scheduled recreate then redraws everything under
     * the new choice. Every step is best-effort: the home screen and its wallpaper stand
     * whatever fails here, which is logged and left at that. A theme with no choice and no
     * configs still records itself active, so picking it after a packed theme restores the
     * resolution the settings name.
     */
    private static void applyThemeExtras(@NonNull Context app,
                                         @NonNull ThemeStore.Theme theme) {
        try {
            TermuxAppSharedPreferences preferences =
                TermuxAppSharedPreferences.build(app, false);
            if (preferences != null) {
                preferences.setActiveThemeName(theme.name);
                preferences.setActiveThemeIconPackToken(theme.iconPack.serialize());
            }
            ThemeConfigs.Result configs =
                ThemeConfigs.apply(theme, ThemeConfigs.configRoot());
            for (String failure : configs.failures) {
                Logger.logWarn("ThemePicker",
                    "Could not write theme config " + failure + " for " + theme.name);
            }
            String pack = theme.iconPack.externalPackage();
            if (pack != null) new LauncherIconResolver(app).warmPack(pack);
            LauncherAppDataProvider provider = LauncherAppDataProvider.peekInstance();
            if (provider != null) provider.invalidateIconArtwork(true);
        } catch (RuntimeException e) {
            Logger.logError("ThemePicker",
                "Could not apply the extras of " + theme.name);
        }
    }

    /**
     * The icon choice list for one theme card: my current pack, the built-in styles, then
     * every installed pack by its own name. The packs are discovered off the main thread;
     * choosing one warms it, stores it in the theme folder, refreshes the card under its
     * name, and — when this theme is the active one — moves the icons at once.
     */
    private static void chooseIconPack(@NonNull Activity activity,
                                       @NonNull ThemeStore.Theme theme,
                                       @NonNull Runnable onStored) {
        final Context app = activity.getApplicationContext();
        IO.execute(() -> {
            final List<ThemeIconPack> choices = new ArrayList<>();
            final List<String> labels = new ArrayList<>();
            choices.add(ThemeIconPack.NONE);
            labels.add(ThemePickerEntries.iconPackChoiceLabel(ThemeIconPack.NONE));
            for (ThemeIconPack style : new ThemeIconPack[] {
                    ThemeIconPack.ORIGINAL, ThemeIconPack.SYSTEM, ThemeIconPack.GLASS}) {
                choices.add(style);
                labels.add(ThemePickerEntries.iconPackChoiceLabel(style));
            }
            for (IconPackInfo pack : new IconPackRepository(app).discoverIconPacks()) {
                choices.add(ThemeIconPack.external(pack.packageName));
                labels.add(pack.label);
            }
            MAIN.post(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                new AlertDialog.Builder(activity)
                    .setTitle("Icons for " + theme.name)
                    .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                        final ThemeIconPack choice = choices.get(which);
                        IO.execute(() -> {
                            String external = choice.externalPackage();
                            if (external != null) {
                                new LauncherIconResolver(app).warmPack(external);
                            }
                            boolean stored = ThemeStore.setIconPack(theme, choice);
                            MAIN.post(() -> {
                                if (!stored) {
                                    Toast.makeText(activity, "Could not save that choice",
                                        Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                TermuxAppSharedPreferences preferences =
                                    TermuxAppSharedPreferences.build(app, false);
                                if (preferences != null
                                    && theme.name.equals(preferences.getActiveThemeName())) {
                                    preferences.setActiveThemeIconPackToken(
                                        choice.serialize());
                                    LauncherAppDataProvider provider =
                                        LauncherAppDataProvider.peekInstance();
                                    if (provider != null) {
                                        provider.invalidateIconArtwork(true);
                                    }
                                }
                                onStored.run();
                            });
                        });
                    })
                    .show();
            });
        });
    }

    private static int dp(float density, float value) {
        return Math.round(value * density);
    }

    @Nullable
    private static Bitmap decode(@NonNull File file, int maxSide) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
    }

    private static final class EntryAdapter extends BaseAdapter {
        private final Activity mActivity;
        private final List<ThemePickerEntries.Entry> mItems;
        private final int[] mSelected;
        private final float mDensity;
        private final Map<String, Bitmap> mCache = new HashMap<>();

        EntryAdapter(@NonNull Activity activity, @NonNull List<ThemePickerEntries.Entry> items,
                     @NonNull int[] selected, float density) {
            mActivity = activity;
            mItems = items;
            mSelected = selected;
            mDensity = density;
        }

        @Override public int getCount() { return mItems.size(); }
        @Override public Object getItem(int position) { return mItems.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, @Nullable View convertView, ViewGroup parent) {
            LinearLayout card;
            ImageView image;
            TextView label;
            TextView state;
            if (convertView instanceof LinearLayout) {
                card = (LinearLayout) convertView;
                image = (ImageView) card.getChildAt(0);
                label = (TextView) card.getChildAt(1);
                state = (TextView) card.getChildAt(2);
            } else {
                card = new LinearLayout(mActivity);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(mDensity, 6), dp(mDensity, 6), dp(mDensity, 6), dp(mDensity, 6));
                image = new ImageView(mActivity);
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                image.setBackgroundColor(0xFF2A2F35);
                final float radius = dp(mDensity, 8);
                image.setOutlineProvider(new ViewOutlineProvider() {
                    @Override public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                    }
                });
                image.setClipToOutline(true);
                card.addView(image, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(mDensity, 90)));
                label = new TextView(mActivity);
                label.setTextColor(0xFFFFFFFF);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                label.setGravity(Gravity.CENTER);
                label.setSingleLine(true);
                label.setEllipsize(TextUtils.TruncateAt.END);
                label.setPadding(0, dp(mDensity, 6), 0, 0);
                card.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                // The state line: the Live video card's, and the set-on-Home video's. Gone on
                // every other card, so a recycled card must reset both its text and its
                // visibility below.
                state = new TextView(mActivity);
                state.setTextColor(0xFFB0B4B8);
                state.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                state.setGravity(Gravity.CENTER);
                state.setSingleLine(true);
                state.setEllipsize(TextUtils.TruncateAt.END);
                state.setPadding(0, dp(mDensity, 2), 0, 0);
                card.addView(state, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            ThemePickerEntries.Entry entry = mItems.get(position);
            label.setText(entry.label);
            if (entry.isLiveVideo()) {
                state.setVisibility(View.VISIBLE);
                state.setText(mActivity.getString(entry.liveVideoSet
                    ? R.string.wallpaper_picker_live_video_set
                    : R.string.wallpaper_picker_live_video_none));
            } else if (entry.isCurrentLiveVideo()) {
                state.setVisibility(View.VISIBLE);
                state.setText(mActivity.getString(R.string.wallpaper_picker_live_video_current));
            } else if (entry.theme != null) {
                // What the theme carries with it; a bare picture's line stays gone.
                String carried = ThemePickerEntries.themeStateLine(entry.theme);
                state.setVisibility(carried.isEmpty() ? View.GONE : View.VISIBLE);
                state.setText(carried);
            } else {
                state.setVisibility(View.GONE);
            }
            if (position == mSelected[0]) {
                GradientDrawable highlight = new GradientDrawable();
                highlight.setColor(0x26FFFFFF);
                highlight.setStroke(dp(mDensity, 2), ACCENT);
                highlight.setCornerRadius(dp(mDensity, 10));
                card.setBackground(highlight);
            } else {
                card.setBackground(null);
            }
            if (entry.theme != null) {
                load(image, entry.theme.wallpaper);
            } else if (entry.video != null) {
                loadVideo(image, entry.video);
            } else {
                // The Live video chooser card has no still to preview here: clear whatever a
                // recycled card showed last, and leave the tile its plain background.
                image.setTag(null);
                image.setImageDrawable(null);
            }
            return card;
        }

        private void load(@NonNull ImageView target, @NonNull File file) {
            final String key = file.getAbsolutePath();
            target.setTag(key);
            Bitmap cached = mCache.get(key);
            if (cached != null) {
                target.setImageBitmap(cached);
                return;
            }
            target.setImageDrawable(null);
            IO.execute(() -> {
                final Bitmap bitmap = decode(file, THUMB_PX);
                if (bitmap == null) return;
                MAIN.post(() -> {
                    mCache.put(key, bitmap);
                    if (key.equals(target.getTag())) target.setImageBitmap(bitmap);
                });
            });
        }

        /**
         * A discovered video's first frame, on the same path as a theme's still: tagged with
         * its own key so a recycled card never takes a frame meant for the card it replaced,
         * decoded off the main thread at thumbnail size, and kept in the dialog's cache for
         * as long as the dialog lives.
         */
        private void loadVideo(@NonNull ImageView target,
                               @NonNull ThemePickerEntries.Video video) {
            final String key = "video:" + video.id;
            target.setTag(key);
            Bitmap cached = mCache.get(key);
            if (cached != null) {
                target.setImageBitmap(cached);
                return;
            }
            target.setImageDrawable(null);
            final Uri uri = ContentUris.withAppendedId(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, video.id);
            IO.execute(() -> {
                final Bitmap bitmap =
                    LiveWallpaperFiles.firstFrameThumbnail(mActivity, uri, THUMB_PX);
                if (bitmap == null) return;
                MAIN.post(() -> {
                    mCache.put(key, bitmap);
                    if (key.equals(target.getTag())) target.setImageBitmap(bitmap);
                });
            });
        }
    }
}
