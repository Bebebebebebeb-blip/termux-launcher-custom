package com.termux.app.launcher.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.os.Build;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;

/** App-icon tiles in the durable store: negative keys, an {@code apptile} field, version 6. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.S, application = android.app.Application.class)
public class LauncherWidgetRepositoryAppTileTest {
    @Test public void tileIdsAreAllocatedBelowEveryExistingKey() {
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        assertEquals(-1, repository.allocateTileId());
        assertTrue(repository.putRecord(LauncherWidgetRecord.appTile(-1, "org.example/.Main",
            "Example", new WidgetCellRect(0, 0, 1, 1), 0)));
        assertEquals(-2, repository.allocateTileId());
        // Tiles and built-ins share the one negative key space: neither reuses a key the other
        // holds, on the page or on the shelf.
        assertEquals(-2, repository.allocateBuiltinId());
        assertTrue(repository.putRecord(LauncherWidgetRecord.builtin(-2, "battery",
            new WidgetCellRect(1, 0, 2, 1), 0, null)));
        assertEquals(-3, repository.allocateTileId());
    }

    @Test public void aWallWithATileIsWrittenAsVersionSixAndReadBack() throws Exception {
        WidgetTestFixtures.Memory memory = new WidgetTestFixtures.Memory();
        LauncherWidgetRepository repository = new LauncherWidgetRepository(memory);
        assertTrue(repository.putRecord(LauncherWidgetRecord.appTile(-1, "org.example/.Main",
            "Example", new WidgetCellRect(1, 0, 2, 1), 0)));
        assertEquals(6, new JSONObject(memory.value).getInt("version"));

        LauncherWidgetRepository reloaded = new LauncherWidgetRepository(memory);
        LauncherWidgetRecord record = reloaded.get(-1);
        assertNotNull(record);
        assertTrue(record.isAppTile());
        assertFalse(record.isBuiltin());
        assertEquals("org.example/.Main", record.appTileRef);
        assertEquals("Example", record.tileLabel());
        assertEquals(LauncherWidgetRecord.appTileProvider(), record.provider);
        assertEquals(new WidgetCellRect(1, 0, 2, 1), record.cell);
        assertEquals(1, reloaded.records().size());
    }

    @Test public void aWallWithTilesAndBuiltinsIsStillVersionSix() throws Exception {
        WidgetTestFixtures.Memory memory = new WidgetTestFixtures.Memory();
        LauncherWidgetRepository repository = new LauncherWidgetRepository(memory);
        assertTrue(repository.putRecord(LauncherWidgetRecord.builtin(-1, "battery",
            new WidgetCellRect(0, 0, 2, 1), 0, null)));
        assertTrue(repository.putRecord(LauncherWidgetRecord.appTile(-2, "org.example/.Main",
            "Example", new WidgetCellRect(2, 0, 3, 1), 0)));
        assertEquals(6, new JSONObject(memory.value).getInt("version"));
    }

    @Test public void removingATileNeedsNoDeletionHandshake() {
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        assertTrue(repository.putRecord(LauncherWidgetRecord.appTile(-1, "org.example/.Main",
            "Example", new WidgetCellRect(0, 0, 1, 1), 0)));
        assertTrue(repository.removeRecord(-1));
        assertNull(repository.get(-1));
        assertEquals(-1, repository.allocateTileId());
    }

    @Test public void tilesKeepTheirOrderAndMoveLikeWidgets() {
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        LauncherWidgetRecord first = LauncherWidgetRecord.appTile(-1, "org.example/.Main",
            "Example", new WidgetCellRect(0, 0, 1, 1), 0);
        LauncherWidgetRecord second = LauncherWidgetRecord.appTile(-2, "org.other/.Home",
            "Other", new WidgetCellRect(1, 0, 2, 1), 0);
        assertTrue(repository.putRecord(first));
        assertTrue(repository.putRecord(second));
        // A move is a putRecords batch, the same write an edit-mode drag commits.
        assertTrue(repository.putRecords(Arrays.asList(
            first.withCell(new WidgetCellRect(2, 0, 3, 1)),
            second.withCell(new WidgetCellRect(0, 0, 1, 1)))));
        assertEquals(new WidgetCellRect(2, 0, 3, 1), repository.get(-1).cell);
        assertEquals(new WidgetCellRect(0, 0, 1, 1), repository.get(-2).cell);
        assertEquals(2, repository.recordsOnPage(0).size());
    }

    @Test public void tilesCollideOnCellsLikeAnyWidget() {
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        assertTrue(repository.putRecord(LauncherWidgetRecord.appTile(-1, "org.example/.Main",
            "Example", new WidgetCellRect(0, 0, 1, 1), 0)));
        assertFalse(repository.canReserve(repository.revision(),
            new WidgetCellRect(0, 0, 1, 1), 0));
        assertTrue(repository.canReserve(repository.revision(),
            new WidgetCellRect(1, 0, 2, 1), 0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void aTileRecordRefusesAPositiveKey() {
        LauncherWidgetRecord.appTile(3, "org.example/.Main", "Example",
            new WidgetCellRect(0, 0, 1, 1), 0);
    }
}
