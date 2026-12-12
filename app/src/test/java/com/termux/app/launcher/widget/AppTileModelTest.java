package com.termux.app.launcher.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.os.Build;

import com.termux.app.launcher.model.AppRef;
import com.termux.app.launcher.model.LauncherAppEntry;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The tile model factory: stable-id parsing and the placed-label fallback for a missing app. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.S, application = android.app.Application.class)
public class AppTileModelTest {
    private static LauncherWidgetRecord tile(String ref, String label) {
        return LauncherWidgetRecord.appTile(-1, ref, label, new WidgetCellRect(0, 0, 1, 1), 0);
    }

    @Test public void stableIdsRoundTripThroughParseRef() {
        AppRef plain = new AppRef("org.example", ".Main");
        AppRef parsed = AppTileModel.parseRef(plain.stableId());
        assertNotNull(parsed);
        assertEquals(plain.stableId(), parsed.stableId());
        assertEquals("org.example", parsed.packageName);
        assertEquals(".Main", parsed.activityName);
        assertFalse(parsed.clonedProfile);

        AppRef user = new AppRef("org.example", "org.example.Main", 10, 10L, false, "Work");
        AppRef parsedUser = AppTileModel.parseRef(user.stableId());
        assertNotNull(parsedUser);
        assertEquals(user.stableId(), parsedUser.stableId());
        assertEquals(10, parsedUser.userId);

        AppRef cloned = new AppRef("org.example", ".Main", -1, 42L, true, "");
        AppRef parsedCloned = AppTileModel.parseRef(cloned.stableId());
        assertNotNull(parsedCloned);
        assertEquals(cloned.stableId(), parsedCloned.stableId());
        assertTrue(parsedCloned.clonedProfile);
        assertEquals(42L, parsedCloned.userSerialNumber);
    }

    @Test public void malformedRefsParseToNull() {
        assertNull(AppTileModel.parseRef(null));
        assertNull(AppTileModel.parseRef(""));
        assertNull(AppTileModel.parseRef("nopackage"));
        assertNull(AppTileModel.parseRef("/.Main"));
        assertNull(AppTileModel.parseRef("org.example/"));
        assertNull(AppTileModel.parseRef("org.example/.Main#bogus=1"));
        assertNull(AppTileModel.parseRef("org.example/.Main#user=ten"));
    }

    @Test public void aPresentAppSuppliesItsLiveLabel() {
        LauncherWidgetRecord record = tile("org.example/.Main", "Placed Name");
        LauncherAppEntry entry = new LauncherAppEntry(new AppRef("org.example", ".Main"),
            "Live Name", null);
        AppTileModel model = AppTileModel.fromRecord(record, entry);
        assertNotNull(model);
        assertFalse(model.missingApp);
        assertEquals("Live Name", model.label);
        assertEquals("org.example/.Main", model.stableId);
        assertNotNull(model.ref);
    }

    @Test public void aMissingAppFallsBackToThePlacedLabel() {
        AppTileModel model = AppTileModel.fromRecord(tile("org.example/.Main", "Placed Name"),
            null);
        assertNotNull(model);
        assertTrue(model.missingApp);
        assertEquals("Placed Name", model.label);
    }

    @Test public void aMissingAppWithNoPlacedLabelNamesItsPackage() {
        AppTileModel model = AppTileModel.fromRecord(tile("org.example/.Main", null), null);
        assertNotNull(model);
        assertTrue(model.missingApp);
        assertEquals("org.example", model.label);
    }

    @Test public void aNonTileRecordHasNoModel() {
        LauncherWidgetRecord widget = LauncherWidgetRecord.builtin(-1, "battery",
            new WidgetCellRect(0, 0, 1, 1), 0, null);
        assertNull(AppTileModel.fromRecord(widget, null));
    }
}
