package com.termux.app.terminal;

import com.termux.launcherctl.LauncherToolRegistry;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Which rows are app rows — the mapping that decides which rows carry the open-beside
 * chip and route a chip tap to a beside launch. The controller itself needs a live
 * activity, so the decision it routes on lives here, next to {@code isBindable}.
 */
public class CommandPaletteAppBesideTest {

    private static CommandPaletteFilter.Entry entry(String toolName, String category) {
        return new CommandPaletteFilter.Entry(toolName, "Metrolist Music", "", category,
            Collections.<String>emptyList(), true, null, false,
            LauncherToolRegistry.ToolRisk.MEDIUM);
    }

    @Test
    public void isAppRow_recognisesAnAppLaunchRow() {
        assertTrue(TerminalCommandPalette.isAppRow(entry(
            LauncherToolRegistry.TOOL_APP_LAUNCH, LauncherToolRegistry.CATEGORY_APPS)));
    }

    @Test
    public void isAppRow_rejectsEverythingElse() {
        // A plain action, a contact and a session row carry no beside chip.
        assertFalse(TerminalCommandPalette.isAppRow(entry(
            "pane.split_vertical", LauncherToolRegistry.CATEGORY_PANE)));
        assertFalse(TerminalCommandPalette.isAppRow(entry(
            LauncherToolRegistry.TOOL_CONTACT_OPEN, TerminalCommandPalette.CATEGORY_CONTACTS)));
        assertFalse(TerminalCommandPalette.isAppRow(entry(
            LauncherToolRegistry.TOOL_SESSION_ACTIVATE_BY_INDEX,
            TerminalCommandPalette.CATEGORY_SESSIONS)));
        // The tool alone is not enough, and neither is the category alone.
        assertFalse(TerminalCommandPalette.isAppRow(entry(
            LauncherToolRegistry.TOOL_APP_LAUNCH, LauncherToolRegistry.CATEGORY_APP)));
        assertFalse(TerminalCommandPalette.isAppRow(entry(
            "app.open_drawer", LauncherToolRegistry.CATEGORY_APPS)));
    }
}
