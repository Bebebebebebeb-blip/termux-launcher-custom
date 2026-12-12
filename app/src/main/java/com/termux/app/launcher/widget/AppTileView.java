package com.termux.app.launcher.widget;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.termux.app.launcher.widget.builtin.BuiltinWidgetStyle;

/**
 * One app-icon tile as the grid draws it: the app's rendered icon over its label, nothing else.
 * No card of its own — the tile wears the page it sits on, so glass, Material You and plain
 * pages all dress it the same way the built-in widgets are dressed, through the one
 * {@link BuiltinWidgetStyle} they already resolve. The label is one line, ellipsized, so a
 * 1.3x font scale shortens a name instead of clipping the tile.
 */
public final class AppTileView extends LinearLayout {
    private final ImageView icon;
    private final TextView label;

    public AppTileView(@NonNull Context context) {
        super(context);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(4f * density);
        setPadding(pad, pad, pad, pad);

        icon = new ImageView(context);
        icon.setId(android.R.id.icon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int iconPx = Math.round(44f * density);
        addView(icon, new LayoutParams(iconPx, iconPx));

        label = new TextView(context);
        label.setId(android.R.id.text1);
        label.setSingleLine(true);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
        LayoutParams labelParams = new LayoutParams(LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = Math.round(4f * density);
        addView(label, labelParams);
    }

    @NonNull public ImageView icon() { return icon; }
    @NonNull public TextView label() { return label; }

    /**
     * Shows {@code model}: its label, and whether its app is missing (dimmed, the stand-in
     * icon). The icon itself is bound by the host, off the main thread.
     */
    public void bind(@NonNull AppTileModel model) {
        label.setText(model.label);
        setContentDescription(model.label);
        float alpha = model.missingApp ? 0.5f : 1f;
        if (getAlpha() != alpha) setAlpha(alpha);
    }

    /** The page's dress: scheme label colour and typeface, reapplied when the look changes. */
    public void applyStyle(@NonNull BuiltinWidgetStyle style) {
        label.setTextColor(style.onSurface);
        label.setTypeface(style.sans);
    }
}
