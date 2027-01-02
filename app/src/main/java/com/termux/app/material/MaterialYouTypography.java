package com.termux.app.material;

import android.content.Context;
import android.graphics.Typeface;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import com.termux.R;

/** Google Sans families used by the Material You / Expressive chrome. */
public final class MaterialYouTypography {

    public enum Role { DISPLAY, TEXT }

    private MaterialYouTypography() {}

    /** Applies a Google Sans role only when the caller's Material You mode is active. */
    public static void apply(@NonNull TextView view, @NonNull Context context,
                             @NonNull Role role, int weight, boolean enabled) {
        if (!enabled) return;
        Typeface face = face(context, role, weight);
        if (face != null) view.setTypeface(face);
    }

    /** Returns the requested Google Sans face, or null when a resource could not be loaded. */
    @Nullable
    public static Typeface face(@NonNull Context context, @NonNull Role role, int weight) {
        int font;
        if (role == Role.DISPLAY) {
            font = weight >= 2 ? R.font.google_sans_display_bold
                : weight == 1 ? R.font.google_sans_display_medium
                : R.font.google_sans_display_regular;
        } else {
            font = weight >= 2 ? R.font.google_sans_text_bold
                : weight == 1 ? R.font.google_sans_text_medium
                : R.font.google_sans_text_regular;
        }
        try {
            return ResourcesCompat.getFont(context, font);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }
}
