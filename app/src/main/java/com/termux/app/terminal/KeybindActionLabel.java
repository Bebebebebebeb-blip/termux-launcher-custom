package com.termux.app.terminal;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;
import com.termux.launcherctl.LauncherToolRegistry;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What to call the action a binding performed, in words a user would use.
 *
 * <p>One naming rule for every surface that reports a stroke: the binding's own {@code --label}
 * first, then each action's registry title, then a plain phrase for the non-tool actions — the
 * mode pushes and pops, the text and key sends. Those used to fall back to their diagnostic ids
 * ({@code push_mode}, {@code send_key}), which told the user the mechanism instead of what
 * happened. A multi-action binding names every distinct action it ran, so the pill never credits
 * a stroke with only its first step.
 */
public final class KeybindActionLabel {

    private KeybindActionLabel() {}

    /** The performed action(s) of a resolved binding, joining distinct names with ", ". */
    @NonNull
    public static String forMatch(@NonNull Context context,
                                  @NonNull TerminalKeyBindingResolver.Match match) {
        if (match.label != null && !match.label.isEmpty()) return match.label;
        String joined = forActions(context, match.actions);
        return joined.isEmpty() ? match.toolName : joined;
    }

    /** The performed action(s) of a claim's action list, or empty when it has none. */
    @NonNull
    public static String forActions(@NonNull Context context,
                                    @NonNull List<TerminalBindingConfig.Action> actions) {
        Set<String> names = new LinkedHashSet<>();
        for (TerminalBindingConfig.Action action : actions) {
            names.add(forAction(context, action));
        }
        return String.join(", ", names);
    }

    /** One action's plain name: its tool's title, or the phrase for what it does. */
    @NonNull
    public static String forAction(@NonNull Context context,
                                   @NonNull TerminalBindingConfig.Action action) {
        switch (action.type) {
            case PUSH_MODE:
                return context.getString(R.string.terminal_key_binding_enter_mode, action.value);
            case POP_MODE:
                return context.getString(R.string.terminal_key_binding_leave_mode);
            case SEND_TEXT:
                return context.getString(R.string.terminal_key_binding_send_text);
            case SEND_KEY:
                return context.getString(R.string.terminal_key_binding_send_key,
                    TerminalKeyBindingResolver.displaySequence(action.value));
            case TOOL:
            default:
                return forTool(context, action.value, null);
        }
    }

    /** A tool's plain name: the binding's own label, else its registry title, else its id. */
    @NonNull
    public static String forTool(@NonNull Context context, @NonNull String toolName,
                                 @Nullable String bindingLabel) {
        if (bindingLabel != null && !bindingLabel.isEmpty()) return bindingLabel;
        LauncherToolRegistry.ToolMetadata tool =
            LauncherToolRegistry.getInstance().getTool(toolName);
        if (tool != null && tool.titleRes != 0) return context.getString(tool.titleRes);
        return toolName;
    }
}
