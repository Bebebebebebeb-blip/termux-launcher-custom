package com.termux.app.terminal;

import android.content.Context;
import android.os.Build;
import android.view.KeyEvent;

import com.termux.R;
import com.termux.launcherctl.LauncherToolRegistry;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * What the notice pill calls a performed bind: the binding's own {@code --label} first, then
 * each action's plain name — registry titles for tools, plain phrases for the mode pushes and
 * the text/key sends — and every distinct action of a multi-action binding, so the pill never
 * credits a stroke with only its first step or names it by its diagnostic id.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {Build.VERSION_CODES.P})
public class KeybindActionLabelTest {

    private static final int CTRL_ALT = KeyEvent.META_CTRL_ON | KeyEvent.META_ALT_ON;

    private static final LauncherToolRegistry.ActionContext SPLITS_ON = context(true, true);

    private static LauncherToolRegistry.ActionContext context(boolean splits, boolean session) {
        return new LauncherToolRegistry.ActionContext() {
            @Override public boolean isSplitPanesEnabled() { return splits; }
            @Override public boolean hasCurrentSession() { return session; }
            @Override public boolean hasSelectedText() { return false; }
        };
    }

    private Context context;
    private TerminalKeyBindingResolver resolver;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication().getApplicationContext();
        TerminalKeyBindingResolver.resetForTesting();
        TerminalBindingConfig.Result config = TerminalBindingConfig.parse(
            "map --new-mode panes --timeout 5 --on-unknown passthrough ctrl+alt+g\n"
                + "map --mode panes h send-text left\n"
                + "map --mode panes escape pop-mode\n"
                + "map ctrl+alt+j send-text hello\n"
                + "map ctrl+alt+j pane.split_vertical\n"
                + "map --label WhatsApp ctrl+alt+w app.launch com.whatsapp\n"
                + "map ctrl+alt+space>c send-key ctrl+c\n"
                + "map ctrl+alt+y pane.split_vertical\n",
            LauncherToolRegistry.getInstance(), true);
        assertTrue(config.errors.toString(), config.errors.isEmpty());
        TerminalKeyBindingResolver.installConfigForTesting(config);
        resolver = TerminalKeyBindingResolver.getInstance();
    }

    private static KeyEvent key(int keyCode, int meta) {
        return new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, keyCode, 0, meta);
    }

    private TerminalKeyBindingResolver.Match resolve(int keyCode, int meta) {
        TerminalKeyBindingResolver.Match match = resolver.resolve(key(keyCode, meta), SPLITS_ON);
        assertNotNull("no match for key " + keyCode, match);
        return match;
    }

    /** The binding's own label wins over the generic registry title every app chord shares. */
    @Test
    public void aBindingsOwnLabelWinnersOverTheToolTitle() {
        assertEquals("WhatsApp",
            KeybindActionLabel.forMatch(context, resolve(KeyEvent.KEYCODE_W, CTRL_ALT)));
    }

    /** Without a label, a tool bind is named by its registry title in plain words. */
    @Test
    public void anUnlabelledToolBindIsNamedByItsRegistryTitle() {
        assertEquals(context.getString(R.string.tool_pane_split_vertical),
            KeybindActionLabel.forMatch(context, resolve(KeyEvent.KEYCODE_Y, CTRL_ALT)));
    }

    /** A mode push-pill says which mode was entered, not the {@code push_mode} mechanism. */
    @Test
    public void enteringAModeIsNamedInPlainWords() {
        assertEquals(context.getString(R.string.terminal_key_binding_enter_mode, "panes"),
            KeybindActionLabel.forMatch(context, resolve(KeyEvent.KEYCODE_G, CTRL_ALT)));
    }

    /** Leaving a mode says so plainly too. */
    @Test
    public void leavingAModeIsNamedInPlainWords() {
        assertTrue(resolver.pushMode("panes"));
        TerminalKeyBindingResolver.Step step =
            resolver.advance(key(KeyEvent.KEYCODE_ESCAPE, 0), SPLITS_ON);
        assertEquals(TerminalKeyBindingResolver.Step.Kind.MATCH, step.kind);
        assertNotNull(step.match);
        assertEquals(context.getString(R.string.terminal_key_binding_leave_mode),
            KeybindActionLabel.forMatch(context, step.match));
    }

    /**
     * Repeated map lines are one binding with several actions: the pill names every distinct
     * one it ran, send-text first because that is the order the config declared them in.
     */
    @Test
    public void aMultiActionBindNamesEveryActionItRan() {
        String expected = context.getString(R.string.terminal_key_binding_send_text)
            + ", " + context.getString(R.string.tool_pane_split_vertical);
        assertEquals(expected,
            KeybindActionLabel.forMatch(context, resolve(KeyEvent.KEYCODE_J, CTRL_ALT)));
    }

    /** A send-key bind names the key it sent, spelled the way the pending chord spells it. */
    @Test
    public void aSendKeyBindNamesTheKeyItSent() {
        assertEquals(TerminalKeyBindingResolver.Step.Kind.PENDING,
            resolver.advance(key(KeyEvent.KEYCODE_SPACE, CTRL_ALT), SPLITS_ON).kind);
        TerminalKeyBindingResolver.Step step =
            resolver.advance(key(KeyEvent.KEYCODE_C, 0), SPLITS_ON);
        assertEquals(TerminalKeyBindingResolver.Step.Kind.MATCH, step.kind);
        assertNotNull(step.match);
        assertEquals(context.getString(R.string.terminal_key_binding_send_key, "Ctrl+C"),
            KeybindActionLabel.forMatch(context, step.match));
    }

    /** A tool the registry does not know is named by its id rather than invented words. */
    @Test
    public void anUnknownToolFallsBackToItsOwnId() {
        assertEquals("no.such.tool",
            KeybindActionLabel.forTool(context, "no.such.tool", null));
        assertEquals("Mine", KeybindActionLabel.forTool(context, "no.such.tool", "Mine"));
    }
}
